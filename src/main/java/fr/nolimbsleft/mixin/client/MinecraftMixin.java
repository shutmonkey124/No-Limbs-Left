package fr.nolimbsleft.mixin.client;

import fr.nolimbsleft.client.blow.Blows;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client side, every loader: the attack button strikes what is left of a body first, if one is in the way ({@link Blows}). */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$strikeRemains(CallbackInfoReturnable<Boolean> cir) {
        if (Blows.attack((Minecraft) (Object) this)) cir.setReturnValue(true);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$noDigging(boolean down, CallbackInfo ci) {
        if (Blows.isSpent(((Minecraft) (Object) this).options.keyAttack.isDown())) ci.cancel();
    }
}
