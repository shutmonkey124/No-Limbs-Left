package fr.nolimbsleft.limb;

import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Rest coordinates in model pixels for the server and grab animation. The client reads the baked model. */
public final class WardenBody {
    // bone.y = 24, body.y = -21, head.y = -13. Legs attach to bone, not body.
    public static final float NECK = -10;
    public static final float TORSO_HEIGHT = 21;
    public static final float HIP = NECK + TORSO_HEIGHT;

    public static final float LEGLESS_DROP = 10.0F;

    private WardenBody() {}

    public static Vector3fc pivot(Limb limb) {
        float side = limb.isRight() ? -1 : 1;
        if (limb.isHead()) return new Vector3f(0, NECK, 0);
        return limb.isArm() ? new Vector3f(side * 13, NECK, 1) : new Vector3f(side * 5.9F, HIP, 0);
    }

    /** Box centre relative to the pivot (the two leg cubes are slightly offset). */
    public static float axis(Limb limb) {
        return limb.isArm() || limb.isHead() ? 0 : limb.isRight() ? -0.1F : 0.1F;
    }
}
