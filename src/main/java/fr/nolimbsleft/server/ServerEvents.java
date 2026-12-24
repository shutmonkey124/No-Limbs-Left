package fr.nolimbsleft.server;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * The server-side loader events, whatever the loader: its glue ({@code fr.nolimbsleft.platform.<loader>})
 * calls these and nothing else. What vanilla code gives a clean hook for goes through the common mixins
 * instead ({@code fr.nolimbsleft.mixin}).
 */
public final class ServerEvents {

    private ServerEvents() {}

    /** The server's commands are being built (at startup, and on {@code /reload}). */
    public static void onRegisterCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        LimbCommand.register(dispatcher);
    }

    /** The player has joined: its client is ready to receive the mod's packets. */
    public static void onLoggedIn(ServerPlayer player) {
        EntityLimbs.onJoined(player);
    }

    /**
     * {@code player} is the new entity after respawning: after a death, or when leaving the End
     * ({@code fromEnd}, the same player going on).
     */
    public static void onRespawned(ServerPlayer player, boolean fromEnd) {
        EntityLimbs.onRespawned(player, fromEnd);
    }

    /** {@code watcher} starts seeing {@code target} (it comes into range, or joins): send it the target's state. */
    public static void onStartTracking(ServerPlayer watcher, Entity target) {
        if (target instanceof LivingEntity living) {
            EntityLimbs.onStartTracking(watcher, living);
            Grabs.onStartTracking(watcher, living);
        }
    }

    /** The end of a server tick (mixin.MinecraftServerMixin): the mechanics that run on their own. */
    public static void onServerTickEnd(MinecraftServer server) {
        Grabs.tick(server);
        EntityLimbs.tick();
        PlayerSteps.tick(server);
    }

    /** Forget what was kept for this player. */
    public static void onLoggedOut(ServerPlayer player) {
        // Leaving is not dying: a head lost to a grabber does not kill on the way out.
        DecapitationDeaths.forget(player);
        Grabs.letGo(player);
        EntityLimbs.forget(player);
        PlayerSteps.forget(player);
        Blows.forget(player);
    }
}
