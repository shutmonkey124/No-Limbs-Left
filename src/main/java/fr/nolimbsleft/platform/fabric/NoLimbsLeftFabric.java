package fr.nolimbsleft.platform.fabric;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.server.ServerEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

//? if >=26.1 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

/**
 * Fabric entry point (both sides): wires Fabric API's events and networking to the mod's own classes,
 * and nothing more. Everything vanilla gives a clean hook for goes through the common mixins instead,
 * the same on every loader.
 */
public final class NoLimbsLeftFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        NoLimbsLeft.setDevelopment(FabricLoader.getInstance().isDevelopmentEnvironment());
        NoLimbsLeft.setConfigDirectory(FabricLoader.getInstance().getConfigDir());
        registerContent();
        FabricNetwork.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> ServerEvents.onRegisterCommands(dispatcher));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ServerEvents.onLoggedIn(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, fromEnd) -> ServerEvents.onRespawned(newPlayer, fromEnd));
        EntityTrackingEvents.START_TRACKING.register((target, watcher) -> ServerEvents.onStartTracking(watcher, target));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ServerEvents.onLoggedOut(handler.player));
    }

    private static void registerContent() {
        //? if >=26.1 {
        /*ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, NoLimbsLeft.id(ModContent.SEVERED_LIMB));
        EntityType<SeveredLimb> severedLimb = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, ModContent.severedLimbType().build(key));
        *///?} else {
        EntityType<SeveredLimb> severedLimb = Registry.register(BuiltInRegistries.ENTITY_TYPE, NoLimbsLeft.id(ModContent.SEVERED_LIMB),
                ModContent.severedLimbType().build(ModContent.SEVERED_LIMB));
        //?}
        ModContent.bind(() -> severedLimb);
    }
}
