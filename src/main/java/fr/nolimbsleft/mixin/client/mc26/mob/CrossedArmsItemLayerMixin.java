package fr.nolimbsleft.mixin.client.mc26.mob;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.mob.mc26.MobModels;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (26.x): what a villager or a witch holds hangs from its hand once its arms are not crossed
 * ({@link MobModels#toHand}). In 1.x, {@code mc1.LivingEntityRendererMixin} draws it.
 */
@Mixin(CrossedArmsItemLayer.class)
public abstract class CrossedArmsItemLayerMixin {

    @WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HoldingEntityRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/CrossedArmsItemLayer;applyTranslation(Lnet/minecraft/client/renderer/entity/state/HoldingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void nolimbsleft$inHand(CrossedArmsItemLayer<?, ?> layer, HoldingEntityRenderState state, PoseStack poseStack, Operation<Void> original) {
        EntityModel<?> model = ((RenderLayer<?, ?>) layer).getParentModel();
        if (!MobModels.toHand(state, model, poseStack)) original.call(layer, state, poseStack);
    }
}
