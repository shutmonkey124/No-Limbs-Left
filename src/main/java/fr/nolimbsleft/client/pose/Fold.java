package fr.nolimbsleft.client.pose;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where a part of a body bends: an elbow or knee ({@link #hinge}), a waist ({@link #waist}). Whatever box
 * or mesh crosses it (skin, sleeve, armour, blood) is cut there in two pieces, each turned with its side
 * of the joint, which meet on the plane that halves the bend: no gap on the outside of the bend, no
 * overlap on the inside, lengths kept. Beyond a right angle the outside is cut off flat ({@link #CORNER}),
 * where the two pieces alone would meet in a long spike. Boxes one around another stay so. Only geometry,
 * in the part's own space (model pixels, y down, the part along y), nothing of the game: {@code LimbJoint}
 * draws a model's parts with it, {@code gore.GoreQuads} the mod's own meshes.
 */
public final class Fold {

    /**
     * Takes a face once cut and turned: four corners starting with {x, y, z, u, v}, wound as
     * the face given, and its normal; both to be read during the call only.
     */
    @FunctionalInterface
    public interface Sink {
        void quad(float[][] corners, Vector3f normal);
    }

    /** How far the outside of a box may reach past the joint, as a share of its half thickness: a right angle's corner. */
    private static final float CORNER = 1.0F;
    /** What is left of a segment's inside at the sharpest bend (pixels). */
    private static final float LEAST_INSIDE = 0.25F;
    /** Beyond this the two pieces would be folded flat on each other (radians). */
    private static final float MAX_BEND = 2.6F;
    /** Corners this near the joint are on it (pixels). */
    private static final float ON_JOINT = 1.0E-3F;
    /** Where a corner at the joint keeps how far outwards it is, after its texture coordinates. */
    private static final int OUT = 5;

    private final Vector3f joint;
    private final float lengthScale;
    /** How the whole is turned about the joint (the upper piece's own turn), and the lower piece from the upper. */
    private final Quaternionf upperTurn;
    private final Quaternionf lowerTurn;
    /** The part of it that bends (the rest twists about y), and half of it. */
    private final Quaternionf swing;
    private final Quaternionf halfTurn;
    private final float halfTwistSin;
    private final float halfTwistCos;
    /** Horizontal, towards the outside of the bend; and the bend's half angle. */
    private final float outX;
    private final float outZ;
    private final float slope;
    private final float halfCos;
    /** What {@link #whole} hands on. */
    private final Vector3f position = new Vector3f();
    private final float[][] turned = new float[4][5];

    private Fold(float x, float y, float z, Quaternionfc upperTurn, Quaternionfc lower, float lengthScale) {
        this.joint = new Vector3f(x, y, z);
        this.lengthScale = lengthScale;
        this.upperTurn = new Quaternionf(upperTurn);
        Vector3f along = lower.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        float side = (float) Math.sqrt(along.x * along.x + along.z * along.z);
        float angle = (float) Math.atan2(side, along.y);
        // The outside is opposite to where the lower piece goes.
        this.outX = side < 1.0E-6F ? 0.0F : -along.x / side;
        this.outZ = side < 1.0E-6F ? 1.0F : -along.z / side;
        this.swing = new Quaternionf().rotationAxis(angle, -outZ, 0.0F, outX);
        Quaternionf twist = new Quaternionf(swing).conjugate().mul(lower);
        float halfTwist = (float) Math.IEEEremainder(2.0 * Math.atan2(twist.y, twist.w), 2.0 * Math.PI) / 2.0F;
        this.halfTwistSin = (float) Math.sin(halfTwist);
        this.halfTwistCos = (float) Math.cos(halfTwist);
        float drawn = Math.min(angle, MAX_BEND);
        if (drawn < angle) swing.rotationAxis(drawn, -outZ, 0.0F, outX);
        this.lowerTurn = new Quaternionf(swing).rotateY(2.0F * halfTwist);
        this.halfTurn = new Quaternionf().rotationAxis(drawn / 2.0F, -outZ, 0.0F, outX).rotateY(halfTwist);
        this.slope = (float) Math.tan(drawn / 2.0F);
        this.halfCos = (float) Math.cos(drawn / 2.0F);
    }

    /**
     * An elbow or a knee at height {@code y}: what is below turned by {@code angle} (radians) about x, a
     * positive one towards {@code +z} (the back), everything below the part's pivot {@code lengthScale}
     * times as long.
     */
    public static Fold hinge(float y, float angle, float lengthScale) {
        return new Fold(0.0F, y * lengthScale, 0.0F, new Quaternionf(), new Quaternionf().rotationX(angle), lengthScale);
    }

    /** A waist at {@code x}, {@code y}, {@code z}: what is above turned by {@code upper} (a little twist is taken too), what is below still. */
    public static Fold waist(float x, float y, float z, Quaternionfc upper) {
        return new Fold(x, y, z, upper, new Quaternionf(upper).conjugate(), 1.0F);
    }

    /** This fold, of the same part {@code factor} times as big. */
    public Fold scaled(float factor) {
        if (factor == 1.0F) return this;
        return new Fold(joint.x * factor, joint.y * factor, joint.z * factor, upperTurn, lowerTurn, lengthScale);
    }

    /**
     * How one box is cut: its upper piece ends on the plane {@code start + slope * out} below the joint,
     * {@code out} being how far a point is towards the outside; its lower piece mirrors it. Between the two,
     * from {@code open} on outwards, a wedge.
     */
    public record Seam(float start, float slope, float open) {}

    /** The seam of what is thin or bent little: the two pieces meet everywhere, whatever their thickness. */
    public Seam sharp() {
        return new Seam(0.0F, slope, Float.POSITIVE_INFINITY);
    }

    /** The seam of a box from {@code x0}, {@code y0}, {@code z0} to {@code x1}, {@code y1}, {@code z1}. */
    public Seam seam(float x0, float y0, float z0, float x1, float y1, float z1) {
        float in = Float.POSITIVE_INFINITY;
        float out = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < 4; i++) {
            float far = outwards(ringX((i & 1) == 0 ? x0 : x1, i < 2 ? z0 : z1), ringZ((i & 1) == 0 ? x0 : x1, i < 2 ? z0 : z1));
            in = Math.min(in, far);
            out = Math.max(out, far);
        }
        // Neither piece is cut further than its own end.
        float room = Math.max(0.0F, Math.min(joint.y - lengthened(y0), lengthened(y1) - joint.y) - LEAST_INSIDE);
        float inside = clamp(in * slope, room);
        float outside = clamp(out > 0.0F ? out * Math.min(slope, CORNER) : out * slope, room);
        float cut = out - in < 1.0E-4F ? slope : (outside - inside) / (out - in);
        float start = inside - cut * in;
        if (slope - cut < 1.0E-5F) return sharp();
        return new Seam(start, cut, start / (slope - cut));
    }

    private static float clamp(float value, float limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    /**
     * Cuts a face: {@code corners} (four, {x, y, z, u, v}), with its {@code normal}, of a box cut along
     * {@code seam}. {@code sink} is given each piece of it, and what closes the outside between them.
     */
    public void cut(float[][] corners, Vector3fc normal, Seam seam, Sink sink) {
        float cutY = joint.y / lengthScale;
        boolean anyAbove = false;
        boolean anyBelow = false;
        for (float[] corner : corners) {
            anyAbove |= corner[1] < cutY - ON_JOINT;
            anyBelow |= corner[1] > cutY + ON_JOINT;
        }
        boolean anyOn = false;
        for (float[] corner : corners) anyOn |= Math.abs(corner[1] - cutY) <= ON_JOINT;
        if (!anyOn && anyAbove != anyBelow && corners.length == 4) {
            whole(corners, normal, anyBelow, sink);
            return;
        }
        boolean lies = !anyAbove && !anyBelow;
        int count = corners.length;
        // Going round the face: the corners of each piece, and where it crosses the joint, on both sides of it.
        float[][] upper = new float[count + 2][];
        float[][] lower = new float[count + 2][];
        float[][] seams = new float[4][];
        int uppers = 0;
        int lowers = 0;
        int crossings = 0;
        boolean down = true;
        for (int i = 0; i < count; i++) {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % count];
            float fromA = a[1] - cutY;
            float fromB = b[1] - cutY;
            if (Math.abs(fromA) <= ON_JOINT) {
                float[] above = onSeam(a, a, b, 0.0F, seam, false);
                float[] below = onSeam(a, a, b, 0.0F, seam, true);
                if (anyAbove || lies) upper[uppers++] = above;
                if (anyBelow) {
                    lower[lowers++] = below;
                    // A mesh cut there already: the wedge goes with its lower face.
                    if (!anyAbove && crossings < 4) {
                        if (crossings == 0) down = fromB > ON_JOINT;
                        crossings = crossing(seams, crossings, above, below);
                    }
                }
                continue;
            }
            if (fromA < 0.0F) upper[uppers++] = above(a);
            else lower[lowers++] = below(a);
            if (Math.abs(fromB) > ON_JOINT && fromA < 0.0F != fromB < 0.0F) {
                float at = fromA / (fromA - fromB);
                float[] above = onSeam(null, a, b, at, seam, false);
                float[] below = onSeam(null, a, b, at, seam, true);
                upper[uppers++] = above;
                lower[lowers++] = below;
                if (crossings == 0) down = fromA < 0.0F;
                if (crossings < 4) crossings = crossing(seams, crossings, above, below);
            }
        }
        if (uppers > 2) emit(upper, uppers, upperTurn.transform(new Vector3f(normal)), sink);
        if (lowers > 2) emit(lower, lowers, upperTurn.transform(lowerTurn.transform(new Vector3f(normal))), sink);
        if (crossings == 4) wedge(seams, down, seam, upperTurn.transform(halfTurn.transform(new Vector3f(normal))), sink);
    }

    /** A face all on one side of the joint: most of a mesh's, turned without making anything new. */
    private void whole(float[][] corners, Vector3fc normal, boolean below, Sink sink) {
        for (int i = 0; i < corners.length; i++) {
            float[] corner = corners[i];
            position.set(corner[0] - joint.x, lengthened(corner[1]) - joint.y, corner[2] - joint.z);
            if (below) lowerTurn.transform(position);
            upperTurn.transform(position).add(joint);
            float[] to = turned[i];
            to[0] = position.x;
            to[1] = position.y;
            to[2] = position.z;
            to[3] = corner[3];
            to[4] = corner[4];
        }
        position.set(normal);
        if (below) lowerTurn.transform(position);
        sink.quad(turned, upperTurn.transform(position));
    }

    private static int crossing(float[][] seams, int count, float[] above, float[] below) {
        seams[count] = above;
        seams[count + 1] = below;
        return count + 2;
    }

    /**
     * What closes the outside of the bend, between the ends of an upper and a lower piece ({@code seams}: above
     * and below where the face crosses the joint, then where it crosses back; {@code down}: downwards first).
     */
    private void wedge(float[][] seams, boolean down, Seam seam, Vector3f normal, Sink sink) {
        float first = seams[0][OUT] - seam.open;
        float second = seams[2][OUT] - seam.open;
        if (!(first > ON_JOINT) && !(second > ON_JOINT)) return;
        float[] above0 = seams[0], below0 = seams[1], above1 = seams[2], below1 = seams[3];
        // The pieces meet part way: from there on only.
        if (first < 0.0F) {
            above0 = mix(above0, above1, first / (first - second));
            below0 = mix(below0, below1, first / (first - second));
        } else if (second < 0.0F) {
            above1 = mix(above1, above0, second / (second - first));
            below1 = mix(below1, below0, second / (second - first));
        }
        float[][] quad = down ? new float[][] {above0, below0, below1, above1} : new float[][] {below0, above0, above1, below1};
        // Closed at one end, a triangle: its corner said twice at the end, so that its first three always make a face.
        if (same(quad[0], quad[1])) quad = new float[][] {quad[1], quad[2], quad[3], quad[3]};
        else if (same(quad[2], quad[3])) quad = new float[][] {quad[0], quad[1], quad[2], quad[2]};
        sink.quad(quad, normal);
    }

    private static boolean same(float[] a, float[] b) {
        return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) < ON_JOINT;
    }

    private static float[] mix(float[] a, float[] b, float t) {
        float[] mixed = new float[a.length];
        for (int i = 0; i < a.length; i++) mixed[i] = a[i] + (b[i] - a[i]) * t;
        return mixed;
    }

    private static void emit(float[][] corners, int count, Vector3f normal, Sink sink) {
        for (int i = 1; i + 1 < count; i += 2) {
            sink.quad(new float[][] {corners[0], corners[i], corners[i + 1], corners[Math.min(i + 2, count - 1)]}, normal);
        }
    }

    /**
     * Where the edge from {@code a} to {@code b} crosses the joint, {@code at} of the way ({@code corner}: a
     * corner there already), as the end of the upper piece or the lower; its texels are shared out along
     * the way it is, the wedge taking its part of them.
     */
    private float[] onSeam(@Nullable float[] corner, float[] a, float[] b, float at, Seam seam, boolean below) {
        float x = (corner != null ? corner[0] : a[0] + (b[0] - a[0]) * at) - joint.x;
        float z = (corner != null ? corner[2] : a[2] + (b[2] - a[2]) * at) - joint.z;
        float ringX = x * halfTwistCos + z * halfTwistSin;
        float ringZ = z * halfTwistCos - x * halfTwistSin;
        float out = ringX * outX + ringZ * outZ;
        float past = seam.start + seam.slope * out;
        Vector3f place = new Vector3f(ringX, below ? -past : past, ringZ);
        if (below) swing.transform(place);
        float t = at;
        float apart = Math.max(0.0F, (slope * out - past) * halfCos);
        if (corner == null && seam.open != Float.POSITIVE_INFINITY && apart > 0.0F) {
            float cutY = joint.y / lengthScale;
            float down = b[1] > a[1] ? 1.0F : -1.0F;
            float length = Math.abs((below ? Math.max(a[1], b[1]) : Math.min(a[1], b[1])) - cutY);
            float share = length * apart / (length * lengthScale + past + apart);
            t += (below ? down : -down) * share / Math.abs(b[1] - a[1]);
        }
        return placed(place, corner != null ? corner[3] : a[3] + (b[3] - a[3]) * t, corner != null ? corner[4] : a[4] + (b[4] - a[4]) * t, out);
    }

    private float[] above(float[] corner) {
        return placed(new Vector3f(corner[0] - joint.x, lengthened(corner[1]) - joint.y, corner[2] - joint.z), corner[3], corner[4], 0.0F);
    }

    private float[] below(float[] corner) {
        Vector3f place = lowerTurn.transform(new Vector3f(corner[0] - joint.x, lengthened(corner[1]) - joint.y, corner[2] - joint.z));
        return placed(place, corner[3], corner[4], 0.0F);
    }

    private float[] placed(Vector3f fromJoint, float u, float v, float out) {
        upperTurn.transform(fromJoint);
        return new float[] {fromJoint.x + joint.x, fromJoint.y + joint.y, fromJoint.z + joint.z, u, v, out};
    }

    private float ringX(float x, float z) {
        return (x - joint.x) * halfTwistCos + (z - joint.z) * halfTwistSin;
    }

    private float ringZ(float x, float z) {
        return (z - joint.z) * halfTwistCos - (x - joint.x) * halfTwistSin;
    }

    private float outwards(float ringX, float ringZ) {
        return ringX * outX + ringZ * outZ;
    }

    /** Below the pivot, the part is drawn {@link #lengthScale} times as long. */
    private float lengthened(float y) {
        return y > 0.0F ? y * lengthScale : y;
    }

    /** Where the joint is (as drawn), and how what hangs from the part at height {@code y} is turned about it. */
    public Vector3fc joint() {
        return joint;
    }

    public Quaternionf turnAt(float y) {
        Quaternionf turn = new Quaternionf(upperTurn);
        return y <= joint.y ? turn : turn.mul(lowerTurn);
    }
}
