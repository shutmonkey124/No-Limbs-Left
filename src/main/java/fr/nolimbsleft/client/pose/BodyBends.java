package fr.nolimbsleft.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.ModelShapes;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.function.Function;

/**
 * Where a body lying dead is bent this frame, and how much ({@code client.corpse.BodyPose}): its elbows
 * and knees, and its waist, each a {@link Fold} in the space of the part it is on, at the heights its own
 * model has them. The pelvis stays with the body: the legs hang from it; above the waist, the arms and
 * the neck go with the upper torso ({@link #carry}). What it wears bends at the same places. Drawn by {@link BentBody}.
 */
public final class BodyBends {

    /** A body bent nowhere. */
    public static final BodyBends NONE = new BodyBends();

    private final Fold[] limbs = new Fold[Limb.LIMBS.size()];
    @Nullable
    private Fold waist;
    /** The upper torso's turn, and the waist it is turned about, in the model's space (model pixels). */
    private final Quaternionf upperTurn = new Quaternionf();
    private final Vector3f waistAt = new Vector3f();

    private BodyBends() {}

    /**
     * The bends of a body whose own model has {@code parts} and {@code torso}, posed but for them: each limb's
     * {@code bend} (radians, by {@link Limb#LIMBS}; positive the way an elbow or a knee goes), and {@code waist},
     * the upper torso's turn from the pelvis in the torso's own space.
     */
    public static BodyBends of(float[] bend, Quaternionfc waist, Function<Limb, ModelPart> parts, ModelPart torso) {
        BodyBends bends = new BodyBends();
        for (Limb limb : Limb.LIMBS) {
            float angle = bend[limb.ordinal()];
            ModelPart.Cube box = angle == 0.0F ? null : ModelShapes.firstCube(parts.apply(limb));
            if (box == null) continue;
            // An elbow gives forwards, a knee backwards.
            bends.limbs[limb.ordinal()] = Fold.hinge(BodyShape.jointY(limb, box.minY, box.maxY), limb.isArm() ? -angle : angle, 1.0F);
        }
        boolean straight = waist.x() == 0.0F && waist.y() == 0.0F && waist.z() == 0.0F;
        ModelPart.Cube box = straight ? null : ModelShapes.firstCube(torso);
        if (box == null) return bends;
        Vector3f at = new Vector3f((box.minX + box.maxX) / 2.0F, BodyShape.waistY(box.minY, box.maxY), (box.minZ + box.maxZ) / 2.0F);
        bends.waist = Fold.waist(at.x, at.y, at.z, waist);
        Quaternionf own = new Quaternionf().rotationZYX(torso.zRot, torso.yRot, torso.xRot);
        own.transform(at.mul(torso.xScale, torso.yScale, torso.zScale)).add(torso.x, torso.y, torso.z);
        bends.waistAt.set(at);
        bends.upperTurn.set(own).mul(waist).mul(own.conjugate());
        return bends;
    }

    /** Moves an arm or the head, posed as if the waist were straight, with the upper torso. */
    public void carry(ModelPart part) {
        if (waist == null) return;
        Vector3f at = upperTurn.transform(new Vector3f(part.x, part.y, part.z).sub(waistAt)).add(waistAt);
        part.setPos(at.x, at.y, at.z);
        Vector3f angles = angles(new Quaternionf(upperTurn).mul(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot)));
        part.setRotation(angles.x, angles.y, angles.z);
    }

    /** The turn (xRot, yRot, zRot) {@code part}, an arm, had before it was {@link #carry carried}. */
    public Vector3f ownTurn(ModelPart part) {
        if (waist == null) return new Vector3f(part.xRot, part.yRot, part.zRot);
        return angles(new Quaternionf(upperTurn).conjugate().mul(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot)));
    }

    private static Vector3f angles(Quaternionf turn) {
        return turn.normalize().getEulerAnglesZYX(new Vector3f());
    }

    /** Turns {@code poseStack}, in the model's space, with the upper torso: for what hangs from its shoulders (a cape, wings). */
    public void turnUpper(PoseStack poseStack) {
        if (waist == null) return;
        poseStack.translate(waistAt.x / 16.0F, waistAt.y / 16.0F, waistAt.z / 16.0F);
        Poses.rotate(poseStack, upperTurn);
        poseStack.translate(-waistAt.x / 16.0F, -waistAt.y / 16.0F, -waistAt.z / 16.0F);
    }

    /** Moves {@code poseStack}, where the model holds an item in {@code arm}'s hand, with its forearm. */
    public void toForearm(Limb arm, PoseStack poseStack) {
        Fold elbow = limbs[arm.ordinal()];
        if (elbow != null) LimbJoint.turnAt(elbow, Float.POSITIVE_INFINITY, poseStack);
    }

    /** The upper torso's turn in the model's space. */
    public Quaternionfc upperTurn() {
        return upperTurn;
    }

    /** Where {@code limb} bends, in its own space; null: it is straight. */
    @Nullable
    public Fold limb(Limb limb) {
        return limbs[limb.ordinal()];
    }

    /** Where the torso bends, in its own space; null: it is straight. */
    @Nullable
    public Fold waist() {
        return waist;
    }
}
