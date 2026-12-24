package fr.nolimbsleft.platform.forge;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Forge's API (Forge 1.21.1, NeoForge 1.20.1): registers the {@link ModContent}. */
final class ForgeContent {

    private ForgeContent() {}

    static void register(IEventBus modBus) {
        DeferredRegister<EntityType<?>> entities = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, NoLimbsLeft.MOD_ID);
        RegistryObject<EntityType<SeveredLimb>> severedLimb = entities.register(ModContent.SEVERED_LIMB,
                () -> ModContent.severedLimbType().build(ModContent.SEVERED_LIMB));
        ModContent.bind(severedLimb);
        entities.register(modBus);
    }
}
