package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.WardenBody;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Predicate;

/**
 * How a body being split in half is bent this frame, in its model's pixels (x to its left, y down, z to
 * its back), the same for the model's parts posed by the renderer and the halves the mod draws itself.
 * The cut is the plane x = 0: the half on the body's left ({@code side} +1) and the one on its right (-1).
 *
 * <p>Below the {@link #hinge} the halves are still one body, as drawn. Above it, each half bends away
 * from the other like a ruler held fast at its base and pushed sideways at its tip: the curvature is
 * greatest at the hinge and nothing at the top of the head (a cantilever under a load at its end), so
 * that the turn of the half grows from 0 at the hinge to the tip's at the top, along its length.
 * The bend keeps lengths along the cut (a point at a distance from the cut stays at that distance from
 * the bent cut). Ahead of the hinge the body is already cracked ({@link #crack}): the halves barely apart
 * there, along the torn edge. Once the hinge has reached the crotch the halves are apart, and each starts to fall
 * to its side, turned about the outer edge of its foot, and kept off the ground ({@link #restOnGround}): where the grabber's hands
 * let go of them, and where a client that sees them later has them start their own fall ({@link #isFree}).
 *
 * <p>The tear is not clean: its edge wanders and zigzags about the middle ({@link #skinEdge}, the two
 * halves fitting together like torn paper), the clothes over the skin torn on an edge of their own
 * ({@link #clothEdge}), and tissue still joins the halves where they have just come apart, stretching as
 * the gap opens, until each strand snaps ({@link SplitStrands}). All drawn from the body's own seed, the
 * same on every client. Made by {@link SplitMotion}.
 */
public final class SplitPose {

    /** The top of the head and the crotch: the hinge runs from one to the other; and the soles (a body whose torso's top is at 0). */
    static final float TOP = -8.0F;
    static final float CROTCH = 12.0F;
    static final float SOLES = 24.0F;
    /** The height of a step of the torn edge (pixels): what is cut is cut in slices this high, from {@link #top} down. */
    public static final float STEP = 0.5F;
    /** How far out from the cut each half's foot is turned about as it falls. */
    private static final float FALL_PIVOT_X = 4.1F;
    /** Lying, the halves are kept this far off the ground (pixels): not in the plane of its top. */
    private static final float GROUND_GAP = 0.3F;
    /** Half a leg's depth, and how far in from the torso's side it is drawn as it is pulled up into the hip. */
    private static final float LEG_HALF_DEPTH = 2.0F;
    private static final float HIP_INSET = 0.04F;
    /** Samples of the bent cut, from the hinge to the top. */
    private static final int SAMPLES = 48;
    /** The torn edge: how far it wanders off the middle, over how long, and its teeth, coarse and fine (pixels). */
    private static final float WANDER = 0.55F;
    private static final float WANDER_LENGTH = 3.5F;
    private static final float COARSE_TOOTH = 0.35F;
    private static final float FINE_TOOTH = 0.2F;
    /** Fully torn this far above the end of the crack. */
    private static final float JAG_OPENS = 1.0F;
    /** The crack ahead of the tear: how far each half has moved off the other along it, and over how long it opens so (pixels). */
    private static final float CRACK_WIDTH = 0.22F;
    private static final float CRACK_OPENS = 3.0F;

    /** Nothing is cracked yet, whatever sticks out above. */
    private static final float WHOLE = -1.0E3F;

    final float torsoHeight;
    private final float shift;
    private final float crown;
    private final float hinge;
    private final float crack;
    private final float tip;
    private final float fallLeft;
    private final float fallRight;
    private final int seed;
    private final float time;
    private final float length;
    private float liftLeft;
    private float liftRight;
    /** The bent cut, from the hinge up: how far it has gone out from the middle and up from the hinge, at each sample. */
    private final float[] out = new float[SAMPLES + 1];
    private final float[] up = new float[SAMPLES + 1];

    /**
     * @param shift     where the top of this body's torso is (model pixels: 0, an enderman's is higher)
     * @param crown     the top of all it has on its head, from there ({@link #TOP} for a player's)
     * @param hinge     where the halves still join ({@code crown} to {@link #CROTCH}, before the shift)
     * @param crack     how far down the body is cracked (at least the hinge, before the shift)
     * @param tip       how far the top of each half has turned away from the other (radians)
     * @param fallLeft  how far the body's left half has fallen to its side, once apart (radians)
     * @param fallRight the same for its right half
     * @param seed      picks the torn edge and the strands (the body's own)
     * @param time      ticks since the split began, for the strands
     */
    SplitPose(float shift, float crown, float hinge, float crack, float tip, float fallLeft, float fallRight, int seed, float time, float torsoHeight) {
        this.torsoHeight = torsoHeight;
        this.shift = shift;
        this.crown = crown;
        this.hinge = hinge + shift;
        this.crack = time < GrabTuning.SPLIT_TEAR_TICK ? WHOLE : Math.max(hinge, crack) + shift;
        this.tip = tip;
        this.fallLeft = fallLeft;
        this.fallRight = fallRight;
        this.seed = seed;
        this.time = time;
        this.length = Math.max(0.0F, hinge - crown);
        float step = length / SAMPLES;
        for (int i = 1; i <= SAMPLES; i++) {
            float a = angleAt((i - 0.5F) * step);
            out[i] = out[i - 1] + Mth.sin(a) * step;
            up[i] = up[i - 1] + Mth.cos(a) * step;
        }
    }

