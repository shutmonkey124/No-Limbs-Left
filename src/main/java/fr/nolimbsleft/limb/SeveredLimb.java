package fr.nolimbsleft.limb;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.ragdoll.Blow;
import fr.nolimbsleft.ragdoll.Pusher;
import fr.nolimbsleft.ragdoll.level.LevelWorld;
import fr.nolimbsleft.ragdoll.level.Pushers;
import fr.nolimbsleft.server.PlayerSteps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

//? if >=26.1 {
/*import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
*///?} else {
import net.minecraft.nbt.CompoundTag;
//?}

/**
 * A limb (or a head) torn off a player or a mob ({@code server.Dismemberment} throws it off the body), lying
 * where it fell for the server's set time ({@code server.ServerConfig}), then sinking into the ground and
 * gone. Never saved. Synced to the clients: which limb, whose (by UUID: they draw it in that player's skin,
 * or as that mob was drawn), what that body is made of ({@link BodyKind}), its build and how big, and when it goes.
 *
 * <p>It falls, bends and lies as a {@link LimbRagdoll}, and players walking into it kick it away. The server's run of it is
 * the one that counts: it tells where it is and how it moves ({@link LimbState}) now and then while it moves, and
 * nothing while it lies still. Each client runs the same in between, with its own player's kicks, which show at once; when the
 * server says otherwise it does as told, and what is drawn joins it over a few ticks ({@link LimbPrediction}).
 */
public class SeveredLimb extends Entity {

