package fr.nolimbsleft.mixin.client.mc1.pose;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.body.mc1.FirstPersonBody;
import fr.nolimbsleft.client.gore.mc1.Stumps;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.mc1.MobModels;
import fr.nolimbsleft.client.pose.BentBody;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc1.BentLimbs;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Client side, every loader (1.x): every humanoid model (a player's, a mob's, the armour over them, a
 * mob's outer layers) is drawn here, already posed, for the entity whose {@link EntityFrame} is drawn:
 * without its missing parts ({@link BentLimbs#hideMissing}, {@link MobModels#draw}), without the parts
 * the first-person body must not show ({@link FirstPersonBody#hideParts}), without the head and torso of a
 * body being split in half ({@link GrabPose#hideSplit}), and a player's posed limbs
 * hidden for vanilla's draw then drawn bent ({@link BentLimbs#drawBent}), a corpse's too ({@link BentBody}); what a split body wears has its head
 * and torso drawn cut apart too ({@link Stumps#submitWorn}). All of it put back afterwards:
 * the models are shared. One mixin, so that it is done in this order. Twin of the three
 * {@code ModelFeatureRendererMixin}s of 26.x ({@code mc26.pose}, {@code mc26.body}, {@code mc26.mob}).
 */
@Mixin(AgeableListModel.class)
public abstract class AgeableListModelMixin {

    //? if >=1.21 {
    @WrapMethod(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V")
    private void nolimbsleft$draw(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, Operation<Void> original) {
        nolimbsleft$drawFor(poseStack, buffer, light, overlay, color, () -> original.call(poseStack, buffer, light, overlay, color));
    }
    //?} else {
    /*@WrapMethod(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V")
    private void nolimbsleft$draw(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, float red, float green, float blue,
                                 float alpha, Operation<Void> original) {
        int color = Math.round(alpha * 255) << 24 | Math.round(red * 255) << 16 | Math.round(green * 255) << 8 | Math.round(blue * 255);
        nolimbsleft$drawFor(poseStack, buffer, light, overlay, color, () -> original.call(poseStack, buffer, light, overlay, red, green, blue, alpha));
    }
    *///?}

    @Unique
    private void nolimbsleft$drawFor(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, Runnable vanilla) {
        EntityFrame frame = EntityFrame.current();
        if (frame == null || !((Object) this instanceof HumanoidModel<?> model)) {
            vanilla.run();
            return;
        }
        GrabPose.noteHeadGear(frame, model, buffer, color);
        LimbPose pose = frame.limbs();
        ModelChanges missing = pose != null ? BentLimbs.hideMissing(model, pose) : MobModels.draw(model, frame);
        // A player split in half: the head and torso are drawn cut apart by the mod.
        ModelChanges split = pose != null ? GrabPose.hideSplit(frame, model.head, model.hat, model.body,
                model instanceof PlayerModel<?> player ? player.jacket : null) : null;
        // Half torn off, a limb too.
        if (pose != null) split = GrabPose.hideTorn(frame, model, limb -> BentLimbs.part(model, limb), limb -> BentLimbs.outerLayer(model, limb), split);
        boolean[] bentParts = BentLimbs.newHiddenParts();
        boolean bent = pose != null && BentLimbs.hideBent(model, pose, bentParts);
        // A corpse, folded where it lies so.
        BentBody corpse = BentBody.hide(frame.body().bends(), limb -> BentLimbs.part(model, limb), limb -> BentLimbs.outerLayer(model, limb), model.body,
                model instanceof PlayerModel<?> player ? player.jacket : null);
        boolean firstPerson = FirstPersonBody.hideParts(model, frame);
        try {
            vanilla.run();
        } finally {
            if (firstPerson) FirstPersonBody.restoreParts(model);
            if (bent) BentLimbs.drawBent(model, pose, bentParts, poseStack, buffer, light, overlay, color);
            if (corpse != null) {
                poseStack.pushPose();
                if (model.young) Stumps.babyBody(model, poseStack);
                corpse.draw(null, poseStack, buffer, light, overlay, color);
                poseStack.popPose();
            }
            if (split != null) split.undo();
            if (missing != null) missing.undo();
            if (GrabPose.split(frame) != null) Stumps.submitWorn(frame, model, poseStack, buffer, light, overlay, color);
        }
    }
}
