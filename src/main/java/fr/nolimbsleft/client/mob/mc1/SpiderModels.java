package fr.nolimbsleft.client.mob.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.SpiderGore;
import fr.nolimbsleft.client.grab.SpiderPose;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.SpiderParts;
import fr.nolimbsleft.client.mob.SpiderStance;
import fr.nolimbsleft.client.render.mc1.BufferTarget;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** What {@link MobModels} does for bodies like a player's, for a spider (1.x). Twin of {@code mc26.SpiderModels}. */
final class SpiderModels {

    private SpiderModels() {}

    /** After vanilla turned the model by its body's yaw: it stands on the legs it has left, but in a grabber's hands. */
    static void stand(EntityFrame frame, PoseStack poseStack) {
        SpiderStance stance = stance(frame);
        if (stance != null) stance.place(poseStack, MobLimbs.of(frame).drawScale());
    }

    private static SpiderStance stance(EntityFrame frame) {
        SpiderStance stance = MobLimbs.of(frame).stance();
        return stance == null || frame.body().isCorpse() ? null : stance.weighted(1.0F - GrabPose.heldWeight(frame));
    }

    /** Vanilla has just posed {@code renderer}'s model, made of {@code parts}: posed for its stance and its grab, its wounds drawn. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void submit(LivingEntityRenderer renderer, SpiderParts parts, EntityFrame frame, PoseStack poseStack, MultiBufferSource buffers, int light) {
        MobLimbs limbs = MobLimbs.of(frame);
        SpiderPose pose = GrabPose.spider(frame);
        float weight = GrabPose.heldWeight(frame);
        SpiderStance stance = stance(frame);
        for (int leg = 0; stance != null && leg < SpiderBody.LEGS; leg++) {
            ModelPart part = parts.legs()[leg];
            GrabPose.remembering(frame).accept(part);
            part.zRot += (SpiderBody.isRight(leg) ? -1.0F : 1.0F) * stance.legDown(leg);
        }
        if (pose != null) pose.pose(parts, weight, GrabPose.remembering(frame));
        GrabPose.poseCorpse(parts.legged(), frame);
        frame.body().posed(parts.legged());
        ResourceLocation texture = renderer.getTextureLocation(frame.entity());
        BodyLooks.record(limbs.owner(), texture, SpiderGore.shape(parts));
        if (frame.entity().isInvisible() || !limbs.changesModel() && pose == null) return;
        SpiderGore.Look look = new SpiderGore.Look(texture, ClientConfig.gore(), limbs.variantSeed(), light,
                LivingEntityRenderer.getOverlayCoords(frame.entity(), 0.0F), weight, frame.body().lying());
        SpiderGore.draw(parts, look, limbs::isPresent, pose, poseStack, new BufferTarget(buffers));
    }

    /** The model made of {@code parts} is about to be drawn for {@code frame}: without what is gone, or drawn torn. */
    static ModelChanges draw(SpiderParts parts, EntityFrame frame) {
        MobLimbs limbs = MobLimbs.of(frame);
        SpiderPose pose = GrabPose.spider(frame);
        ModelChanges changes = new ModelChanges();
        for (int leg = 0; leg < SpiderBody.LEGS; leg++) {
            if (!SpiderGore.isOn(leg, limbs::isPresent, pose) || pose != null && pose.isTorn(leg)) changes.hide(parts.legs()[leg]);
        }
        if (!limbs.isPresent(Limb.HEAD)) changes.hide(parts.head());
        return changes;
    }
}
