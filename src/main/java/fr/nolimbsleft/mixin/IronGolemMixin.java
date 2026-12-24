package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.MobHandicaps;
import net.minecraft.world.entity.animal.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Server side, every loader and version: an iron golem hits in its own way, without {@code Mob}'s ({@link MobMixin}): without arms
 * it cannot either, nor does it swing them.
 */
@Mixin(IronGolem.class)
public abstract class IronGolemMixin {

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$noArmToHit(CallbackInfoReturnable<Boolean> cir) {
        if (!MobHandicaps.canHit((IronGolem) (Object) this)) cir.setReturnValue(false);
    }
}
