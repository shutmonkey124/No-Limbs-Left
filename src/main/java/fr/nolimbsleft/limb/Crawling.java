package fr.nolimbsleft.limb;

import fr.nolimbsleft.server.EntityLimbs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

import java.util.function.BiPredicate;

/**
 * Both sides: a player without legs lies on the ground, in vanilla's swimming pose out of water (the
 * crawl: 0.6 block high, eyes at 0.4, drawn lying). The pose is decided where vanilla decides it, at
 * the end of every tick ({@code mixin.PlayerMixin}), by the server from {@link EntityLimbs} and by each
 * client from what the server sent it ({@link #setClientPresence}: common code never names a client
 * class). Both agree, so the local player's pose never fights the server's, which vanilla sends to the
 * other players. A spectator or a rider keeps vanilla's pose, and so do gliding, sleeping and swimming.
 */
public final class Crawling {

    private static BiPredicate<Player, Limb> clientPresence = (player, limb) -> true;

    private Crawling() {}

    /** Called by the client's setup: whether a player on this client still has a limb. */
    public static void setClientPresence(BiPredicate<Player, Limb> presence) {
        clientPresence = presence;
    }

    /** The pose {@code player} takes this tick, {@code vanilla} being the one vanilla chose. */
    public static Pose pose(Player player, Pose vanilla) {
        if (vanilla != Pose.STANDING && vanilla != Pose.CROUCHING) return vanilla;
        if (player.isSpectator() || player.isPassenger() || hasLeg(player)) return vanilla;
        return Pose.SWIMMING;
    }

    private static boolean hasLeg(Player player) {
        if (player instanceof ServerPlayer server) {
            return !EntityLimbs.isMissing(server, Limb.RIGHT_LEG) || !EntityLimbs.isMissing(server, Limb.LEFT_LEG);
        }
        return clientPresence.test(player, Limb.RIGHT_LEG) || clientPresence.test(player, Limb.LEFT_LEG);
    }
}
