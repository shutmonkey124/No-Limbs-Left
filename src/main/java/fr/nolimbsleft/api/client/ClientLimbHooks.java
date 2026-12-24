package fr.nolimbsleft.api.client;

import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

/**
 * Client-side hooks another mod plugs in at startup, from its client entry point.
 *
 * <p>A mod that moves the local player its own way (instead of vanilla's {@code travel}) declares it with
 * {@link #setMovementOwner}: this mod's missing-limb handicaps on vanilla movement then stand aside, and
 * that mod applies its own (reading the same limb presence).
 */
public final class ClientLimbHooks {

    private static Predicate<Player> movementOwned = player -> false;

    private ClientLimbHooks() {}

    public static void setMovementOwner(Predicate<Player> ownsMovement) {
        movementOwned = ownsMovement;
    }

    /** Does another mod move this player this tick (so this mod must not apply its handicaps)? */
    public static boolean isMovementOwned(Player player) {
        return movementOwned.test(player);
    }
}
