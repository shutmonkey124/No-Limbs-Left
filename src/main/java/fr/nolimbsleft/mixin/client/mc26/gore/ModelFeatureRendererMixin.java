package fr.nolimbsleft.mixin.client.mc26.gore;

import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): while a head is being torn off, what is drawn over it (its helmet) is
 * noted, to be drawn on it once it is off ({@link GrabPose#noteHeadGear}). Where every entity model is drawn.
 */
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererMixin {

    @Inject(method = "prepareModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void nolimbsleft$headGear(CallbackInfo ci, @Local(argsOnly = true) ModelFeatureRenderer.Submit<?> submit) {
        if (submit.model() instanceof HumanoidModel<?> model && submit.state() instanceof LivingEntityRenderState state && submit.sheetedDecalPose() == null) {
            GrabPose.noteHeadGear(state, model, submit.renderType(), submit.tintedColor(), submit.uvMapping());
        }
    }
}
