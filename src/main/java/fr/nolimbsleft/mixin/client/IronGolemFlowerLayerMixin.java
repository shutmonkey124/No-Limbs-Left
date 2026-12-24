package fr.nolimbsleft.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.limb.GolemBody;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader and version: the flower in the iron golem's right hand is placed from where vanilla hangs its arm, not from the
 * shoulder ({@link IronGolemModelMixin}).
 */
@Mixin(IronGolemFlowerLayer.class)
public abstract class IronGolemFlowerLayerMixin {

    //? if >=26.1 {
    /*@Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/IronGolemRenderState;FF)V",
    *///?} else {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/IronGolem;FFFFFF)V",
    //?}
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0))
    private void nolimbsleft$fromShoulder(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
        poseStack.translate(-GolemBody.SHOULDER_X / 16.0F, 0.0F, 0.0F);
    }
}
