package fr.nolimbsleft.mixin.client;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Client side, every loader and version: the cry an entity gives when hurt, its own (see {@code client.gore.TearEffects}). */
@Mixin(LivingEntity.class)
public interface LivingEntityInvoker {

    @Nullable
    @Invoker("getHurtSound")
    SoundEvent nolimbsleft$hurtSound(DamageSource source);
}
