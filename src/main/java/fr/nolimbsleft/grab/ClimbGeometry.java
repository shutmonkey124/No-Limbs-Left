package fr.nolimbsleft.grab;

import fr.nolimbsleft.limb.Limb;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * What the climber's hands do to an iron golem, the same on the server and the clients: which hand takes what, and where its head
 * is held once off (its model's pixels: x to its left, y down, z to its back, where the climber is).
 */
public final class ClimbGeometry {

    /** From its place on the neck to where both hands hold the head up, over the climber's own. */
    public static final Vector3fc HEAD_HELD = new Vector3f(0.0F, -15.0F, 6.0F);
    /** The way they throw it: off behind them, to their right. */
    public static final Vector3fc HEAD_THROW = new Vector3f(-0.6F, -0.2F, 0.75F).normalize();

    private ClimbGeometry() {}

    /** The hand that tears {@code limb} off (with the other's help, a head): they face the same way, so the one on its side. */
    public static Limb hand(Limb limb) {
        return limb.isRight() || limb.isHead() ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
    }
}
