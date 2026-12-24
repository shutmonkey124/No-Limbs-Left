package fr.nolimbsleft.limb;

import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * An iron golem's measures (model pixels, y down), on both sides. Vanilla hangs its arms from the middle of its chest and its head
 * from inside the neck; the mod hangs them where they are torn, from the shoulders and the top of the torso, and has the
 * client's model hang them there too ({@code mixin.client.IronGolemModelMixin}), looking the same.
 */
public final class GolemBody {

    /** The top of its chest: where the neck is torn. */
    public static final float TORSO_TOP = -9.0F;
    /** How far its arms and head are moved from where vanilla hangs them (its right arm's x; its left's is the opposite). */
    public static final float SHOULDER_X = -10.0F;
    /** The front of its chest, its back, and the lowest its waist goes. */
    public static final float CHEST_FRONT = -6.0F;
    public static final float CHEST_BACK = 5.0F;
    public static final float WAIST_BOTTOM = 8.5F;
    /** Where the ground is in its model, standing. */
    public static final float GROUND = 24.0F;

    /** Without legs, it stands on the stumps of its hips: this much lower. */
    public static final float LEGLESS_SINK = 13.0F;
    /** Its model's pixels to blocks. */
    public static final double PIXEL = 1.0 / 16.0;

    static final LimbBuild.Box ARM = new LimbBuild.Box(4.0F, 6.0F, -2.5F, 30.0F);
    static final LimbBuild.Box LEG = new LimbBuild.Box(6.0F, 5.0F, -3.0F, 16.0F);
    /** How many times as heavy as flesh. */
    static final float DENSITY = 20.0F;

    private static final Vector3fc RIGHT_SHOULDER = new Vector3f(SHOULDER_X, -7.0F, 0.0F);
    private static final Vector3fc LEFT_SHOULDER = new Vector3f(-SHOULDER_X, -7.0F, 0.0F);
    private static final Vector3fc RIGHT_HIP = new Vector3f(-4.0F, 11.0F, 0.0F);
    private static final Vector3fc LEFT_HIP = new Vector3f(5.0F, 11.0F, 0.0F);
    private static final Vector3fc NECK = new Vector3f(0.0F, TORSO_TOP, -3.5F);

    private GolemBody() {}

    /** Where {@code limb} hangs. */
    public static Vector3fc pivot(Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> RIGHT_SHOULDER;
            case LEFT_ARM -> LEFT_SHOULDER;
            case RIGHT_LEG -> RIGHT_HIP;
            case LEFT_LEG -> LEFT_HIP;
            case HEAD -> NECK;
        };
    }
}
