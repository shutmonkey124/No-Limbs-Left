package fr.nolimbsleft.server;

import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.network.BlowSeenPayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.Struck;
import fr.nolimbsleft.ragdoll.Blow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The blows players strike on what is left of bodies (server). A torn-off limb or head is the server's: it is struck here, and moves the
 * same for everyone ({@link SeveredLimb}). Corpses and halves are each client's own: the others are told, and strike theirs.
 */
public final class Blows {

    /** Room for the latency between what the player saw and the server (blocks). */
    private static final double REACH_SLACK = 1.0;
    /** No further than this from the middle of a box can it be struck (blocks): the biggest of a giant's. */
    private static final double FARTHEST_OFF = 8.0;
    /** Who hears of a blow (blocks). */
    private static final double SEEN_FROM = 96.0;

    /** When each player last struck (game time). */
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private Blows() {}

    public static void struck(ServerPlayer player, Struck struck) {
        Blow blow = struck.blow();
        long now = player.level().getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now >= last && now - last < LimbTuning.BLOWS_APART) return;
        if (!player.isAlive() || player.isSpectator() || Grabs.isHeld(player) || !isFair(player, struck)) return;
        LAST.put(player.getUUID(), now);
        if (!(player.level() instanceof ServerLevel level)) return;
        //? if >=26.1 {
        /*// Before, the client's own swing tells the others.
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
        *///?}
        if (struck.what() == Struck.What.LIMB) {
            if (!(level.getEntity(struck.limb()) instanceof SeveredLimb limb) || limb.distanceToSqr(struck.at()) > FARTHEST_OFF * FARTHEST_OFF) return;
            limb.strike(blow);
        }
        for (ServerPlayer other : level.players()) {
            if (other != player && other.distanceToSqr(struck.at()) < SEEN_FROM * SEEN_FROM) ModNetwork.sendToPlayer(other, new BlowSeenPayload(struck));
        }
    }

    private static boolean isFair(ServerPlayer player, Struck struck) {
        Blow blow = struck.blow();
        double way = blow.wayX() * blow.wayX() + blow.wayY() * blow.wayY() + blow.wayZ() * blow.wayZ();
        double off = blow.offX() * blow.offX() + blow.offY() * blow.offY() + blow.offZ() * blow.offZ();
        return blow.isSound() && Math.abs(way - 1.0) < 0.01 && off < FARTHEST_OFF * FARTHEST_OFF && blow.strength() >= 0.0
                && blow.strength() <= LimbTuning.BLOW_SPRINTING + 1.0E-3
                && player.getEyePosition().distanceTo(struck.at()) <= LimbTuning.BLOW_REACH * Math.max(1.0F, player.getScale()) + REACH_SLACK;
    }

    static void forget(ServerPlayer player) {
        LAST.remove(player.getUUID());
    }
}