    /** The top of the head: where the slices of the torn edge are counted from. */
    public float top() {
        return crown + shift;
    }

    /** The same, from the top of the torso. */
    float crown() {
        return crown;
    }

    /** Where the halves still join (model pixels). */
    public float hinge() {
        return hinge;
    }

    /** Down to where the body is cracked, ahead of the hinge: whole below. */
    public float crack() {
        return crack;
    }

    /** Whether the halves have come apart (the hinge is at the crotch). */
    public boolean isApart() {
        return hinge >= torsoHeight + shift;
    }

    /** Whether the halves are free of each other: from then on each falls on its own ({@code client.gore.SplitRemains}). */
    public boolean isFree() {
        return time >= GrabTuning.SPLIT_APART_TICK;
    }

    /** The same tear, its halves not bent nor fallen: what is cut so can be bent afterwards. */
    public SplitPose straight() {
        return new SplitPose(shift, crown, hinge - shift, crack - shift, 0.0F, 0.0F, 0.0F, seed, time, torsoHeight);
    }

    /** The top of the torso, where the neck is, and the crotch (model pixels). */
    public float neck() {
        return shift;
    }

    public float crotch() {
        return torsoHeight + shift;
    }

    public int seed() {
        return seed;
    }

    /** Ticks since the split began. */
    public float time() {
        return time;
    }

    /** The strands of tissue across this body's tear, always the same ones. */
    public List<SplitStrands.Strand> strands() {
        return SplitStrands.of(seed, shift, crown, torsoHeight);
    }

    // --- The torn edge ---

    /** How much of the torn edge shows at height {@code y} (0 below the crack, 1 a little above its end). */
    public float torn(float y) {
        return Mth.clamp((crack - y) / JAG_OPENS, 0.0F, 1.0F);
    }

    /** Where the tear runs through the skin at height {@code y}, once torn (model pixels, x across the middle), in steps of {@link #STEP}. */
    public float skinEdge(float y) {
        return wander(y) + teeth(seed, y, 1.0F);
    }

    /** The same through the clothes over it: other, longer teeth. */
    public float clothEdge(float y) {
        return wander(y) + teeth(seed + 50, y, 1.7F);
    }

    /** Across the top of the head, from its front to its back ({@code z}). */
    public float crownEdge(float z) {
        return wander(top()) + teeth(seed + 90, z + shift, 1.0F);
    }

    /** The middle of the tear at height {@code y}: it strays from the body's middle. */
    public float wander(float y) {
        float x = (y - shift) / WANDER_LENGTH;
        int i = Mth.floor(x);
        return WANDER * Mth.lerp(GrabScene.smooth(x - i), noise(seed + 7, i), noise(seed + 7, i + 1));
    }

    private float teeth(int seed, float y, float size) {
        int step = Mth.floor((y - top()) / STEP + 1.0E-3F);
        return size * (COARSE_TOOTH * noise(seed, Math.floorDiv(step, 2)) + FINE_TOOTH * noise(seed + 1, step));
    }

    /** A number between -1 and 1 for {@code seed} and {@code i}, always the same. */
    public static float noise(int seed, int i) {
        int h = seed * 0x27D4EB2D + i * 0x165667B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 32767.5F - 1.0F;
    }

    // --- The bend ---

    /** The turn of the bent cut {@code d} pixels above the hinge (radians, 0 at the hinge). */
    private float angleAt(float d) {
        if (length <= 0.0F || d <= 0.0F) return 0.0F;
        float u = Math.min(1.0F, d / length);
        return tip * (2.0F * u - u * u);
    }

    /** How much the half of {@code side} is turned at height {@code y}, about the model's z (radians, a {@code ModelPart}'s zRot). */
    public float turn(float side, float y) {
        return side * (angleAt(hinge - y) + fall(side));
    }

    private float fall(float side) {
        return side > 0.0F ? fallLeft : fallRight;
    }

