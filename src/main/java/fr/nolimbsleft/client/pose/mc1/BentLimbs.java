package fr.nolimbsleft.client.pose.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.pose.LimbJoint;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.PoseReadout;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the limbs of a player model as their {@link LimbPose} says (1.x): a missing limb (or head) not at
 * all, a posed limb turned towards its target and bent at its elbow or knee. Called by the mixins of
 * {@code mixin.client.mc1.pose} when the model is posed ({@link #pose}) and drawn ({@link #hideMissing},
 * {@link #drawBent}), for the player model and for the armour models drawn over it, which copy its
 * limbs. A bent limb is cut at its joint by {@link LimbJoint}. Unlike 26.x, a limb's outer layer (sleeve,
 * trouser leg, hat) is a part of its own beside it, which vanilla copies from the limb before the mod
 * poses it: copied again here, hidden and bent with it. Twin of {@code mc26.BentLimbs}.
 */
public final class BentLimbs {

    private static final int LIMBS = Limb.LIMBS.size();

    private BentLimbs() {}

    /**
     * Called at the end of {@code PlayerModel.setupAnim}: hides missing limbs and turns posed ones,
     * blended with the vanilla pose vanilla has just set ({@link LimbPose#blend}), their outer layers with them.
     */
    public static void pose(PlayerModel<?> model, LimbPose pose) {
        // The renderer shows every part again before each pose (PlayerRenderer.setModelProperties).
        if (!pose.isPresent(Limb.HEAD)) {
            model.head.visible = false;
            model.hat.visible = false;
        }
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = part(model, limb);
            if (!pose.isPresent(limb)) {
                part.visible = false;
                outerLayer(model, limb).visible = false;
                continue;
            }
            if (pose.weight(limb) > 0) pose.blend(limb, part);
        }
        for (Limb limb : Limb.values()) outerLayer(model, limb).copyFrom(part(model, limb));
        if (PoseReadout.isRecordingFrames() && !pose.isCorpse()) record(model, pose);
    }

    /** One entity's frame, as recorded: the frames' poses are reused from one entity to the next. */
    private record DrawnKey(int entityId, float time) {}

    /** Records the limbs as posed, for the automatic test ({@link PoseReadout#recordFrame}). */
    private static void record(PlayerModel<?> model, LimbPose pose) {
        BodyFrame frame = pose.frame();
        PoseReadout.DrawnLimb[] limbs = new PoseReadout.DrawnLimb[LIMBS];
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
        PoseReadout.recordFrame(new DrawnKey(pose.entityId(), pose.time()), new PoseReadout.DrawnFrame(pose.entityId(), pose.isLocal(), pose.time(), frame.feet(), frame.bodyYaw(), limbs));
    }

    /**
     * {@code model} (the player's, or an armour model over it, which vanilla shows anew for each draw) is
     * about to be drawn: hides the missing parts and their outer layers. Returns what to
     * {@link ModelChanges#undo} once drawn, or null if nothing is missing.
     */
    @Nullable
    public static ModelChanges hideMissing(HumanoidModel<?> model, LimbPose pose) {
        ModelChanges changes = null;
        for (Limb limb : Limb.values()) {
            if (pose.isPresent(limb)) continue;
            if (changes == null) changes = new ModelChanges();
            changes.hide(part(model, limb));
            changes.hide(outerLayer(model, limb));
        }
        return changes;
    }

    /**
     * True if some limb of {@code model} must be drawn bent: those (and their outer layers) are then hidden
     * for vanilla's draw and drawn by {@link #drawBent}. {@code hidden} has room for both: limbs first.
     */
    public static boolean hideBent(HumanoidModel<?> model, LimbPose pose, boolean[] hidden) {
        boolean any = false;
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            ModelPart part = part(model, limb);
            ModelPart outer = outerLayer(model, limb);
            boolean bent = pose.weight(limb) > 0 && part.visible;
            hidden[i] = bent;
            hidden[LIMBS + i] = bent && outer != part && outer.visible;
            if (bent) {
                part.visible = false;
                outer.visible = false;
                any = true;
            }
        }
        return any;
    }

    /** The size of the array {@link #hideBent} fills. */
    public static boolean[] newHiddenParts() {
        return new boolean[2 * LIMBS];
    }

    /** Draws the limbs {@link #hideBent} hid, and shows them again. */
    public static void drawBent(HumanoidModel<?> model, LimbPose pose, boolean[] hidden, PoseStack poseStack, VertexConsumer buffer,
                                int light, int overlay, int color) {
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            if (hidden[i]) drawBent(part(model, limb), limb, pose, poseStack, buffer, light, overlay, color);
            if (hidden[LIMBS + i]) drawBent(outerLayer(model, limb), limb, pose, poseStack, buffer, light, overlay, color);
        }
    }

    private static void drawBent(ModelPart part, Limb limb, LimbPose pose, PoseStack poseStack, VertexConsumer buffer, int light, int overlay,
                                 int color) {
        part.visible = true;
        LimbJoint.drawPart(part, limb.jointY(), pose.drawnBend(limb), pose.drawnLengthScale(limb), poseStack, buffer, light, overlay, color);
    }

    /**
     * Called at the end of {@code PlayerModel.translateToHand}: an item held in a bent arm follows its
     * forearm.
     */
    public static void toForearm(LimbPose pose, HumanoidArm arm, PoseStack poseStack) {
        Limb limb = arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        LimbJoint.toForearm(limb, pose.drawnBend(limb), pose.drawnLengthScale(limb), poseStack);
    }

    /**
     * The outer layer drawn over {@code limb} of {@code model}: a player model's sleeve, trouser leg or
     * hat, any humanoid model's hat; the limb itself for a model that has none.
     */
    public static ModelPart outerLayer(HumanoidModel<?> model, Limb limb) {
        if (limb == Limb.HEAD) return model.hat;
        if (!(model instanceof PlayerModel<?> player)) return part(model, limb);
        return switch (limb) {
            case RIGHT_ARM -> player.rightSleeve;
            case LEFT_ARM -> player.leftSleeve;
            case RIGHT_LEG -> player.rightPants;
            case LEFT_LEG -> player.leftPants;
            case HEAD -> player.hat;
        };
    }

    public static ModelPart part(HumanoidModel<?> model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
