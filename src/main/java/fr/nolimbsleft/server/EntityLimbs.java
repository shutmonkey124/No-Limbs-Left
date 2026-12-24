package fr.nolimbsleft.server;

import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SpiderBody;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.network.LimbStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The limbs (and head) each player, or each mob built like one ({@link LimbBodies}), is missing, held by
 * the server and shared with the clients ({@link LimbStatePayload}), which draw and pose only the limbs
 * present.
 *
 * <p>Lifetime of a player's: joining whole, every limb back when respawning after death (not when coming
 * back from the End, which also respawns), kept across dimension changes, forgotten on logging out. A
 * mob's: until it is removed from its world (dead and gone, despawned, unloaded with its chunk, through a
 * portal); its corpse keeps its wounds while it falls. Nothing is saved: a mob unloaded and loaded again
 * is whole. A change is sent to every player in the same world (a superset of those tracking the body;
 * clients keep the state by UUID); a player who starts tracking it later gets it then. Clients without
 * the mod are never sent anything. What missing limbs change for a mob is {@link MobHandicaps}'s.
 * Server thread only.
 */
public final class EntityLimbs {

    private static final Map<UUID, EnumSet<Limb>> MISSING = new HashMap<>();
    /** The mobs (not players) missing something, kept to uphold their handicaps every tick. */
    private static final Map<UUID, LivingEntity> MOBS = new HashMap<>();

    private EntityLimbs() {}

    public static Set<Limb> missing(LivingEntity entity) {
        EnumSet<Limb> missing = MISSING.get(entity.getUUID());
        return missing == null ? EnumSet.noneOf(Limb.class) : EnumSet.copyOf(missing);
    }

    public static boolean isMissing(LivingEntity entity, Limb limb) {
        EnumSet<Limb> missing = MISSING.get(entity.getUUID());
        return missing != null && missing.contains(limb);
    }

    /**
     * Tears these limbs off (those already missing stay so): each is thrown off the body
     * ({@link Dismemberment}) and the clients see the tear. Returns whether anything changed; nothing
     * does for an entity that cannot lose its limbs.
     */
    public static boolean remove(LivingEntity entity, Collection<Limb> limbs) {
        if (!LimbBodies.canLoseLimbs(entity)) return false;
        Set<Limb> missing = missing(entity);
        EnumSet<Limb> torn = EnumSet.noneOf(Limb.class);
        for (Limb limb : limbs) if (LimbBodies.plan(entity).canTear(limb) && missing.add(limb)) torn.add(limb);
        if (torn.isEmpty()) return false;
        set(entity, missing, true);
        Dismemberment.tear(entity, torn);
        if (torn.contains(Limb.HEAD)) Dismemberment.decapitated(entity, null);
        return true;
    }

    /**
     * Tears {@code limb} off by {@code grabber}'s pull, the body placed as {@code frame} (held, it faces the
     * grabber whatever its own rotation): a limb is thrown the pull's way ({@link Dismemberment#pulledOff}),
     * (the first of a spider's two legs: {@link Grabs} has the second follow),
     * the head stays in the grabber's hand ({@code Grabs} throws it later; a mob dies once its spine is
     * out and its head thrown, {@link Grabs}). Returns whether it was there.
     */
    public static boolean pullOff(LivingEntity entity, Limb limb, BodyFrame frame, Vec3 carried, ServerPlayer grabber) {
        Set<Limb> missing = missing(entity);
        if (!missing.add(limb)) return false;
        set(entity, missing, true);
        if (limb.isHead() && entity instanceof ServerPlayer) Dismemberment.decapitated(entity, grabber);
        else if (GrabTuning.tearsLegs(LimbBodies.plan(entity), limb)) SpiderLimbs.pulledOff(entity, SpiderBody.leg(limb, false), frame, carried);
        else if (!limb.isHead()) Dismemberment.pulledOff(entity, limb, frame, carried);
        return true;
    }

    /** Gives these limbs back; returns whether anything changed. */
    public static boolean restore(LivingEntity entity, Collection<Limb> limbs) {
        Set<Limb> missing = missing(entity);
        if (!missing.removeAll(limbs)) return false;
        set(entity, missing, false);
        return true;
    }

    /** Joining: the player's own client learns its state (whole, as nothing is kept across logins). */
    static void onJoined(ServerPlayer player) {
        ModNetwork.sendToPlayer(player, payload(player, false));
    }

    /** Respawning: every limb back after a death; the state as it was after leaving the End. */
    static void onRespawned(ServerPlayer player, boolean fromEnd) {
        if (fromEnd) ModNetwork.sendToPlayer(player, payload(player, false));
        else set(player, EnumSet.noneOf(Limb.class), false);
    }

    static void onStartTracking(ServerPlayer watcher, LivingEntity target) {
        if (MISSING.containsKey(target.getUUID()) || target instanceof ServerPlayer) ModNetwork.sendToPlayer(watcher, payload(target, false));
    }

    /** A player logged out. */
    static void forget(ServerPlayer player) {
        MISSING.remove(player.getUUID());
    }

    /**
     * {@code entity} has left its world (players aside: their own events say what becomes of them): its
     * state goes, and the clients that knew it forget it.
     */
    public static void onRemoved(Entity entity) {
        if (entity instanceof ServerPlayer || !(entity instanceof LivingEntity living) || !MISSING.containsKey(entity.getUUID())) return;
        MISSING.remove(entity.getUUID());
        MOBS.remove(entity.getUUID());
        MobHandicaps.forget(living);
        broadcast(living, new LimbStatePayload(entity.getUUID(), EnumSet.noneOf(Limb.class), false));
    }

    /** Once per server tick: the mobs' handicaps hold (what their missing hands picked up falls again). */
    static void tick() {
        for (LivingEntity mob : new ArrayList<>(MOBS.values())) {
            EnumSet<Limb> missing = MISSING.get(mob.getUUID());
            if (missing != null && mob.isAlive()) MobHandicaps.tick(mob, missing);
        }
    }

    /** @param torn whether the limbs newly missing were torn off just now (the clients show it), not just synced */
    private static void set(LivingEntity entity, Set<Limb> missing, boolean torn) {
        if (missing.isEmpty()) MISSING.remove(entity.getUUID());
        else MISSING.put(entity.getUUID(), EnumSet.copyOf(missing));
        if (!(entity instanceof ServerPlayer)) {
            if (missing.isEmpty()) MOBS.remove(entity.getUUID());
            else MOBS.put(entity.getUUID(), entity);
            MobHandicaps.apply(entity, missing);
        }
        broadcast(entity, payload(entity, torn));
    }

    /** To the player itself, and every player in the same world. */
    private static void broadcast(LivingEntity entity, LimbStatePayload payload) {
        if (entity instanceof ServerPlayer player) ModNetwork.sendToPlayer(player, payload);
        if (!(entity.level() instanceof ServerLevel level)) return;
        for (ServerPlayer other : level.players()) {
            if (other != entity) ModNetwork.sendToPlayer(other, payload);
        }
    }

    private static LimbStatePayload payload(LivingEntity entity, boolean torn) {
        return new LimbStatePayload(entity.getUUID(), missing(entity), torn);
    }
}