    private static final EntityDataAccessor<Byte> DATA_LIMB = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_OWNER = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Long> DATA_EXPIRES = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> DATA_BODY = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.FLOAT);
    /** Which {@link LimbBuild}. */
    private static final EntityDataAccessor<Byte> DATA_BUILD = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    /** Its {@link LimbState#pack packed} state, after how many of its ticks that was, and when it was last kicked. */
    private static final List<EntityDataAccessor<Long>> DATA_STATE = List.of(
            SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.LONG), SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.LONG),
            SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.LONG), SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.LONG));
    private static final EntityDataAccessor<Integer> DATA_AGE = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KICKED = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.INT);

    /** The middle of a head (model pixels, from the neck): what it turns about and lies on. */
    public static final Vector3fc HEAD_CENTER = new Vector3f(0.0F, LimbBuild.HEAD_MIDDLE, 0.0F);
    /** A head's size (blocks): its 8 pixels and its hat layer. */
    private static final EntityDimensions HEAD_SIZE = EntityDimensions.fixed(0.5F, 0.5F);
    /** Hitting something at least this fast, it is heard, and not again for a few ticks. */
    private static final double AUDIBLE_LANDING = 0.12;
    private static final int SOUNDS_APART = 4;
    private static final double KICK_SOUND = 0.2;
    /** Pushed less than this (blocks per tick, squared) by a stream or a blast, it does not wake. */
    private static final double LEAST_PUSH = 1.0E-7;
    /** Added to {@link #DATA_BUILD} for a baby. */
    private static final int BABY = 16;
    /** Added to {@link #DATA_LIMB} for the second leg of a spider's pair. */
    private static final int SECOND = 8;
    private static final UUID NO_OWNER = new UUID(0L, 0L);

    /** Null until the first tick or frame that needs it: {@link #body}. */
    @Nullable
    private LimbRagdoll body;
    /** On a client: how it keeps to the server's. */
    @Nullable
    private LimbPrediction prediction;
    private boolean ticking;
    private int ticks;
    /** Its ticks when someone last walked into it, and when they began to. */
    private int touchedAt = -LimbTuning.KICK_APART - 1;
    private int kickedAt;
    /** Server: what was last said, and after how many ticks. */
    private int saidAt;
    private boolean saidAsleep;
    /** Client: how it moves, a little late. */
    private Vec3 drift = Vec3.ZERO;
    private Vec3 previousDrift = Vec3.ZERO;
    private int soundAt = -SOUNDS_APART;
    /** Struck since its last tick. */
    private List<Blow> blows = List.of();

    public SeveredLimb(EntityType<? extends SeveredLimb> type, Level level) {
        super(type, level);
    }

    /**
     * A limb thrown off {@code owner}'s body, not yet added to the level: its {@link LimbState#place place} at {@code place}, turned by
     * {@code turn}, spinning a little askew the way it flies.
     */
    public static SeveredLimb create(Level level, LivingEntity owner, Limb limb, Vec3 place, Quaternionfc turn, Vec3 motion, int lifetimeTicks) {
        return create(level, owner, limb, false, place, turn, motion, lifetimeTicks);
    }

    /** The same; {@code second}: the second leg of a spider's pair ({@link SpiderBody}). */
    public static SeveredLimb create(Level level, LivingEntity owner, Limb limb, boolean second, Vec3 place, Quaternionfc turn, Vec3 motion, int lifetimeTicks) {
        SeveredLimb severed = new SeveredLimb(ModContent.severedLimb(), level);
        severed.entityData.set(DATA_LIMB, (byte) (limb.ordinal() + (second ? SECOND : 0)));
        severed.entityData.set(DATA_OWNER, owner.getUUID().toString());
        BodyKind kind = LimbBodies.kind(owner);
        severed.entityData.set(DATA_BODY, (byte) (kind == null ? BodyKind.FLESH : kind).ordinal());
        severed.entityData.set(DATA_BUILD, (byte) (LimbBodies.build(owner).ordinal() + (owner.isBaby() ? BABY : 0)));
        severed.entityData.set(DATA_SCALE, LimbBodies.frameScale(owner));
        severed.entityData.set(DATA_EXPIRES, level.getGameTime() + lifetimeTicks);
        severed.say(new LimbState(new Vector3d(place.x, place.y, place.z), new Quaterniond(turn), 0.0, new Vector3d(motion.x, motion.y, motion.z),
                tumbling(motion, owner.getRandom()), 0.0, false));
        severed.body();
        severed.moveAlong();
        severed.refreshDimensions();
        return severed;
    }

    /** The spin of something thrown off along {@code motion}. */
    private static Vector3d tumbling(Vec3 motion, RandomSource random) {
        Vector3d spin = new Vector3d(motion.z, 0.0, -motion.x);
        if (spin.lengthSquared() < 1.0E-6) spin.set(1.0, 0.0, 0.0);
        return spin.normalize().add(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize()
                .mul(Mth.lerp(random.nextDouble(), LimbTuning.MIN_SPIN, LimbTuning.MAX_SPIN));
    }

    //? if >=1.20.5 {
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIMB, (byte) 0);
        builder.define(DATA_OWNER, "");
        builder.define(DATA_EXPIRES, 0L);
        builder.define(DATA_BODY, (byte) 0);
        builder.define(DATA_SCALE, 1.0F);
        builder.define(DATA_BUILD, (byte) 0);
        for (EntityDataAccessor<Long> part : DATA_STATE) builder.define(part, 0L);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_KICKED, 0);
    }
    //?} else {
    /*@Override
    protected void defineSynchedData() {
        entityData.define(DATA_LIMB, (byte) 0);
        entityData.define(DATA_OWNER, "");
        entityData.define(DATA_EXPIRES, 0L);
        entityData.define(DATA_BODY, (byte) 0);
        entityData.define(DATA_SCALE, 1.0F);
        entityData.define(DATA_BUILD, (byte) 0);
        for (EntityDataAccessor<Long> part : DATA_STATE) entityData.define(part, 0L);
        entityData.define(DATA_AGE, 0);
        entityData.define(DATA_KICKED, 0);
    }
    *///?}

    /** A head is bigger than a limb: its box follows the part it is (synced, set once). */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return limb().isHead() ? HEAD_SIZE : super.getDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_LIMB.equals(accessor)) refreshDimensions();
    }

    public Limb limb() {
        return Limb.values()[Mth.clamp(entityData.get(DATA_LIMB) % SECOND, 0, Limb.values().length - 1)];
    }

    /** Whether it is the second leg of a spider's pair, whose {@link #limb} the two are. */
    public boolean isSecond() {
        return entityData.get(DATA_LIMB) >= SECOND;
    }

    /** What the body it was torn off is made of. */
    public BodyKind bodyKind() {
        return BodyKind.values()[Mth.clamp(entityData.get(DATA_BODY), 0, BodyKind.values().length - 1)];
    }

    /** How big it is drawn: its body's {@link LimbBodies#frameScale} (1 for a player). */
    public float scale() {
        return entityData.get(DATA_SCALE);
    }

    /** Its body's {@link LimbBuild}. */
    public LimbBuild build() {
        return LimbBuild.byId(entityData.get(DATA_BUILD) % BABY);
    }

    public UUID owner() {
        try {
            return UUID.fromString(entityData.get(DATA_OWNER));
        } catch (IllegalArgumentException e) {
            return NO_OWNER;
        }
    }

    /** How far it has sunk into the ground at the end of its time (blocks). */
    public float sink(float partialTick) {
        return LimbTuning.SINK_DEPTH * (float) Mth.smoothstep(Mth.clamp(1.0F - ticksLeft(partialTick) / LimbTuning.SINK_TICKS, 0.0F, 1.0F));
    }

    /** How far gone it is, from 0 (fresh) to 1 at the end of its time. */
    public float decay(float partialTick) {
        float lived = (tickCount + partialTick) / LimbTuning.DECAY_TICKS;
        return Mth.clamp(Math.min(lived, 1.0F - ticksLeft(partialTick) / LimbTuning.DECAY_TICKS), 0.0F, 1.0F);
    }

    private float ticksLeft(float partialTick) {
        return entityData.get(DATA_EXPIRES) - (level().getGameTime() + partialTick);
    }

    // --- Where it is drawn (client) ---

    /** Its {@link LimbState#place place} at {@code partialTick}, in the world. */
    public Vec3 place(float partialTick) {
        Vector3d at = drawn().place(partialTick, new Vector3d());
        return new Vec3(at.x, at.y, at.z);
    }

    /** Its turn at {@code partialTick}, from hanging straight down, facing away ({@link LimbState#turn}). */
    public Quaternionf orientation(float partialTick, Quaternionf into) {
        return drawn().turn(partialTick, into);
    }

    /** How far its elbow (above 0) or knee (below) is bent, radians. */
    public float bend(float partialTick) {
        return drawn().bend(partialTick);
    }

    private LimbPrediction drawn() {
        body();
        return prediction;
    }

    /** How far below its place what it lies on is, turned and bent so (blocks). */
    public double depth(Quaternionf turn, float bend) {
        return body().depth(turn, bend);
    }

    /** The way it goes, blocks per tick, a little late: what hangs from it trails behind. */
    public Vec3 drift(float partialTick) {
        return previousDrift.lerp(drift, partialTick);
    }

    /**
     * On a client, as it shows up: it is drawn with its place at {@code place} and turned by {@code turn}, where the client
     * had the limb while it was still on the body, and joins its own place over the next ticks.
     */
    public void goOnFrom(Vec3 place, Quaternionfc turn, float partialTick) {
        drawn().drawFrom(new Vector3d(place.x, place.y, place.z), turn, partialTick);
    }

    // --- How it moves ---

    /** How fast it goes (blocks per tick). */
    public Vec3 motion() {
        Vector3d speed = body().speed();
        return new Vec3(speed.x, speed.y, speed.z);
    }

    /** Whether it lies still on the ground. */
    public boolean isResting() {
        return onGround() && motion().lengthSqr() < 1.0E-4;
    }

    /** Its physics, going on from what the server said. */
    private LimbRagdoll body() {
        if (body == null) {
            BodyKind kind = bodyKind();
            int build = entityData.get(DATA_BUILD);
            body = new LimbRagdoll(limb(), LimbBuild.byId(build % BABY), !limb().isHead() && kind.bends(), limb().isHead() && kind.isAlive(), build >= BABY, scale());
            LimbState start = told();
            if (start == null) start = new LimbState(new Vector3d(getX(), getY() + body.halfThickness(), getZ()), new Quaterniond(), 0.0, new Vector3d(), new Vector3d(), 0.0, false);
            body.set(start);
            if (level().isClientSide()) prediction = new LimbPrediction(body, entityData.get(DATA_AGE), entityData.get(DATA_KICKED));
        }
        return body;
    }

    /** Its box goes with its joint or middle, never in the block it hangs over. */
    private void moveAlong() {
        Vector3d at = body.place(1.0, new Vector3d());
        super.setPos(at.x, at.y - body.halfThickness(), at.z);
        setOnGround(body.isHeld());
    }

    /** Moved from outside (a command, a piston): on the server it goes on from there; a client waits to be told. */
    @Override
    public void setPos(double x, double y, double z) {
        if (body == null || ticking) {
            super.setPos(x, y, z);
        } else if (level().isClientSide()) {
            super.setPos(getX(), getY(), getZ());
        } else {
            Vector3d moved = new Vector3d(x - getX(), y - getY(), z - getZ());
            super.setPos(x, y, z);
            if (moved.lengthSquared() < 1.0E-12) return;
            LimbState now = body.state();
            body.set(new LimbState(moved.add(now.place()), now.turn(), now.bend(), now.speed(), now.spin(), now.bendSpeed(), false));
            say(body.state());
        }
    }

    // --- Ticking ---

    @Override
    public void tick() {
        ticking = true;
        super.tick();
        boolean client = level().isClientSide();
        if (!client && level().getGameTime() >= entityData.get(DATA_EXPIRES)) discard();
        if (!isRemoved()) {
            body();
            LevelWorld world = new LevelWorld(level());
            if (client && prediction.follow(this::told, entityData.get(DATA_AGE), entityData.get(DATA_KICKED), world)) landingSound(KICK_SOUND);
            boolean slept = body.isAsleep();
            // A stream or a blast: nothing else gives it a speed of its own.
            Vec3 pushed = getDeltaMovement();
            if (pushed.lengthSqr() > LEAST_PUSH) body.push(pushed.x, pushed.y, pushed.z);
            setDeltaMovement(Vec3.ZERO);
            List<Pusher> pushers = pushers();
            List<Blow> struck = blows;
            blows = List.of();
            boolean touched = body.tick(world, pushers, struck);
            ticks++;
            boolean kicked = !struck.isEmpty() || touched && ticks - touchedAt > LimbTuning.KICK_APART;
            if (touched) touchedAt = ticks;
            if (kicked) kickedAt = ticks;
            moveAlong();
            if (client) {
                prediction.ticked(pushers, struck, touched, kicked, body.isAsleep() && !slept);
                previousDrift = drift;
                drift = drift.lerp(motion(), LimbTuning.DRIFT_FOLLOW);
                double impact = Math.max(body.impact(), kicked ? KICK_SOUND : 0.0);
                if (impact > AUDIBLE_LANDING && ticks - soundAt >= SOUNDS_APART) landingSound(impact);
            } else if (body.isAsleep() ? !saidAsleep : saidAsleep || kicked || ticks - saidAt >= syncTicks()) {
                say(body.state());
            }
        }
        ticking = false;
    }

    /** The players who walk into it: all of them on the server; on a client its own, the others' kicks are the server's to tell. */
    private List<Pusher> pushers() {
        if ((prediction == null ? ticks : prediction.age()) < LimbTuning.PUSH_GRACE || ticksLeft(0.0F) < LimbTuning.SINK_TICKS) return List.of();
        AABB around = getBoundingBox().inflate(body.reach());
        if (!level().isClientSide()) return PlayerSteps.in(level(), around);
        for (Player player : level().players()) {
            AABB box = player.getBoundingBox();
            if (!player.isLocalPlayer() || !box.intersects(around)) continue;
            return Pushers.in(level(), box).stream().filter(pusher -> pusher.minX() == box.minX && pusher.minZ() == box.minZ).toList();
        }
        return List.of();
    }

    /** Where a line of {@code reach} from {@code from} along {@code way} (a unit vector) meets it; null if it does not, or it is sinking. */
    public Blow.@Nullable Aim aim(Vec3 from, Vec3 way, double reach) {
        if (ticksLeft(0.0F) < LimbTuning.SINK_TICKS) return null;
        return body().aim(from.x, from.y, from.z, way.x, way.y, way.z, reach, LimbTuning.BLOW_MARGIN);
    }

    /** A player strikes it: on the server, and at once on their own client. */
    public void strike(Blow blow) {
        if (ticksLeft(0.0F) < LimbTuning.SINK_TICKS) return;
        blows = new ArrayList<>(blows);
        blows.add(blow);
    }

    private int syncTicks() {
        return ticks - touchedAt <= LimbTuning.SYNC_TICKS ? LimbTuning.KICKED_SYNC_TICKS : LimbTuning.SYNC_TICKS;
    }

    // --- What the server says ---

    /** Tells the clients that it is so now. */
    private void say(LimbState state) {
        long[] packed = state.pack();
        for (int i = 0; i < packed.length; i++) entityData.set(DATA_STATE.get(i), packed[i]);
        entityData.set(DATA_AGE, ticks);
        entityData.set(DATA_KICKED, kickedAt);
        saidAt = ticks;
        saidAsleep = state.asleep();
    }

    @Nullable
    private LimbState told() {
        long[] packed = new long[LimbState.LONGS];
        for (int i = 0; i < packed.length; i++) packed[i] = entityData.get(DATA_STATE.get(i));
        return LimbState.unpack(packed);
    }

    private void landingSound(double speed) {
        soundAt = ticks;
        level().playLocalSound(getX(), getY(), getZ(), hitSound(bodyKind()), SoundSource.NEUTRAL, (float) Math.min(1.0, speed * 2.5), 0.7F + random.nextFloat() * 0.3F, false);
    }

    /** What a piece of a body made of {@code kind} sounds like, hitting something or hit. */
    public static SoundEvent hitSound(BodyKind kind) {
        return switch (kind) {
            case FLESH -> SoundEvents.SLIME_SQUISH_SMALL;
            case BONE -> SoundEvents.BONE_BLOCK_HIT;
            case WOOD -> SoundEvents.WOOD_HIT;
            case IRON -> SoundEvents.ANVIL_LAND;
            case POWDER -> SoundEvents.MOSS_STEP;
            case CHITIN -> SoundEvents.TURTLE_EGG_CRACK;
        };
    }

    // --- Nothing else: no damage, no attacks, never saved (see ModContent) ---

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return true;
    }

    //? if >=26.1 {
    /*@Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
    *///?} else {
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
    //?}
}