    /** Where the point {@code (x, y, z)} of the half of {@code side} is drawn (model pixels), into {@code dest}. */
    public Vector3f place(float side, float x, float y, float z, Vector3f dest) {
        float along = side * x + CRACK_WIDTH * GrabScene.smooth((crack - y) / CRACK_OPENS);
        float px = side * along;
        float py = y;
        float d = hinge - y;
        if (d > 0.0F && length > 0.0F) {
            float a;
            float cutOut;
            float cutUp;
            if (d >= length) {
                a = tip;
                cutOut = out[SAMPLES] + Mth.sin(a) * (d - length);
                cutUp = up[SAMPLES] + Mth.cos(a) * (d - length);
            } else {
                float i = d / length * SAMPLES;
                int below = Math.min(SAMPLES - 1, (int) i);
                float t = i - below;
                a = angleAt(d);
                cutOut = Mth.lerp(t, out[below], out[below + 1]);
                cutUp = Mth.lerp(t, up[below], up[below + 1]);
            }
            px = side * (cutOut + along * Mth.cos(a));
            py = hinge - cutUp + along * Mth.sin(a);
        }
        float fall = fall(side);
        if (fall != 0.0F) {
            float pivotX = side * FALL_PIVOT_X;
            float a = side * fall;
            float rx = px - pivotX;
            float ry = py - SOLES;
            px = pivotX + rx * Mth.cos(a) - ry * Mth.sin(a);
            py = SOLES + rx * Mth.sin(a) + ry * Mth.cos(a);
        }
        return dest.set(px, py - (side > 0.0F ? liftLeft : liftRight), z);
    }

    /**
     * How much {@code limb}, hung at height {@code y}, turns with its half: a leg only as its half falls, even
     * one that hangs from inside the torso (an enderman's), above the end of the tear.
     */
    public float limbTurn(Limb limb, float y) {
        return turn(limb.isRight() ? -1.0F : 1.0F, limb.isArm() ? y : Math.max(y, torsoHeight + shift));
    }

    /**
     * Where {@code limb}, hung from the point {@code (x, y, z)}, hangs from its half ({@link #limbTurn}), into
     * {@code dest}. A leg swung forwards or back ({@code pitch}, radians) is drawn up into the hip by as much
     * as its top would gape there, and in by a hair, so that its side is not in the plane of the torso's.
     */
    public Vector3f placeLimb(Limb limb, float x, float y, float z, float pitch, Vector3f dest) {
        float side = limb.isRight() ? -1.0F : 1.0F;
        float above = limb.isArm() ? 0.0F : Math.max(0.0F, torsoHeight + shift - y);
        float gape = limb.isArm() ? 0.0F : (torsoHeight == CROTCH ? LEG_HALF_DEPTH : 3.0F) * Math.abs(Mth.sin(pitch));
        place(side, x - side * Math.min(HIP_INSET, gape), y + above, z, dest);
        above += gape;
        float turn = limbTurn(limb, y);
        return dest.add(above * Mth.sin(turn), -above * Mth.cos(turn), 0.0F);
    }

    /** {@code (x, y)} turned by {@code angle} about the model's z, as a {@code ModelPart}'s zRot turns it, into {@code dest}. */
    public static Vector3f turned(float angle, float x, float y, float z, Vector3f dest) {
        float cos = Mth.cos(angle);
        float sin = Mth.sin(angle);
        return dest.set(x * cos - y * sin, x * sin + y * cos, z);
    }

    /**
     * Apart, each half is lifted so that nothing of it is in the ground: neither its head, nor its limbs
     * ({@code rotations}, as posed on top of the half's own turn, by {@link Limb#ordinal()}; those not
     * {@code present} left out).
     */
    void restOnGround(Vector3f[] rotations, Predicate<Limb> present) {
        for (float side : new float[] {1.0F, -1.0F}) {
            if (fall(side) <= 0.0F) continue;
            Vector3f at = new Vector3f();
            float lowest = -Float.MAX_VALUE;
            boolean warden = torsoHeight == WardenBody.TORSO_HEIGHT;
            for (float y = warden ? -16 : TOP; y <= torsoHeight; y += 4.0F) {
                float width = warden ? (y < 0 ? 8 : 9) : 4;
                lowest = Math.max(lowest, place(side, side * width, y + shift, 0.0F, at).y);
            }
            for (Limb limb : Limb.LIMBS) {
                if (limb.isRight() == side > 0.0F || !present.test(limb)) continue;
                Vector3f rotation = rotations[limb.ordinal()];
                float pivotY = warden ? WardenBody.pivot(limb).y() : limb.pivot().y() + shift;
                float pivotX = warden ? WardenBody.pivot(limb).x() : limb.pivot().x();
                float radius = warden ? (limb.isArm() ? 4 : 3) : 2;
                float axis = warden ? WardenBody.axis(limb) : limb.axisX(false);
                Matrix3f turn = new Matrix3f().rotationZYX(rotation.z + limbTurn(limb, pivotY), rotation.y, rotation.x);
                float pivot = placeLimb(limb, pivotX, pivotY, 0.0F, rotation.x, at).y;
                for (float x : new float[] {-radius, radius}) {
                    for (float y : new float[] {warden ? 0 : limb.topY(), warden ? (limb.isArm() ? 28 : 13) : limb.endY()}) {
                        for (float z : new float[] {-radius, radius}) {
                            lowest = Math.max(lowest, pivot + turn.transform(at.set(axis + x, y, z)).y);
                        }
                    }
                }
            }
            float lift = Math.max(0.0F, lowest - (SOLES - GROUND_GAP)) * GrabScene.smooth(fall(side) / 0.3F);
            if (side > 0.0F) liftLeft = lift;
            else liftRight = lift;
        }
    }
}
