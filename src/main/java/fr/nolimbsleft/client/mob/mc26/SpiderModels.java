package fr.nolimbsleft.client.mob.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.SpiderGore;
import fr.nolimbsleft.client.grab.SpiderPose;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.SpiderParts;
import fr.nolimbsleft.client.mob.SpiderStance;
import fr.nolimbsleft.client.render.mc26.SubmitTarget;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** What {@link MobModels} does for bodies like a player's, for a spider (26.x). Twin of {@code mc1.SpiderModels}. */
final class SpiderModels {

    private SpiderModels() {}

    /** After vanilla turned the model by its body's yaw: it stands on the legs it has left, but in a grabber's hands. */
    static void stand(LivingEntityRenderState state, PoseStack poseStack) {
        SpiderStance stance = stance(state);
        if (stance != null) stance.place(poseStack, MobLimbs.of(state).drawScale());
    }

    private static SpiderStance stance(LivingEntityRenderState state) {
        SpiderStance stance = MobLimbs.of(state).stance();
        return stance == null || CorpseStates.of(state).isCorpse() ? null : stance.weighted(1.0F - GrabPose.heldWeight(state));
    }

    /** Vanilla has just posed the model made of {@code parts}: posed for its stance and its grab. Each time it is: vanilla resets it. */
    private static void pose(SpiderParts parts, LivingEntityRenderState state) {
        SpiderStance stance = stance(state);
        for (int leg = 0; stance != null && leg < SpiderBody.LEGS; leg++) {
            parts.legs()[leg].zRot += (SpiderBody.isRight(leg) ? -1.0F : 1.0F) * stance.legDown(leg);
        }
        SpiderPose pose = GrabPose.spider(state);
        if (pose != null) pose.pose(parts, GrabPose.heldWeight(state), part -> {});
        CorpseStates.pose(parts.legged(), state);
    }

    /** {@code renderer}'s model, made of {@code parts}, is posed for its layers: its wounds are submitted. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void submit(LivingEntityRenderer renderer, SpiderParts parts, LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        MobLimbs limbs = MobLimbs.of(state);
        pose(parts, state);
        CorpseStates.of(state).posed(parts.legged());
        SpiderPose pose = GrabPose.spider(state);
        Identifier texture = renderer.getTextureLocation(state);
        BodyLooks.record(limbs.owner(), texture, SpiderGore.shape(parts));
        if (state.isInvisible || !limbs.changesModel() && pose == null) return;
        SpiderGore.Look look = new SpiderGore.Look(texture, ClientConfig.gore(), limbs.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F), GrabPose.heldWeight(state), CorpseStates.of(state).lying());
        SpiderGore.draw(parts, look, limbs::isPresent, pose, poseStack, new SubmitTarget(collector));
    }

    /** The model made of {@code parts} is about to be drawn for {@code state}, vanilla's pose set: posed, without what is gone, or drawn torn. */
    static ModelChanges draw(SpiderParts parts, LivingEntityRenderState state) {
        MobLimbs limbs = MobLimbs.of(state);
        SpiderPose pose = GrabPose.spider(state);
        pose(parts, state);
        ModelChanges changes = new ModelChanges();
        for (int leg = 0; leg < SpiderBody.LEGS; leg++) {
            if (!SpiderGore.isOn(leg, limbs::isPresent, pose) || pose != null && pose.isTorn(leg)) changes.hide(parts.legs()[leg]);
        }
        if (!limbs.isPresent(Limb.HEAD)) changes.hide(parts.head());
        return changes;
    }
}
