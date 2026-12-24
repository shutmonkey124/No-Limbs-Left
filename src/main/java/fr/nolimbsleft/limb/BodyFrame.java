package fr.nolimbsleft.limb;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where a standing player model is in the world: its feet, the body's turn and its scale. Turns model
 * pixels into world positions and back, the way the living entity renderer places the model
 * ({@code LivingEntityRenderer.submit}: turn by 180 - body yaw, flip x and y, the player's 0.9375 scale,
 * then 1.501 blocks down). Also the body's directions in the world. Common: the clients pose limbs
 * and find wounds with it, the server throws torn-off limbs from where they were.
 *
 * @param bodyYaw the body's yaw (degrees), not the head's
 */
public record BodyFrame(Vec3 feet, float bodyYaw, float scale) {

    /** The model's origin is this far above its feet (blocks, before the 0.9375 scale). */
    private static final double MODEL_ORIGIN_HEIGHT = 1.501;

    public Vec3 toWorld(Vector3fc modelPixels) {
        double lx = -modelPixels.x() / 16.0 * 0.9375;
        double ly = -(modelPixels.y() / 16.0 - MODEL_ORIGIN_HEIGHT) * 0.9375;
        double lz = modelPixels.z() / 16.0 * 0.9375;
        double angle = Math.toRadians(180.0 - bodyYaw);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return feet.add(scale * (lx * cos + lz * sin), scale * ly, scale * (-lx * sin + lz * cos));
    }

    public Vector3f toModel(Vec3 world) {
        Vec3 d = world.subtract(feet).scale(1.0 / scale);
        double angle = Math.toRadians(180.0 - bodyYaw);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double lx = d.x * cos - d.z * sin;
        double lz = d.x * sin + d.z * cos;
        return new Vector3f((float) (-lx / 0.9375 * 16.0), (float) ((MODEL_ORIGIN_HEIGHT - d.y / 0.9375) * 16.0), (float) (lz / 0.9375 * 16.0));
    }

    /** The way the body faces, horizontal. */
    public Vec3 forward() {
        double yaw = Math.toRadians(bodyYaw);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** The body's right, horizontal. */
    public Vec3 right() {
        double yaw = Math.toRadians(bodyYaw);
        return new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
    }
}
