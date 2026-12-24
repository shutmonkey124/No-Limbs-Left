package fr.nolimbsleft.server;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.api.LimbRules;
import fr.nolimbsleft.grab.ClimbGeometry;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.grab.TearTimes;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SpiderBody;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Players grabbing players, or mobs built like them ({@link LimbBodies}) (server, which decides
 * everything). A player close enough to another, in sight, with at least one arm, grabs them: the one
 * held becomes the grabber's passenger (a mob's AI stands still meanwhile, {@code mixin.MobMixin}), placed facing
 * them at their hands' height ({@link GrabGeometry}, applied by {@code mixin.EntityMixin} on every side),
 * and the grabber is slowed. The grabber can then tear a limb off: the tear runs for
 * {@link GrabTuning#snapTick} ticks, the limb goes at the snap ({@link EntityLimbs#pullOff}). Or the
 * head: it goes at {@link GrabTuning#HEAD_SNAP_TICK}, stays in the hand while the spine comes out, and is
 * thrown at {@link GrabTuning#HEAD_THROW_TICK} (or when the grab ends before); a victim the loss kills
 * ({@link DecapitationDeaths}) is let go when the scene is over, and dies then. Or split them in half,
 * with both hands on the skull: the clients play it all from the request; at
 * {@link GrabTuning#SPLIT_KILL_TICK} the server lets go and the body dies ({@link Dismemberment#splitInHalf}).
 * Let go on request, and whenever either is hurt (not once a split has begun) or dies, leaves, changes
 * world, stops riding, or the grabber has no arm left. Clients learn each change ({@link GrabStatePayload}). Who may grab whom is
 * another mod's to say if it sets a rule ({@link LimbRules}, players held only), otherwise the server
 * setting {@code allow_grabbing}'s. Server thread only.
 */
public final class Grabs {

    private static final ResourceLocation HOLDING_MODIFIER = NoLimbsLeft.id("holding");
    //? if <1.20.5 {
    /*private static final UUID HOLDING_MODIFIER_UUID = UUID.nameUUIDFromBytes(HOLDING_MODIFIER.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    *///?}
    /** Room for the latency between what the grabber saw and the server (blocks). */
    private static final double REACH_SLACK = 0.5;

    /** By the grabber's UUID. */
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    private static final Set<UUID> HELD = new HashSet<>();
    /** Those who threw their climber off in the last tick. */
    private static final List<GolemRide> THROWN_OFF = new ArrayList<>();
    private static boolean mounting;

    private static final class Hold {
        final ServerPlayer grabber;
        final LivingEntity held;
        final TearTimes times;
        /** An iron golem, which the grabber hangs on to; null: held up. */
        @Nullable
        final GolemRide ride;
        float grabberHealth;
        float heldHealth;
        int grabberHurtTime;
        int heldHurtTime;
        @Nullable
        Limb tearing;
        Limb hand = Limb.RIGHT_ARM;
        int tearTicks;
        /** The first of a spider's two legs torn off, the second still to go ({@link GrabTuning#SPIDER_SECOND_SNAP_TICK}). */
        boolean secondLeg;
        /** A head torn off, still in the grabber's hand (thrown at {@link GrabTuning#HEAD_THROW_TICK}). */
        boolean headInHand;
        boolean splitting;
        int splitTicks;

        Hold(ServerPlayer grabber, LivingEntity held) {
            this.grabber = grabber;
            this.held = held;
            times = TearTimes.of(LimbBodies.kind(held));
            ride = LimbBodies.plan(held).hold() == BodyPlan.Hold.CLIMBED && held instanceof Mob golem ? new GolemRide(golem, grabber) : null;
            remember();
        }

        void remember() {
            grabberHealth = grabber.getHealth();
            heldHealth = held.getHealth();
            grabberHurtTime = grabber.hurtTime;
            heldHurtTime = held.hurtTime;
        }

        boolean hurt() {
            return grabber.getHealth() < grabberHealth || held.getHealth() < heldHealth
                    || grabber.hurtTime > grabberHurtTime || held.hurtTime > heldHurtTime;
        }

        GrabStatePayload state(boolean fresh) {
            GrabGeometry.setLongArms(ServerConfig.grabLongArms());
            return new GrabStatePayload(grabber.getId(), held.getId(), fresh ? tearing : null, fresh ? hand : null, fresh, GrabGeometry.longArms(),
                    fresh && splitting);
        }
    }

    private Grabs() {}

    /** True only while the server mounts a held player on their grabber: a player may then carry another ({@code mixin.mc26.EntityMixin}). */
    public static boolean isMounting() {
        return mounting;
    }

    /** Whether {@code entity} is held by a grabber (a mob held thinks of nothing else: {@code mixin.MobMixin}). */
    public static boolean isHeld(Entity entity) {
        return HELD.contains(entity.getUUID());
    }

    /** Whether the head of {@code entity}, held, is being torn off, or gone: a creeper's fuse is out ({@code mixin.CreeperMixin}). */
    public static boolean isDefused(LivingEntity entity) {
        for (Hold hold : HOLDS.values()) if (hold.held == entity && hold.tearing == Limb.HEAD) return true;
        return EntityLimbs.isMissing(entity, Limb.HEAD);
    }

    public static void request(ServerPlayer player, GrabActionPayload action) {
        Hold hold = HOLDS.get(player.getUUID());
        switch (action.action()) {
            case GRAB -> {
                Entity target = player.level().getEntity(action.target());
                if (hold == null && target instanceof LivingEntity victim && LimbBodies.canBeGrabbed(victim) && canGrab(player, victim)) grab(player, victim);
            }
            case RELEASE -> {
                if (hold != null) release(hold);
            }
            case TEAR -> {
                if (hold != null && action.limb() != null) tear(hold, action.limb());
            }
            case SPLIT -> {
                if (hold != null) split(hold);
            }
        }
    }

    private static boolean canGrab(ServerPlayer grabber, LivingEntity victim) {
        if (grabber == victim || grabber.level() != victim.level() || !mayGrab(grabber, victim)) return false;
        if (!grabber.isAlive() || !victim.isAlive() || grabber.isSpectator() || victim.isSpectator()) return false;
        if (HELD.contains(grabber.getUUID()) || HELD.contains(victim.getUUID()) || HOLDS.containsKey(victim.getUUID())) return false;
        if (grabber.isPassenger() || grabber.isVehicle() || victim.isPassenger() || victim.isVehicle()) return false;
        if (!hasArm(grabber)) return false;
        return distanceToBox(grabber.getEyePosition(), victim.getBoundingBox()) <= GrabTuning.REACH * grabber.getScale() + REACH_SLACK
                && grabber.hasLineOfSight(victim);
    }

    private static void grab(ServerPlayer grabber, LivingEntity victim) {
        if (LimbBodies.plan(victim).hold() == BodyPlan.Hold.CLIMBED) {
            climb(grabber, victim);
            return;
        }
        VillagerRules.onGrabbed(victim);
        boolean mounted;
        mounting = true;
        try {
            //? if >=26.1 {
            /*mounted = victim.startRiding(grabber, true, false);
            *///?} else {
            mounted = victim.startRiding(grabber, true);
            //?}
        } finally {
            mounting = false;
        }
        if (!mounted) return;
        Hold hold = new Hold(grabber, victim);
        HOLDS.put(grabber.getUUID(), hold);
        HELD.add(victim.getUUID());
        slow(grabber, true);
        face(hold);
        // The hold first: a client never sees a player riding another without knowing it is held.
        broadcast(hold, hold.state(true));
        // The grabber's own client is not among those tracking the grabber: it must learn of its passenger too.
        grabber.connection.send(new ClientboundSetPassengersPacket(grabber));
    }

    /** {@code grabber} hangs on to {@code victim}, too heavy to lift: they ride it. */
    private static void climb(ServerPlayer grabber, LivingEntity victim) {
        Hold hold = new Hold(grabber, victim);
        HOLDS.put(grabber.getUUID(), hold);
        HELD.add(victim.getUUID());
        // The hold first, here too: it says where on its back they are from the first tick.
        broadcast(hold, hold.state(true));
        if (!hold.ride.mount()) release(hold);
    }

    private static void tear(Hold hold, Limb limb) {
        if (hold.tearing != null || hold.splitting || !LimbBodies.plan(hold.held).canTear(limb) || EntityLimbs.missing(hold.held).contains(limb)) return;
        Set<Limb> grabberMissing = EntityLimbs.missing(hold.grabber);
        Limb hand = switch (LimbBodies.plan(hold.held)) {
            case GOLEM -> ClimbGeometry.hand(limb);
            case SPIDER -> SpiderBody.hand(limb);
            default -> GrabGeometry.nearestHand(grabberFrame(hold), heldFrame(hold), limb);
        };
        if (grabberMissing.contains(hand)) hand = hand == Limb.RIGHT_ARM ? Limb.LEFT_ARM : Limb.RIGHT_ARM;
        if (grabberMissing.contains(hand)) return;
        hold.tearing = limb;
        hold.hand = hand;
        hold.tearTicks = 0;
        if (hold.ride != null) hold.ride.climb().tear(limb);
        broadcast(hold, hold.state(true));
    }

    /**
     * Both of the grabber's hands take the skull: a body with its head, grown (a baby's model is drawn
     * otherwise), held by a grabber with both arms, and nothing else under way.
     */
    private static void split(Hold hold) {
        if (hold.tearing != null || hold.splitting || hold.held.isBaby() || !LimbBodies.plan(hold.held).splits()) return;
        if (EntityLimbs.missing(hold.held).contains(Limb.HEAD)) return;
        Set<Limb> grabberMissing = EntityLimbs.missing(hold.grabber);
        if (grabberMissing.contains(Limb.RIGHT_ARM) || grabberMissing.contains(Limb.LEFT_ARM)) return;
        hold.splitting = true;
        hold.splitTicks = 0;
        broadcast(hold, hold.state(true));
    }

    /** Once per server tick: lets go of the holds that must end, advances the tears and splits. */
    public static void tick(MinecraftServer server) {
        THROWN_OFF.forEach(GolemRide::fling);
        THROWN_OFF.clear();
        for (Hold hold : new ArrayList<>(HOLDS.values())) {
            if (!stillHolds(hold)) {
                release(hold);
                continue;
            }
            hold.remember();
            face(hold);
            if (hold.ride != null && !hold.ride.tick()) {
                release(hold);
                THROWN_OFF.add(hold.ride);
                continue;
            }
            if (hold.splitting && ++hold.splitTicks >= GrabTuning.SPLIT_KILL_TICK) {
                // The halves lie on the ground for every client by now: the body goes.
                release(hold);
                Dismemberment.splitInHalf(hold.held, hold.grabber);
                continue;
            }
            if (hold.tearing == null) continue;
            hold.tearTicks++;
            boolean head = hold.tearing.isHead();
            if (hold.tearTicks == hold.times.snap(hold.tearing)) {
                boolean torn = EntityLimbs.pullOff(hold.held, hold.tearing, heldFrame(hold), carried(hold), hold.grabber);
                hold.headInHand = head && torn;
                if (torn && hold.ride != null) hold.ride.climb().torn(hold.tearing);
                if (torn && !head) VillagerRules.maimed(hold.held, hold.grabber);
                hold.secondLeg = torn && GrabTuning.tearsLegs(LimbBodies.plan(hold.held), hold.tearing);
            }
            if (hold.secondLeg && hold.tearTicks == hold.times.second()) {
                hold.secondLeg = false;
                SpiderLimbs.pulledOff(hold.held, SpiderBody.leg(hold.tearing, true), heldFrame(hold), carried(hold));
            }
            if (head && hold.tearTicks == hold.times.headThrow()) throwHead(hold);
            if (hold.tearTicks >= hold.times.total(hold.tearing)) {
                hold.tearing = null;
                if (hold.ride != null) hold.ride.climb().tear(null);
                // The scene is over: a victim the head's loss kills is let down, and dies then.
                if (head && DecapitationDeaths.isPending(hold.held)) release(hold);
            }
        }
    }

    private static boolean stillHolds(Hold hold) {
        ServerPlayer grabber = hold.grabber;
        LivingEntity held = hold.held;
        return mayKeepHolding(grabber, held) && grabber.isAlive() && held.isAlive() && !grabber.isRemoved() && !held.isRemoved()
                && !grabber.isSpectator() && !held.isSpectator() && isMounted(hold) && grabber.level() == held.level()
                && hasArm(grabber) && (hold.splitting || !hold.hurt());
    }

    /** Whether one of the two still rides the other. */
    private static boolean isMounted(Hold hold) {
        return hold.ride != null ? hold.grabber.getVehicle() == hold.held : hold.held.getVehicle() == hold.grabber;
    }

    /** Another mod's rules are about players: a mob held is the server setting's alone. */
    private static boolean mayGrab(ServerPlayer grabber, LivingEntity victim) {
        return allowed(victim instanceof ServerPlayer player ? LimbRules.mayGrab(grabber, player) : LimbRules.Verdict.DEFAULT);
    }

    private static boolean mayKeepHolding(ServerPlayer grabber, LivingEntity held) {
        return allowed(held instanceof ServerPlayer player ? LimbRules.mayKeepHolding(grabber, player) : LimbRules.Verdict.DEFAULT);
    }

    /** A rule's verdict, the server setting {@code allow_grabbing} deciding when the rule leaves it. */
    private static boolean allowed(LimbRules.Verdict verdict) {
        return verdict == LimbRules.Verdict.ALLOW || verdict == LimbRules.Verdict.DEFAULT && ServerConfig.allowGrabbing();
    }

    /** The bodies' turns follow the grabber's facing: the held player faces them, the torn limb is found there. */
    private static void face(Hold hold) {
        // On its back, the grabber goes where it turns ({@link GolemRide}).
        if (hold.ride != null) return;
        hold.grabber.yBodyRot = hold.grabber.getYRot();
        float heldYaw = GrabGeometry.heldYaw(hold.grabber.getYRot());
        hold.held.yBodyRot = heldYaw;
        // A mob's turn is the server's to send (a player's own client turns them).
        if (!(hold.held instanceof ServerPlayer)) {
            hold.held.setYRot(heldYaw);
            hold.held.setYHeadRot(heldYaw);
        }
    }

    /**
     * The head in the grabber's hand goes, from where it is on the tear's timeline; a mob, its spine out,
     * dies of it then (a player's fate is decided at the snap: {@link EntityLimbs#pullOff}).
     */
    private static void throwHead(Hold hold) {
        if (!hold.headInHand) return;
        hold.headInHand = false;
        if (hold.ride != null) Dismemberment.throwGolemHead(hold.held, heldFrame(hold));
        else Dismemberment.throwHead(hold.held, heldFrame(hold), GrabGeometry.headPull(hold.tearTicks), GrabGeometry.headDrop(hold.tearTicks), carried(hold));
        if (!(hold.held instanceof ServerPlayer)) Dismemberment.decapitated(hold.held, hold.grabber);
    }

    private static Vec3 carried(Hold hold) {
        return hold.grabber.position().subtract(hold.grabber.xo, hold.grabber.yo, hold.grabber.zo);
    }

    private static void release(Hold hold) {
        // A head still in hand falls from it, and so does the leg being pulled after the first of its pair.
        throwHead(hold);
        if (hold.secondLeg) SpiderLimbs.dropSecond(hold.held, hold.tearing, heldFrame(hold), carried(hold));
        hold.secondLeg = false;
        HOLDS.remove(hold.grabber.getUUID());
        HELD.remove(hold.held.getUUID());
        if (hold.ride != null) hold.ride.end();
        else slow(hold.grabber, false);
        // The held player is let down where they were held (mixin.EntityMixin, dismount place).
        if (hold.held.getVehicle() == hold.grabber) {
            hold.held.stopRiding();
            hold.grabber.connection.send(new ClientboundSetPassengersPacket(hold.grabber));
        }
        broadcast(hold, GrabStatePayload.released(hold.grabber.getId()));
        DecapitationDeaths.onLetGo(hold.held, hold.grabber);
    }

    /** {@code watcher} starts seeing {@code target}: if they hold someone or are held, the watcher learns it (not the tear under way). */
    static void onStartTracking(ServerPlayer watcher, LivingEntity target) {
        for (Hold hold : HOLDS.values()) {
            if (hold.grabber == target || hold.held == target) ModNetwork.sendToPlayer(watcher, hold.state(false));
        }
    }

    /** Is a limb or the head being torn off {@code player}, or are they being split, held (until the tear's last tick)? */
    public static boolean isBeingTorn(ServerPlayer player) {
        for (Hold hold : HOLDS.values()) if (hold.held == player && (hold.tearing != null || hold.splitting)) return true;
        return false;
    }

    /** The grabber tearing {@code player}'s head off, holding them (until the scene's last tick), or null. */
    @Nullable
    static ServerPlayer headTearer(ServerPlayer player) {
        for (Hold hold : HOLDS.values()) if (hold.held == player && hold.tearing == Limb.HEAD) return hold.grabber;
        return null;
    }

    /** Ends any hold {@code player} is part of, as grabber or held. */
    public static void letGo(ServerPlayer player) {
        for (Hold hold : new ArrayList<>(HOLDS.values())) {
            if (hold.grabber == player || hold.held == player) release(hold);
        }
    }

    private static BodyFrame grabberFrame(Hold hold) {
        return new BodyFrame(hold.grabber.position(), hold.grabber.getYRot(), hold.grabber.getScale());
    }

    private static BodyFrame heldFrame(Hold hold) {
        return new BodyFrame(hold.held.position(), hold.ride != null ? hold.held.getYRot() : GrabGeometry.heldYaw(hold.grabber.getYRot()), LimbBodies.frameScale(hold.held));
    }

    private static boolean hasArm(LivingEntity player) {
        Set<Limb> missing = EntityLimbs.missing(player);
        return !missing.contains(Limb.RIGHT_ARM) || !missing.contains(Limb.LEFT_ARM);
    }

    private static double distanceToBox(Vec3 point, AABB box) {
        double x = Math.max(Math.max(box.minX - point.x, 0.0), point.x - box.maxX);
        double y = Math.max(Math.max(box.minY - point.y, 0.0), point.y - box.maxY);
        double z = Math.max(Math.max(box.minZ - point.z, 0.0), point.z - box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** To both players and everyone in their worlds (a superset of those who see them, as {@link EntityLimbs} does). */
    private static void broadcast(Hold hold, ModPayload payload) {
        Set<ServerPlayer> to = new HashSet<>();
        if (hold.grabber.level() instanceof ServerLevel level) to.addAll(level.players());
        if (hold.held.level() instanceof ServerLevel level) to.addAll(level.players());
        to.add(hold.grabber);
        if (hold.held instanceof ServerPlayer heldPlayer) to.add(heldPlayer);
        for (ServerPlayer player : to) ModNetwork.sendToPlayer(player, payload);
    }

    /** Holding someone slows the grabber down and shortens their jumps (synced to their client like any attribute). */
    private static void slow(ServerPlayer grabber, boolean on) {
        //? if >=1.20.5 {
        modify(grabber.getAttribute(Attributes.MOVEMENT_SPEED), on, GrabTuning.HOLDING_SPEED);
        modify(grabber.getAttribute(Attributes.JUMP_STRENGTH), on, GrabTuning.HOLDING_JUMP);
        //?} else {
        /*modify(grabber.getAttribute(Attributes.MOVEMENT_SPEED), on, GrabTuning.HOLDING_SPEED);
        *///?}
    }

    private static void modify(@Nullable AttributeInstance attribute, boolean on, double factor) {
        if (attribute == null) return;
        //? if >=1.20.5 {
        attribute.removeModifier(HOLDING_MODIFIER);
        if (on) attribute.addTransientModifier(new AttributeModifier(HOLDING_MODIFIER, factor - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        //?} else {
        /*attribute.removeModifier(HOLDING_MODIFIER_UUID);
        if (on) attribute.addTransientModifier(new AttributeModifier(HOLDING_MODIFIER_UUID, HOLDING_MODIFIER.toString(), factor - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        *///?}
    }
}
