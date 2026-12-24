package fr.nolimbsleft.client.pose;

import fr.nolimbsleft.limb.Limb;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Two-segment inverse kinematics for a limb of the player model, in model pixels: turns the limb about
 * its pivot (shoulder or hip) and bends it at its joint (elbow or knee, about the limb's own x axis) so
 * that its end (wrist or ankle) lands on a target, the joint pointing towards a pole. Out of reach, the
 * limb points straight at the target; too close (folded beyond {@link #MAX_BEND}), it folds that much and
 * points at it. Pure math: the result is a model part's rotation, as
 * {@code ModelPart.xRot/yRot/zRot} hold it (applied Z, then Y, then X), and the joint's bend.
 */
public final class TwoBoneIk {

    /** The limb is never quite straight (radians of bend kept clear of it). */
    private static final float BEND_MARGIN = 0.02F;
    /**
     * The most an elbow or knee folds (radians, about 126 degrees). The limbs are drawn as two boxes
     * mitred at the joint ({@code pose.mc26.BentLimbs}): the seam leans by tan(bend / 2) times the limb's
     * half thickness (2.25 pixels with its outer layer), which must stay well short of each segment's
     * 6 pixels, or the faces at the joint turn inside out.
     */
    public static final float MAX_BEND = 2.2F;

    private TwoBoneIk() {}

    /** A solved limb: the upper segment's rotation and the joint's bend, both in radians. */
    public record Solution(float xRot, float yRot, float zRot, float bend) {}

    /**
     * @param limb   the limb, for its joint and end heights and its bending side
     * @param axisX  the limb's axis offset ({@link Limb#axisX})
     * @param pivot  where the limb's pivot is (model pixels)
     * @param target where its end should go (model pixels)
     * @param pole   the direction the joint should point to (model space)
     */
    public static Solution solve(Limb limb, float axisX, Vector3fc pivot, Vector3fc target, Vector3fc pole) {
        return solve(limb, axisX, pivot, target, pole, 1.0F);
    }

    /** As {@link #solve(Limb, float, Vector3fc, Vector3fc, Vector3fc)}, both segments {@code lengthScale} times as long. */
    public static Solution solve(Limb limb, float axisX, Vector3fc pivot, Vector3fc target, Vector3fc pole, float lengthScale) {
        float jointY = limb.jointY() * lengthScale;
        float lower = (limb.endY() - limb.jointY()) * lengthScale;
        Vector3f toTarget = new Vector3f(target).sub(pivot);
        float distance = toTarget.length();

        // |end(bend)|^2 = axisX^2 + jointY^2 + lower^2 + 2 jointY lower cos(bend)
        float cos = (distance * distance - axisX * axisX - jointY * jointY - lower * lower) / (2 * jointY * lower);
        float bend = (float) Math.acos(Mth.clamp(cos, -1.0F, 1.0F));
        bend = Mth.clamp(bend, BEND_MARGIN, MAX_BEND);
        // Elbows fold the forearm forwards (-z), knees fold the shin backwards (+z).
        if (limb.isArm()) bend = -bend;

        Vector3f end = new Vector3f(axisX, jointY + lower * Mth.cos(bend), lower * Mth.sin(bend));
        Matrix3f local = frame(end, jointSide(limb, new Vector3f()));
        Matrix3f wanted = frame(distance > 1.0E-4F ? toTarget : new Vector3f(0, 1, 0), new Vector3f(pole));
        Matrix3f rotation = wanted.mul(local.transpose());
        Vector3f angles = rotation.getEulerAnglesZYX(new Vector3f());
        return new Solution(angles.x, angles.y, angles.z, bend);
    }

    /** The side of the straight, unturned limb its joint sticks out to: away from where the lower segment folds (model space). */
    public static Vector3f jointSide(Limb limb, Vector3f dest) {
        return dest.set(0, 0, limb.isArm() ? 1 : -1);
    }

    /** The shortest distance from the pivot to the end, folded as much as the limb can (model pixels). */
    public static float minReach(Limb limb, float axisX) {
        return minReach(limb, axisX, 1.0F);
    }

    /** The farthest the end gets from the pivot, the limb straight and both segments {@code lengthScale} times as long (model pixels). */
    public static float maxReach(Limb limb, float axisX, float lengthScale) {
        float length = limb.endY() * lengthScale;
        return (float) Math.sqrt(axisX * axisX + length * length);
    }

    /** As {@link #minReach(Limb, float)}, both segments {@code lengthScale} times as long. */
    public static float minReach(Limb limb, float axisX, float lengthScale) {
        float jointY = limb.jointY() * lengthScale;
        float lower = (limb.endY() - limb.jointY()) * lengthScale;
        return (float) Math.sqrt(axisX * axisX + jointY * jointY + lower * lower + 2 * jointY * lower * Math.cos(MAX_BEND));
    }

    /** An orthonormal frame whose first axis is {@code along} and whose second leans towards {@code towards}. */
    private static Matrix3f frame(Vector3f along, Vector3f towards) {
        Vector3f a = new Vector3f(along).normalize();
        Vector3f b = new Vector3f(towards).fma(-towards.dot(a), a);
        if (b.lengthSquared() < 1.0E-8F) {
            b = new Vector3f(Math.abs(a.x) < 0.9F ? 1 : 0, Math.abs(a.x) < 0.9F ? 0 : 1, 0).fma(-(Math.abs(a.x) < 0.9F ? a.x : a.y), a);
        }
        b.normalize();
        Vector3f c = new Vector3f(a).cross(b);
        return new Matrix3f(a, b, c);
    }
}
