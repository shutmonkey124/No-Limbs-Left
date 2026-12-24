package fr.nolimbsleft.client.grab;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where a held player's model is drawn: its feet, the body's turn and a tilt about a point of the torso,
 * the way the renderer places it (the living entity renderer's turn by 180 - body yaw, then the tear's
 * jolt about the hips and the swing about the grip, {@code mixin.client.mc26.gore.LivingEntityRendererMixin},
 * then the model's flip and 0.9375 scale). Turns the held player's model pixels into world positions, so
 * that the grabber's hands land where the body is drawn.
 *
 * @param joltRollPitch the tear's jolt (degrees, roll then pitch), about {@code joltPivot} blocks above the feet
 * @param tiltRollPitch the swing and lean (degrees, roll then pitch), about {@code tiltPivot} blocks above the feet
 */
public record HeldFrame(Vec3 feet, float bodyYaw, float scale, float joltPivot, float[] joltRollPitch, float tiltPivot, float[] tiltRollPitch) {

    private static final double MODEL_ORIGIN_HEIGHT = 1.501;

    /** The rotations under the body's turn, as applied to the model ({@code poseStack} order). */
    public Matrix4f tilt(Matrix4f dest) {
        return dest.identity()
                .translate(0.0F, joltPivot, 0.0F)
                .rotateZ((float) Math.toRadians(joltRollPitch[0]))
                .rotateX((float) Math.toRadians(joltRollPitch[1]))
                .translate(0.0F, -joltPivot, 0.0F)
                .translate(0.0F, tiltPivot, 0.0F)
                .rotateZ((float) Math.toRadians(tiltRollPitch[0]))
                .rotateX((float) Math.toRadians(tiltRollPitch[1]))
                .translate(0.0F, -tiltPivot, 0.0F);
    }

    /** The turn {@link #toWorld} gives the model (the body's, then the jolt and the swing), into {@code dest}. */
    public Quaternionf rotation(Quaternionf dest) {
        return dest.rotationY((float) Math.toRadians(180.0 - bodyYaw))
                .rotateZ((float) Math.toRadians(joltRollPitch[0]))
                .rotateX((float) Math.toRadians(joltRollPitch[1]))
                .rotateZ((float) Math.toRadians(tiltRollPitch[0]))
                .rotateX((float) Math.toRadians(tiltRollPitch[1]));
    }

    public Vec3 toWorld(Vector3fc modelPixels) {
        Vector3f local = new Vector3f(
                (float) (-modelPixels.x() / 16.0 * 0.9375),
                (float) (-(modelPixels.y() / 16.0 - MODEL_ORIGIN_HEIGHT) * 0.9375),
                (float) (modelPixels.z() / 16.0 * 0.9375));
        new Matrix4f().rotateY((float) Math.toRadians(180.0 - bodyYaw)).mul(tilt(new Matrix4f())).transformPosition(local);
        return feet.add(local.x * scale, local.y * scale, local.z * scale);
    }

    /** The place in the model (pixels) that {@link #toWorld} puts at {@code world}. */
    public Vector3f toModel(Vec3 world) {
        Vec3 from = world.subtract(feet).scale(1.0 / scale);
        Vector3f local = new Vector3f((float) from.x, (float) from.y, (float) from.z);
        new Matrix4f().rotateY((float) Math.toRadians(180.0 - bodyYaw)).mul(tilt(new Matrix4f())).invert().transformPosition(local);
        return new Vector3f((float) (-local.x / 0.9375 * 16.0), (float) ((MODEL_ORIGIN_HEIGHT - local.y / 0.9375) * 16.0), (float) (local.z / 0.9375 * 16.0));
    }

    /** Height above the feet of a point of the torso {@code modelY} pixels down from the neck (blocks, before the scale). */
    public static float heightOf(float modelY) {
        return (float) ((MODEL_ORIGIN_HEIGHT - modelY / 16.0) * 0.9375);
    }
}
