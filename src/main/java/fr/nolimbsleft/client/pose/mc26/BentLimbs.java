package fr.nolimbsleft.client.pose.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.pose.LimbJoint;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.PoseReadout;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the limbs of a player model as their {@link LimbPose} says (26.x): a missing limb (or head) not at all,
 * a posed limb turned towards its target and bent at its elbow or knee. Called by the mixins of
 * {@code mixin.client.mc26.pose} when the model is posed ({@link #pose}) and drawn ({@link #drawBent}),
 * for the player model and for the armour models drawn over it, which share its limbs' layout. A bent
 * limb is cut at its joint by {@link LimbJoint}.
 */
public final class BentLimbs {

    private BentLimbs() {}

    /**
     * Called at the end of {@code PlayerModel.setupAnim}: hides missing limbs and turns posed ones,
     * blended with the vanilla pose vanilla has just set ({@link LimbPose#blend}).
     */
    public static void pose(PlayerModel model, LimbPose pose) {
        // Vanilla never shows the head again once hidden (the models are shared): set it every time.
        model.head.visible = pose.isPresent(Limb.HEAD);
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            if (!pose.isPresent(limb)) {
                part.visible = false;
                continue;
            }
            if (pose.weight(limb) > 0) pose.blend(limb, part);
        }
        if (PoseReadout.isRecordingFrames()) record(model, pose);
    }

    /** Records the limbs as posed, for the automatic test ({@link PoseReadout#recordFrame}). */
    private static void record(PlayerModel model, LimbPose pose) {
        BodyFrame frame = pose.frame();
        PoseReadout.DrawnLimb[] limbs = new PoseReadout.DrawnLimb[Limb.LIMBS.size()];
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            Quaternionf rotation = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
            Vector3f pivot = new Vector3f(part.x, part.y, part.z);
            float axisX = limb.axisX(pose.slimArms());
            float bend = pose.drawnBend(limb);
            float scale = pose.drawnLengthScale(limb);
            float jointY = limb.jointY() * scale;
            float lower = (limb.endY() - limb.jointY()) * scale;
            Vector3f joint = rotation.transform(new Vector3f(axisX, jointY, 0)).add(pivot);
            Vector3f end = rotation.transform(new Vector3f(axisX, jointY + lower * (float) Math.cos(bend), lower * (float) Math.sin(bend))).add(pivot);
            limbs[limb.ordinal()] = new PoseReadout.DrawnLimb(pose.isPresent(limb), pose.weight(limb), pose.isSolved(limb), bend, scale,
                    frame.toWorld(pivot), frame.toWorld(joint), frame.toWorld(end), pose.target(limb));
        }
        PoseReadout.recordFrame(pose, new PoseReadout.DrawnFrame(pose.entityId(), pose.isLocal(), pose.time(), frame.feet(), frame.bodyYaw(), limbs));
    }

    /** True if some limb of {@code model} must be drawn bent: those are then hidden for vanilla's draw and drawn by {@link #drawBent}. */
    public static boolean hideBent(PlayerModel model, LimbPose pose, boolean[] hidden) {
        boolean any = false;
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            boolean bent = pose.weight(limb) > 0 && part.visible;
            hidden[limb.ordinal()] = bent;
            if (bent) {
                part.visible = false;
                any = true;
            }
        }
        return any;
    }

    /** Draws the limbs {@link #hideBent} hid, and shows them again. */
    public static void drawBent(PlayerModel model, LimbPose pose, boolean[] hidden, PoseStack poseStack, VertexConsumer buffer,
                                int light, int overlay, int color) {
        for (Limb limb : Limb.LIMBS) {
            if (!hidden[limb.ordinal()]) continue;
            ModelPart part = part(model, limb);
            part.visible = true;
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            LimbJoint.drawPart(part, limb.jointY(), pose.drawnBend(limb), pose.drawnLengthScale(limb), poseStack, buffer, light, overlay, color);
            poseStack.popPose();
        }
    }

    /**
     * Called at the end of {@code PlayerModel.translateToHand}: an item held in a bent arm follows its
     * forearm.
     */
    public static void toForearm(LimbPose pose, HumanoidArm arm, PoseStack poseStack) {
        Limb limb = arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        LimbJoint.toForearm(limb, pose.drawnBend(limb), pose.drawnLengthScale(limb), poseStack);
    }

    public static ModelPart part(PlayerModel model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
