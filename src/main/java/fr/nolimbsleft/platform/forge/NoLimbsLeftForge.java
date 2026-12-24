package fr.nolimbsleft.platform.forge;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.server.ServerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Entry point on Forge's API: Forge 1.21.1, and NeoForge 1.20.1 (47.1), which still has it (that jar
 * also loads on Forge 1.20.1). Wires the loader's events and networking to the mod's own classes, and nothing more.
 */
@Mod(NoLimbsLeft.MOD_ID)
public final class NoLimbsLeftForge {

    //? if >=1.20.2 {
    public NoLimbsLeftForge(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
    //?} else {
    /*public NoLimbsLeftForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        net.minecraftforge.fml.ModLoadingContext context = net.minecraftforge.fml.ModLoadingContext.get();
    *///?}
        if (net.minecraftforge.fml.ModList.get().isLoaded("limbbylimb") || net.minecraftforge.fml.ModList.get().isLoaded("marrowrift")) {
            throw new IllegalStateException("No Limbs Left replaces Limb by Limb, Warden Rend and Marrowrift. Remove older builds.");
        }
        NoLimbsLeft.setDevelopment(!FMLEnvironment.production);
        NoLimbsLeft.setConfigDirectory(FMLPaths.CONFIGDIR.get());
        ForgeContent.register(modBus);
        ForgeNetwork.register();
        IEventBus game = MinecraftForge.EVENT_BUS;
        game.addListener((RegisterCommandsEvent event) -> ServerEvents.onRegisterCommands(event.getDispatcher()));
        game.addListener(NoLimbsLeftForge::onLoggedIn);
        game.addListener(NoLimbsLeftForge::onRespawned);
        game.addListener(NoLimbsLeftForge::onStartTracking);
        game.addListener(NoLimbsLeftForge::onLoggedOut);
        // The client class is only loaded if this line runs: nothing leaks onto a dedicated server.
        if (FMLEnvironment.dist == Dist.CLIENT) ForgeClient.init(modBus, context);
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
