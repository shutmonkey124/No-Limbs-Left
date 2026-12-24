package fr.nolimbsleft.platform.neoforge;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

//? if >=26.1 {
/*import net.minecraft.resources.ResourceKey;
*///?}

/** NeoForge 1.21 and 26.x: registers the {@link ModContent}. */
final class NeoForgeContent {

    private NeoForgeContent() {}

    static void register(IEventBus modBus) {
        DeferredRegister<EntityType<?>> entities = DeferredRegister.create(Registries.ENTITY_TYPE, NoLimbsLeft.MOD_ID);
        //? if >=26.1 {
        /*DeferredHolder<EntityType<?>, EntityType<SeveredLimb>> severedLimb = entities.register(ModContent.SEVERED_LIMB,
                id -> ModContent.severedLimbType().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
        *///?} else {
        DeferredHolder<EntityType<?>, EntityType<SeveredLimb>> severedLimb = entities.register(ModContent.SEVERED_LIMB,
                () -> ModContent.severedLimbType().build(ModContent.SEVERED_LIMB));
        //?}
        ModContent.bind(severedLimb);
        entities.register(modBus);
    }
}
