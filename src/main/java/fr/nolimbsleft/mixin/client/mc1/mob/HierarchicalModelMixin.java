package fr.nolimbsleft.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.client.mob.mc1.MobModels;
import fr.nolimbsleft.client.mob.mc1.MobParts;
import fr.nolimbsleft.client.pose.BentBody;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.model.HierarchicalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Client side, every loader (1.x): a mob's model that is not a humanoid one (an illager's) is drawn
 * without its missing parts ({@link MobModels#draw}) and a corpse's bent ones folded ({@link BentBody}), then shown whole again for the next mob that shares
 * it. The humanoid models' counterpart is {@code pose.AgeableListModelMixin}. Twin of {@code mc26.mob.ModelFeatureRendererMixin}.
 */
@Mixin(HierarchicalModel.class)
public abstract class HierarchicalModelMixin {

    //? if >=1.21 {
    @WrapMethod(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V")
    private void nolimbsleft$mobParts(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, Operation<Void> original) {
        nolimbsleft$mobParts(poseStack, buffer, light, overlay, color, () -> original.call(poseStack, buffer, light, overlay, color));
    }
    //?} else {
    /*@WrapMethod(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V")
    private void nolimbsleft$mobParts(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, float red, float green, float blue,
                                     float alpha, Operation<Void> original) {
        int color = Math.round(alpha * 255) << 24 | Math.round(red * 255) << 16 | Math.round(green * 255) << 8 | Math.round(blue * 255);
        EntityFrame frame = EntityFrame.current();
        net.minecraft.client.model.geom.ModelPart posed = frame == null ? null
                : fr.nolimbsleft.client.mob.mc1.WardenParts.posedRoot(this, frame);
        nolimbsleft$mobParts(poseStack, buffer, light, overlay, color, () -> {
            if (posed == null) original.call(poseStack, buffer, light, overlay, red, green, blue, alpha);
            else posed.render(poseStack, buffer, light, overlay, red, green, blue, alpha);
        });
    }
    *///?}

    @Unique
    private void nolimbsleft$mobParts(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, Runnable vanilla) {
        EntityFrame frame = EntityFrame.current();
        HierarchicalModel<?> model = (HierarchicalModel<?>) (Object) this;
        ModelChanges changes = frame == null ? null : MobModels.draw(model, frame);
        MobParts parts = frame == null || frame.body().bends() == null ? null : MobParts.of(model);
        BentBody corpse = parts == null ? null : BentBody.hide(frame.body().bends(), parts::part, parts::outerLayer, parts.body());
        try {
            vanilla.run();
            if (frame != null && model instanceof SeparateArms.Holder arms) arms.nolimbsleft$separateArms().draw(model.root(), poseStack, buffer, light, overlay, color);
        } finally {
            if (corpse != null) corpse.draw(parts.root(), poseStack, buffer, light, overlay, color);
            if (changes != null) changes.undo();
        }
    }
}
