package fr.nolimbsleft.server;

import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.ragdoll.Pusher;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * How the players walk, as the server's ragdolls feel them ({@link Pusher}). A player's move packets leave no trace of a speed on the server
 * (its last place is set along with its place), and come late or two at once: here over their last two ticks, and never faster than a player.
 */
public final class PlayerSteps {

    /** Where a player was at the end of the last two server ticks, the latest first. */
    private record Steps(Level level, Vec3 last, Vec3 before) {}

    private static final Map<UUID, Steps> STEPS = new HashMap<>();

    private PlayerSteps() {}

    /** The end of a server tick. */
    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Steps steps = STEPS.get(player.getUUID());
            Vec3 at = player.position();
            STEPS.put(player.getUUID(), new Steps(player.level(), at, steps == null || steps.level() != player.level() ? at : steps.last()));
        }
    }

    static void forget(Player player) {
        STEPS.remove(player.getUUID());
    }

    /** The players in {@code region} (world) of {@code level}, moving as they do: not spectators, nor anyone dead or carried. */
    public static List<Pusher> in(Level level, AABB region) {
        List<Pusher> pushers = List.of();
        for (Player player : level.players()) {
            AABB box = player.getBoundingBox();
            Steps steps = STEPS.get(player.getUUID());
            if (!box.intersects(region) || steps == null || steps.level() != level || player.isSpectator() || !player.isAlive() || player.isPassenger()) continue;
            // This tick's moves have come already: from two ticks ago to now.
            Vec3 speed = player.position().subtract(steps.before()).scale(0.5);
            double fast = speed.horizontalDistance();
            // Moved there from afar: they push nothing on their way.
            double kept = fast > LimbTuning.MOVED_AFAR ? 0.0 : Math.min(1.0, LimbTuning.MAX_PUSH_SPEED / Math.max(fast, 1.0E-6));
            if (pushers.isEmpty()) pushers = new ArrayList<>();
            pushers.add(new Pusher(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, speed.x * kept, speed.y * kept, speed.z * kept));
        }
        return pushers;
    }
}
