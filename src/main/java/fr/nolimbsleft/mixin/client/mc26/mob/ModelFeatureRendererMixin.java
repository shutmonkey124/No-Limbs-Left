package fr.nolimbsleft.mixin.client.mc26.mob;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.client.mob.mc26.MobModels;
import fr.nolimbsleft.client.mob.mc26.MobParts;
import fr.nolimbsleft.client.pose.BentBody;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (26.x): a mob's model (and its armour's and outer layers', drawn for the same
 * state) is drawn held as it is and without its missing parts ({@link MobModels#draw}), a corpse's bent ones folded ({@link BentBody}), then shown whole
 * again for the next mob that shares it. Where every entity model is drawn, right after it was posed.
 */
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererMixin {

    @WrapOperation(method = "prepareModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void nolimbsleft$mobParts(Model<?> model, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color,
                                     Operation<Void> original, @Local(argsOnly = true) ModelFeatureRenderer.Submit<?> submit) {
        LivingEntityRenderState mob = submit.state() instanceof LivingEntityRenderState state && !(state instanceof AvatarRenderState) ? state : null;
        ModelChanges changes = mob == null ? null : MobModels.draw(model, mob);
        MobParts parts = mob == null || CorpseStates.of(mob).bends() == null ? null : MobParts.of(model);
        BentBody corpse = parts == null ? null : BentBody.hide(CorpseStates.of(mob).bends(), parts::part, parts::part, parts.body());
        try {
            original.call(model, poseStack, buffer, light, overlay, color);
            if (mob != null && model instanceof SeparateArms.Holder arms) arms.nolimbsleft$separateArms().draw(model.root(), poseStack, buffer, light, overlay, color);
        } finally {
            if (corpse != null) corpse.draw(parts.root(), poseStack, buffer, light, overlay, color);
            if (changes != null) {
                changes.undo();
                // Texels moved into an atlas (an armour trim's) cannot be drawn again on their own.
                MobModels.drawWorn(model, mob, submit.uvMapping() == null ? submit.renderType() : null,
                        poseStack, buffer, light, overlay, color);
            }
        }
    }
}
