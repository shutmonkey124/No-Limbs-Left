package fr.nolimbsleft.platform.neoforge;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.server.ServerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * NeoForge 1.21 and 26.x entry point: wires NeoForge's events and networking to the mod's own classes,
 * and nothing more. Everything vanilla gives a clean hook for goes through the common mixins instead,
 * the same on every loader.
 */
@Mod(NoLimbsLeft.MOD_ID)
public final class NoLimbsLeftNeoForge {

    public NoLimbsLeftNeoForge(IEventBus modBus, ModContainer container) {
        NoLimbsLeft.setDevelopment(!FMLEnvironment.production);
        NoLimbsLeft.setConfigDirectory(FMLPaths.CONFIGDIR.get());
        NeoForgeContent.register(modBus);
        modBus.addListener(NeoForgeNetwork::register);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((RegisterCommandsEvent event) -> ServerEvents.onRegisterCommands(event.getDispatcher()));
        game.addListener(NoLimbsLeftNeoForge::onLoggedIn);
        game.addListener(NoLimbsLeftNeoForge::onRespawned);
        game.addListener(NoLimbsLeftNeoForge::onStartTracking);
        game.addListener(NoLimbsLeftNeoForge::onLoggedOut);
        // The client class is only loaded if this line runs: nothing leaks onto a dedicated server.
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.init(modBus, container);
    }

    private static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ServerEvents.onLoggedIn(player);
    }

    private static void onRespawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ServerEvents.onRespawned(player, event.isEndConquered());
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer watcher) ServerEvents.onStartTracking(watcher, event.getTarget());
    }

    private static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ServerEvents.onLoggedOut(player);
    }
}
