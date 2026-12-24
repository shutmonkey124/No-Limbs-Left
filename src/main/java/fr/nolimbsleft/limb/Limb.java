package fr.nolimbsleft.limb;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The parts a player can lose, each a unit of its own, on both sides: the four limbs and the head. The
 * server decides which ones a player still has ({@code server.EntityLimbs}) and shares it; each client
 * draws only those present ({@code client.limb.LimbPresence}) and poses the four limbs on their own
 * ({@code client.pose.LimbPose}), in two segments bent at the elbow or knee. The head is never posed
 * so: whatever only limbs do goes through {@link #LIMBS}.
 *
 * <p>Geometry of the vanilla player model, in model pixels (x towards the player's left, y down, z to
 * the back): the limb's pivot (shoulder or hip) at rest, the height of its joint (elbow or knee) and of
 * its end (wrist or ankle) below the pivot. An arm's pivot sits 2 pixels below the top of the arm, so
 * the joint is half way down the arm, not half way from the pivot. The head's pivot is the neck, its box
 * above it (8 pixels each way), and it has no joint.
 */
public enum Limb {
    RIGHT_ARM(true, true, -5.0F, 2.0F, -2.0F, 1.5F, 4.0F, 10.0F),
    LEFT_ARM(true, false, 5.0F, 2.0F, -2.0F, 1.5F, 4.0F, 10.0F),
    RIGHT_LEG(false, true, -1.9F, 12.0F, 0.0F, 3.0F, 6.0F, 12.0F),
    LEFT_LEG(false, false, 1.9F, 12.0F, 0.0F, 3.0F, 6.0F, 12.0F),
    /** Last, so that the limbs keep their bits and ordinals; torn off at the neck, the spine coming out with it. */
    HEAD(false, false, 0.0F, 0.0F, -8.0F, 1.5F, 0.0F, 0.0F);

    /** The four limbs, without the head: what is posed, bends, crawls and dangles. Their ordinals are 0 to 3. */
    public static final List<Limb> LIMBS = List.of(RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG);

    /** Model pixels to blocks: 1/16, times the player model's own 0.9375 scale. */
    public static final float PIXEL = 0.9375F / 16.0F;

    private final boolean arm;
    private final boolean right;
    private final Vector3fc pivot;
    private final float topY;
    private final float tearY;
    private final float jointY;
    private final float endY;

    Limb(boolean arm, boolean right, float pivotX, float pivotY, float topY, float tearY, float jointY, float endY) {
        this.arm = arm;
        this.right = right;
        this.pivot = new Vector3f(pivotX, pivotY, 0.0F);
        this.topY = topY;
        this.tearY = tearY;
        this.jointY = jointY;
        this.endY = endY;
    }

    /** Its name in commands and translation keys, such as {@code right_arm}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** One bit per limb ({@link #ordinal()}), as the limbs travel in a packet. */
    public static int toMask(Set<Limb> limbs) {
        int mask = 0;
        for (Limb limb : limbs) mask |= 1 << limb.ordinal();
        return mask;
    }

    public static EnumSet<Limb> fromMask(int mask) {
        EnumSet<Limb> limbs = EnumSet.noneOf(Limb.class);
        for (Limb limb : values()) if ((mask & 1 << limb.ordinal()) != 0) limbs.add(limb);
        return limbs;
    }

    /** The four limbs, as a set of their own (what {@code all} means in the limb command). */
    public static EnumSet<Limb> limbs() {
        return EnumSet.copyOf(LIMBS);
    }

    public boolean isHead() {
        return this == HEAD;
    }

    public boolean isArm() {
        return arm;
    }

    public boolean isRight() {
        return right;
    }

    public Vector3fc pivot() {
        return pivot;
    }

    /** Height of the top of the limb (shoulder or hip) in its own space (model pixels, down from the pivot). */
    public float topY() {
        return topY;
    }

    /**
     * Height where a torn-off limb gives way: the stump keeps what is above (a few pixels of shoulder or
     * thigh), the severed limb the rest. Each tear is ragged around it. For the head, how far its neck
     * hangs below it once torn off.
     */
    public float tearY() {
        return tearY;
    }

    /** Height of the elbow or knee in the limb's own space (model pixels, down from the pivot). */
    public float jointY() {
        return jointY;
    }

    /** Height of the wrist or ankle in the limb's own space. */
    public float endY() {
        return endY;
    }

    /**
     * Sideways offset of the limb's axis from its pivot (model pixels): an arm's box is not centred on
     * its shoulder (4 pixels wide, or 3 for slim arms, reaching 1 pixel past the pivot inwards).
     */
    public float axisX(boolean slimArms) {
        if (!arm) return 0.0F;
        float offset = slimArms ? 0.5F : 1.0F;
        return right ? -offset : offset;
    }

    /** Length from the pivot to the wrist or ankle, limb straight (model pixels). */
    public float length(boolean slimArms) {
        float x = axisX(slimArms);
        return (float) Math.sqrt(x * x + endY * endY);
    }
}
