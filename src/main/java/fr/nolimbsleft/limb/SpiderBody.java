package fr.nolimbsleft.limb;

import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How a spider is built ({@link BodyPlan#SPIDER}), on both sides, in the pixels of its vanilla model (as {@link Limb}'s: x towards
 * its left, y down, z to its back). Its eight legs go by an index: two to each {@link Limb}, the {@link #isSecond second} of a pair
 * torn off after the first. What is torn off it is cut and thrown like any limb, hanging down from its pivot, or a head standing on
 * its neck: {@link #hanging} turns that space into the model's, where the legs go sideways and the head forwards.
 */
public final class SpiderBody {

    public static final int LEGS = 8;
    /** The middle of the thorax, which the legs and the head hang from. */
    public static final Vector3fc THORAX = new Vector3f(0.0F, 15.0F, 0.0F);
    /** Where the head joins it. */
    public static final Vector3fc NECK = new Vector3f(0.0F, 15.0F, -3.0F);
    /** From the hip to the end of a leg. */
    public static final float LEG_LENGTH = 15.0F;

    /** How far back (degrees) each leg of a side points, standing, and how far down; by the order of its index within the side: front pair, hind pair. */
    private static final float[] BACK = {-45.0F, -22.5F, 45.0F, 22.5F};
    private static final float[] DOWN = {45.0F, 33.3F, 45.0F, 33.3F};
    /** Where each is on the thorax, from front to back. */
    private static final float[] HIP_Z = {-1.0F, 0.0F, 2.0F, 1.0F};
    private static final float HIP_X = 4.0F;

    /** The way each leg of the left side is pulled to be torn off a spider held belly first: out, and never into the grabber. */
    private static final Vector3fc[] PULLS = {
            new Vector3f(0.88F, 0.05F, -0.45F).normalize(), new Vector3f(0.97F, 0.2F, -0.12F).normalize(),
            new Vector3f(0.8F, 0.42F, 0.42F).normalize(), new Vector3f(0.92F, 0.36F, 0.12F).normalize()};
    /** The same by arms of normal length, which reach no further: past the grabber's side. */
    private static final Vector3fc[] NEAR_PULLS = {
            new Vector3f(0.5F, 0.54F, -0.66F).normalize(), new Vector3f(0.55F, 0.62F, -0.5F).normalize(),
            new Vector3f(0.55F, 0.8F, -0.2F).normalize(), new Vector3f(0.55F, 0.74F, -0.33F).normalize()};
    /** The head's, out of the thorax and up, as its own space has it ({@link #hanging}). */
    private static final Vector3fc HEAD_PULL = new Vector3f(0.0F, -0.94F, 0.34F).normalize();

    /** The half turns about z that hang a leg, and the quarter turn about x that stands the head on its neck. */
    private static final Quaternionfc RIGHT_LEG = new Quaternionf().rotationZ((float) Math.PI / 2.0F);
    private static final Quaternionfc LEFT_LEG = new Quaternionf().rotationZ((float) -Math.PI / 2.0F);
    private static final Quaternionfc HEAD = new Quaternionf().rotationX((float) Math.PI / 2.0F);
    /** The model's flip (x and y), as a turn: half a turn about z. */
    private static final Quaternionfc FLIP = new Quaternionf().rotationZ((float) Math.PI);

    private SpiderBody() {}

    // --- The legs ---

    public static int leg(Limb pair, boolean second) {
        return pair.ordinal() * 2 + (second ? 1 : 0);
    }

    /** The pair {@code leg} is lost with. */
    public static Limb pair(int leg) {
        return Limb.LIMBS.get(leg / 2);
    }

    /** Whether {@code leg} is the one of its pair torn off last: the middle one. */
    public static boolean isSecond(int leg) {
        return leg % 2 == 1;
    }

    public static boolean isRight(int leg) {
        return pair(leg).isRight();
    }

    /** Its place among the legs of its side. */
    private static int onSide(int leg) {
        return (pair(leg).isArm() ? 0 : 2) + leg % 2;
    }

    public static Vector3f hip(int leg) {
        return new Vector3f(isRight(leg) ? -HIP_X : HIP_X, THORAX.y(), HIP_Z[onSide(leg)]);
    }

    /** How far back (radians) {@code leg} points from straight sideways, standing. */
    public static float restBack(int leg) {
        return (float) Math.toRadians(BACK[onSide(leg)]);
    }

    /** How far down (radians) it points from level, standing. */
    public static float restDown(int leg) {
        return (float) Math.toRadians(DOWN[onSide(leg)]);
    }

    /** The {@code ModelPart} angles (radians) of {@code leg} pointing so far {@code back} and {@code down} (radians). */
    public static Vector3f angles(int leg, float back, float down) {
        return isRight(leg) ? new Vector3f(0.0F, back, -down) : new Vector3f(0.0F, -back, down);
    }

    /** {@code leg}'s turn in the model, from hanging straight down, at these {@code ModelPart} angles. */
    public static Quaternionf turn(int leg, Vector3fc angles) {
        return new Quaternionf().rotationZYX(angles.z(), angles.y(), angles.x()).mul(hanging(pair(leg)));
    }

    /** The other way: {@code ModelPart} angles for a turn from hanging straight down. */
    public static Vector3f angles(int leg, Quaternionfc turn) {
        return new Quaternionf(turn).mul(new Quaternionf(hanging(pair(leg))).conjugate()).getEulerAnglesZYX(new Vector3f());
    }

    /** From the space where {@code limb} hangs straight down (the head: stands on its neck) to its model part's. */
    public static Quaternionfc hanging(Limb limb) {
        return limb.isHead() ? HEAD : limb.isRight() ? RIGHT_LEG : LEFT_LEG;
    }

    // --- Held ---

    /** The way {@code leg} is pulled to be torn off (model space, unit); {@code near}: by arms of normal length. */
    public static Vector3f pull(int leg, boolean near) {
        Vector3f pull = new Vector3f((near ? NEAR_PULLS : PULLS)[onSide(leg)]);
        return isRight(leg) ? pull.mul(-1.0F, 1.0F, 1.0F) : pull;
    }

    /** The way the head is pulled, in its own space ({@link #hanging}). */
    public static Vector3fc headPull() {
        return HEAD_PULL;
    }

    /** The grabber's hand on the side of {@code limb}, the spider facing them. */
    public static Limb hand(Limb limb) {
        return limb.isRight() ? Limb.LEFT_ARM : Limb.RIGHT_ARM;
    }

    /** How a held spider is turned in its model's space, its face up ({@code pitch}, degrees), about the {@link #THORAX}. */
    public static Quaternionf heldTurn(float pitch) {
        return new Quaternionf().rotationX((float) Math.toRadians(-pitch));
    }

    /** Where the point {@code model} of a held spider is, so turned (model pixels). */
    public static Vector3f held(Vector3fc model, Quaternionfc heldTurn) {
        return heldTurn.transform(new Vector3f(model).sub(THORAX)).add(THORAX);
    }

    /**
     * The turn, in the world, of a piece torn off a body whose model stands turned by {@code upright} and which {@code turn} has in that
     * model, from hanging straight down ({@link LimbState#turn}).
     */
    public static Quaternionf thrown(Quaternionfc upright, Quaternionfc turn) {
        return new Quaternionf(upright).mul(FLIP).mul(turn).mul(FLIP);
    }
}
