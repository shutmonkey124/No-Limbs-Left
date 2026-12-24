package fr.nolimbsleft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.nolimbsleft.server.VillagerRules;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server side, every loader and version: a witch held, or without arms, drinks and throws nothing ({@link VillagerRules#canUseHands}).
 * She drinks as she ticks, outside her goals: that part of her tick is for a witch alive, and her hands with her.
 */
@Mixin(Witch.class)
public abstract class WitchMixin {

    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Witch;isAlive()Z"))
    private boolean nolimbsleft$handsToDrink(boolean alive) {
        Witch witch = (Witch) (Object) this;
        return alive && (VillagerRules.canUseHands(witch) || VillagerRules.spilled(witch));
    }

    @Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$handsToThrow(CallbackInfo ci) {
        if (!VillagerRules.canUseHands((Witch) (Object) this)) ci.cancel();
    }
}
