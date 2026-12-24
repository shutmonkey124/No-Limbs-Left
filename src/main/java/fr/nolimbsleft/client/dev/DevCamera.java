package fr.nolimbsleft.client.dev;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A camera place for the automatic test's shots: in a detached view, the camera is put there instead of
 * behind the player ({@code mixin.client.mcX.dev.CameraMixin}), so that the local player can be filmed
 * from any side. Null (the default, and always outside the test): the game's own camera.
 */
public final class DevCamera {

    /** Where the camera is and where it looks (degrees, as an entity's yaw and pitch). */
    public record Shot(Vec3 position, float yaw, float pitch) {}

    @Nullable
    private static Shot shot;

    private DevCamera() {}

    @Nullable
    public static Shot shot() {
        return shot;
    }

    /** Looks at {@code target} from {@code position}; null puts the game's camera back. */
    static void lookAt(@Nullable Vec3 position, Vec3 target) {
        if (position == null) {
            shot = null;
            return;
        }
        Vec3 d = target.subtract(position);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        shot = new Shot(position, yaw, pitch);
    }
}
