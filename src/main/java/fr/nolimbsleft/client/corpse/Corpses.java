package fr.nolimbsleft.client.corpse;

import com.google.common.collect.Iterables;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.camera.Quake;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.ragdoll.Blow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The bodies that died of losing their head, kept lying on the ground (client only) for as long as the
 * halves of a split body, instead of vanishing with their entity. A body becomes a {@link Corpse} the frame
 * this client learns of its death ({@link #notice}); the game draws its entity as before, posed by the
 * corpse, and goes on once the level has removed it ({@link #withKept}, {@code mixin.client.ClientLevelMixin}):
 * the same renderer, model, clothes and stumps throughout. The entity itself is out of the level, as the
 * server wants it: nothing can hit, push or grab it. The local player's is a stand-in, the game not drawing
 * another {@code LocalPlayer} than the one played. A client that did not see the death has no corpse. Game thread only.
 */
public final class Corpses {

    private static final List<Corpse> CORPSES = new ArrayList<>();
    /** How each body that could lose its head was last drawn: where a corpse starts from. */
    private static final Map<LivingEntity, LastDrawn> LAST_DRAWN = new IdentityHashMap<>();
    private static long ticks;

    private static final class LastDrawn {
        final BodyPose pose = new BodyPose();
        /** The same, a tick or two before: how fast it moves; and the one that will be next. */
        BodyPose before = new BodyPose();
        BodyPose next = new BodyPose();
        int kept;
        final ItemStack[] armour = new ItemStack[Corpse.ARMOUR.length];
    }

    private Corpses() {}

    /** The corpses' clock: client ticks, and the frame's partial tick. */
    static float now(float partialTick) {
        return ticks + partialTick;
    }

    /** The corpse {@code entity} (the one that died, or what is drawn of it) is, or null. */
    @Nullable
    public static Corpse of(Entity entity) {
        for (Corpse corpse : CORPSES) if (corpse.dead == entity || corpse.body == entity) return corpse;
        return null;
    }

    /** Whether {@code entity} is not to be drawn, a stand-in being drawn for it. */
    public static boolean hides(Entity entity) {
        Corpse corpse = CORPSES.isEmpty() ? null : of(entity);
        return corpse != null && corpse.body != entity;
    }

    /** What {@code entity}, a corpse, takes up, for culling; null if it is none. */
    @Nullable
    public static AABB box(Entity entity, float partialTick) {
        Corpse corpse = CORPSES.isEmpty() ? null : of(entity);
        return corpse == null ? null : corpse.box(partialTick);
    }

    /** Where the light on {@code entity}, a corpse, is taken; {@code own} if it is none. */
    public static Vec3 lightProbe(Entity entity, Vec3 own, float partialTick) {
        Corpse corpse = CORPSES.isEmpty() ? null : of(entity);
        return corpse == null ? own : corpse.lightProbe(partialTick);
    }

    /** The entities the game is about to draw, the {@code level}'s own, and the corpses the level no longer has. */
    public static Iterable<Entity> withKept(Iterable<Entity> own) {
        if (CORPSES.isEmpty()) return own;
        List<Entity> kept = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        for (Corpse corpse : CORPSES) {
            if (!corpse.isKept() || corpse.body.level() != mc.level) continue;
            // Seen from the dead player's own eyes, inside it.
            if (mc.getCameraEntity() == corpse.dead && mc.options.getCameraType().isFirstPerson()) continue;
            kept.add(corpse.body);
        }
        return kept.isEmpty() ? own : Iterables.concat(own, kept);
    }

    // --- Dying ---

    /** The start of a frame: the bodies dead since the last become corpses before any is drawn. */
    public static void beginFrame(float partialTick) {
        notice(partialTick);
        for (Corpse corpse : CORPSES) {
            corpse.wearArmour();
            corpse.drawsBefore = corpse.draws;
            corpse.draws = 0;
        }
    }

    /** Every body without its head that this client now knows to be dead becomes a corpse. */
    public static void notice(float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (UUID headless : LimbPresence.headless()) {
            LivingEntity entity = LimbPresence.body(level, headless);
            if (entity == null || !entity.isDeadOrDying() || of(entity) != null) continue;
            BodyKind kind = LimbBodies.kind(entity);
            if (kind != null && kind.isAlive()) add(level, entity, partialTick);
        }
    }

    private static void add(ClientLevel level, LivingEntity entity, float partialTick) {
        LastDrawn last = LAST_DRAWN.remove(entity);
        ItemStack[] armour = new ItemStack[Corpse.ARMOUR.length];
        for (int i = 0; i < armour.length; i++) armour[i] = last != null && last.armour[i] != null ? last.armour[i] : entity.getItemBySlot(Corpse.ARMOUR[i]);
        float now = now(partialTick);
        boolean seen = last != null && now - last.pose.time < CorpseTuning.LAST_DRAWN_TICKS;
        BodyPose before = seen && last.kept > 1 && last.pose.time - last.before.time <= CorpseTuning.LAST_DRAWN_TICKS ? last.before : null;
        BodyPose start = seen ? last.pose
                : BodyPose.standing(entity.position(), Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot));
        if (LeggedBuild.of(LimbBodies.plan(entity)) != null) {
            // Its boxes are known from its model alone: never drawn, it dies as the game has it.
            if (last == null || last.pose.legged == null) return;
            start.legged = last.pose.legged;
        }
        LivingEntity body = entity instanceof LocalPlayer player ? standIn(level, player) : entity;
        int earlier = 0;
        for (Corpse corpse : CORPSES) if (corpse.dead.getUUID().equals(entity.getUUID())) earlier++;
        CORPSES.add(new Corpse(level, entity, body, LimbPresence.missing(entity), armour, start, before, GrabClient.asHeld(entity, partialTick) != null, earlier, now));
        int lying = 0;
        for (Corpse corpse : CORPSES) if (!corpse.isSinking()) lying++;
        for (Corpse corpse : CORPSES) {
            if (lying <= CorpseTuning.MAX_CORPSES) break;
            if (corpse.isSinking()) continue;
            corpse.sink();
            lying--;
        }
    }

    /** Another player that looks like {@code player}: the game draws only the one played as a {@code LocalPlayer}. */
    private static LivingEntity standIn(ClientLevel level, LocalPlayer player) {
        RemotePlayer standIn = new RemotePlayer(level, player.getGameProfile());
        standIn.setId(player.getId());
        var data = player.getEntityData().getNonDefaultValues();
        if (data != null) standIn.getEntityData().assignValues(data);
        //? if >=1.21 {
        standIn.getAttributes().assignAllValues(player.getAttributes());
        //?} else {
        /*standIn.getAttributes().assignValues(player.getAttributes());
        *///?}
        standIn.setPos(player.position());
        standIn.setYRot(player.getYRot());
        standIn.setOldPosAndRot();
        standIn.yBodyRot = standIn.yBodyRotO = player.yBodyRot;
        standIn.yHeadRot = standIn.yHeadRotO = player.yHeadRot;
        standIn.hurtTime = player.hurtTime;
        // Never ticked: not new either.
        standIn.tickCount = Math.max(1, player.tickCount);
        return standIn;
    }

    // --- Each tick ---

    /** The end of a client tick. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        notice(0.0F);
        LAST_DRAWN.keySet().removeIf(Entity::isRemoved);
        CORPSES.removeIf(corpse -> corpse.body.level() != level || corpse.isGone());
        for (Corpse corpse : CORPSES) {
            double landed = corpse.tick(level);
            if (landed > 0.0) thud(level, corpse);
            if (corpse.isKept()) keep(corpse);
        }
    }

    /** What the level no longer does for {@code corpse}'s entity: it follows the body, its hurt flash and its flames go out, its cape hangs still. */
    private static void keep(Corpse corpse) {
        LivingEntity body = corpse.body;
        body.setPos(corpse.pose(0.0F).place);
        body.setOldPosAndRot();
        if (body.hurtTime > 0) body.hurtTime--;
        body.clearFire();
        body.setSharedFlagOnFire(false);
        if (!(body instanceof AbstractClientPlayer player)) return;
        //? if >=26.1 {
        /*player.avatarState().tick(player.position(), Vec3.ZERO);
        *///?} else {
        player.xCloak = player.xCloakO = player.getX();
        player.yCloak = player.yCloakO = player.getY();
        player.zCloak = player.zCloakO = player.getZ();
        //?}
    }

    private static void thud(ClientLevel level, Corpse corpse) {
        Vec3 at = corpse.pose(0.0F).place;
        if (Corpse.isStiff(corpse.dead)) {
            Quake.shake(at, 1.0F);
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.8F, 0.5F, false);
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.NEUTRAL, 1.0F, 0.6F, false);
            return;
        }
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.GENERIC_SMALL_FALL, SoundSource.PLAYERS, 0.8F, 0.7F, false);
    }

    // --- Struck ---

    /** A corpse a line meets, and where. */
    public record Aimed(LivingEntity dead, Blow.Aim aim) {}

    /** The first corpse the line of {@code reach} from {@code from} along {@code way} meets, or null. */
    @Nullable
    public static Aimed aim(Vec3 from, Vec3 way, double reach) {
        Aimed nearest = null;
        for (Corpse corpse : CORPSES) {
            Blow.Aim aim = corpse.aim(from, way, nearest == null ? reach : nearest.aim().distance());
            if (aim != null) nearest = new Aimed(corpse.dead, aim);
        }
        return nearest;
    }

    /** The corpse of {@code owner} nearest to {@code at}, if there is one, takes {@code blow}; returns who it was. */
    @Nullable
    public static LivingEntity strike(UUID owner, Vec3 at, Blow blow) {
        Corpse nearest = null;
        for (Corpse corpse : CORPSES) {
            if (!corpse.dead.getUUID().equals(owner)) continue;
            if (nearest == null || corpse.pose(0.0F).place.distanceToSqr(at) < nearest.pose(0.0F).place.distanceToSqr(at)) nearest = corpse;
        }
        if (nearest == null) return null;
        nearest.strike(blow);
        return nearest.dead;
    }

    // --- Drawing ---

    /** How {@code entity} is drawn this frame is to be kept here, in case it dies; null if it cannot become a corpse. */
    @Nullable
    static BodyPose lastDrawn(LivingEntity entity, float partialTick) {
        BodyKind kind = LimbBodies.kind(entity);
        if (kind == null || !kind.isAlive() || entity.isDeadOrDying()) return null;
        LastDrawn last = LAST_DRAWN.computeIfAbsent(entity, drawn -> new LastDrawn());
        for (int i = 0; i < Corpse.ARMOUR.length; i++) last.armour[i] = entity.getItemBySlot(Corpse.ARMOUR[i]);
        float now = now(partialTick);
        // About to be drawn again: how it was is kept, now and then.
        if (last.pose.isMeasured() && (last.kept == 0 || last.pose.time - last.next.time >= CorpseTuning.SPEED_TICKS)) {
            BodyPose oldest = last.before;
            last.before = last.next;
            last.next = oldest;
            oldest.set(last.pose);
            last.kept++;
        }
        last.pose.time = now;
        return last.pose;
    }

    // --- For the automatic test ---

    public static int count() {
        return CORPSES.size();
    }

    /** How many times the corpse of {@code entity} was drawn in the last whole frame. */
    public static int drawn(Entity entity) {
        Corpse corpse = of(entity);
        return corpse == null ? 0 : corpse.drawsBefore;
    }

    /** Where each lies (world). */
    public static List<Vec3> places() {
        return CORPSES.stream().map(corpse -> corpse.pose(0.0F).place).toList();
    }

    /** Every corpse sinks from now, as at the end of its time. */
    public static void sinkAll() {
        CORPSES.forEach(Corpse::sink);
    }

    /** None sinks for as long again. */
    public static void lingerAll() {
        CORPSES.forEach(Corpse::linger);
    }

    /** Leaving the world. */
    public static void clear() {
        CORPSES.clear();
        LAST_DRAWN.clear();
    }
}
