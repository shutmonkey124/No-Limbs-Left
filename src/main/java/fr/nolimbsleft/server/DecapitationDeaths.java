package fr.nolimbsleft.server;

import fr.nolimbsleft.api.LimbRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Death by decapitation (server). Losing the head kills, unless another mod's rule ({@link LimbRules}) or
 * the server setting {@code decapitation_kills} says otherwise: at once when nobody holds the head (the
 * limb command), or, when a grabber tore it off, once the hold ends ({@link Grabs} lets go at the end of
 * the scene), so that the spine coming out, the head held up and thrown play to their end for everyone and
 * the victim's death screen only comes after. That grabber is credited with the kill. Called by
 * {@link Dismemberment#decapitated} and {@link Grabs}. Server thread only.
 *
 * <p>The damage types go through everything ({@link ModDamage}).
 */
final class DecapitationDeaths {

    /** Players whose head a grabber tore off, still held, who die when let go: by UUID, their grabber's. */
    private static final Map<UUID, UUID> DUE = new HashMap<>();

    private DecapitationDeaths() {}

    static void onDecapitated(ServerPlayer player) {
        if (!kills(player)) return;
        ServerPlayer grabber = Grabs.headTearer(player);
        if (grabber != null) DUE.put(player.getUUID(), grabber.getUUID());
        else kill(player, null);
    }

    /** Is {@code held} a player to die when the hold they are in ends? */
    static boolean isPending(LivingEntity held) {
        return DUE.containsKey(held.getUUID());
    }

    /** The hold {@code held} was in, by {@code grabber}, has ended: if it took their head, they die now. */
    static void onLetGo(LivingEntity held, ServerPlayer grabber) {
        UUID killer = DUE.remove(held.getUUID());
        if (killer != null && held instanceof ServerPlayer player) kill(player, killer.equals(grabber.getUUID()) ? grabber : null);
    }

    static void forget(ServerPlayer player) {
        DUE.remove(player.getUUID());
    }

    private static boolean kills(ServerPlayer player) {
        LimbRules.Verdict verdict = LimbRules.decapitationKills(player);
        return verdict == LimbRules.Verdict.ALLOW || verdict == LimbRules.Verdict.DEFAULT && ServerConfig.decapitationKills();
    }

    private static void kill(ServerPlayer player, @Nullable ServerPlayer killer) {
        ModDamage.kill(player, ModDamage.HEAD_TORN_OFF, killer, ModDamage.DECAPITATED);
    }
}
