package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.grab.SplitStrands;
import fr.nolimbsleft.client.grab.SplitStrands.Kind;
import fr.nolimbsleft.client.grab.SplitStrands.Strand;
import fr.nolimbsleft.grab.GrabTuning;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.List;

/**
 * The tissue across a split's tear ({@link SplitStrands}) as it looks at one moment of it, in the gore
 * texture: joining the halves, sagging when they spring back, thinning in the middle as it is stretched;
 * then, snapped, its two ends shrunk back, hanging from either half, swinging, and lying along the cut
 * once the half lies on the ground. Fibres, tendons and guts are little square rods, membranes flat strips.
 */
final class SplitStrandMesh {

    private static final Vector3f DOWN = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final int GUT_TINT = 0xFFC88880;
    private static final int MEMBRANE_TINT = 0xFFB46C66;
    private static final int SINEW_TINT = 0xFFC07C74;

    /** Where the halves are: as the split bends them, or as they have fallen. */
    interface Halves {
        /** Where the point {@code x, y, z} of the half {@code side} of the straight body is, into {@code dest}. */
        Vector3f place(float side, float x, float y, float z, Vector3f dest);

        /** How the direction {@code x, y, z} of that half is turned at height {@code at}, into {@code dest}. */
        Vector3f turned(float side, float at, float x, float y, float z, Vector3f dest);
    }

    private final SplitPose pose;
    private final Halves halves;
    private final float time;
    private final List<TornMesh.Quad> into;

    private SplitStrandMesh(SplitPose pose, Halves halves, float time, List<TornMesh.Quad> into) {
        this.pose = pose;
        this.halves = halves;
        this.time = time;
        this.into = into;
    }

    /** The strands of the body bent as {@code pose} says, those (or the ends) on {@code sides}, added to {@code into}; a strand still whole needs both. */
    static void add(SplitPose pose, float[] sides, List<TornMesh.Quad> into) {
        add(pose, new Halves() {
            @Override
            public Vector3f place(float side, float x, float y, float z, Vector3f dest) {
                return pose.place(side, x, y, z, dest);
            }

            @Override
            public Vector3f turned(float side, float at, float x, float y, float z, Vector3f dest) {
                return SplitPose.turned(pose.turn(side, at), x, y, z, dest);
            }
        }, pose.time(), sides, into);
    }

    /** The same at {@code time} (ticks since the split began), the {@code halves} being anywhere: {@code pose} says only how the body was torn. */
    static void add(SplitPose pose, Halves halves, float time, float[] sides, List<TornMesh.Quad> into) {
        SplitStrandMesh mesh = new SplitStrandMesh(pose, halves, time, into);
        for (Strand strand : pose.strands()) {
            if (time <= strand.reached()) continue;
            if (time < strand.snapped()) {
                if (sides.length == 2) mesh.whole(strand);
            } else {
                for (float side : sides) mesh.end(strand, side);
            }
        }
    }

    private Vector3f root(Strand strand, float side) {
        float x = pose.wander(strand.y()) * pose.torn(strand.y()) + side * 0.2F;
        return halves.place(side, x, strand.y(), strand.z(), new Vector3f());
    }

    /** Joining the halves: straight when taut, sagging by what it is longer than the gap. */
    private void whole(Strand strand) {
        Vector3f left = root(strand, 1.0F);
        Vector3f right = root(strand, -1.0F);
        float gap = left.distance(right);
        if (gap < 0.15F) return;
        float rest = strand.rest(time) * (strand.kind() == Kind.GUT ? SplitTuning.GUT_SLACK : 1.0F);
        float sag = 0.55F * Mth.sqrt(Math.max(0.0F, rest * rest - gap * gap));
        float stretch = Math.min(1.0F, gap / strand.snapGap());
        int segments = strand.kind() == Kind.SHEET ? 4 : SplitTuning.STRAND_SEGMENTS;
        Vector3f[] points = new Vector3f[segments + 1];
        float[] widths = new float[segments + 1];
        for (int i = 0; i <= segments; i++) {
            float u = (float) i / segments;
            points[i] = new Vector3f(left).lerp(right, u);
            float arch = 4.0F * u * (1.0F - u);
            points[i].y += sag * arch;
            // Outwards too, off the body's front or back.
            if (strand.kind() == Kind.GUT) points[i].z -= 0.5F * sag * arch;
            // Thinnest where it will give.
            float off = (u - strand.breakAt()) / 0.45F;
            widths[i] = strand.width() * (1.0F - SplitTuning.NECKING * stretch * stretch * (float) Math.exp(-off * off));
        }
        line(strand, points, widths, 1.0F);
    }

    /** Snapped: the end left on the half {@code side}. */
    private void end(Strand strand, float side) {
        float since = time - strand.snapped();
        boolean gut = strand.kind() == Kind.GUT;
        float length = strand.snapGap() * (side > 0.0F ? strand.breakAt() : 1.0F - strand.breakAt()) * (gut ? SplitTuning.GUT_SLACK : 1.0F);
        length *= Mth.lerp((float) Math.exp(-since / SplitTuning.RECOIL_TICKS), SplitTuning.RECOIL_SHARE, 1.0F);
        length = Math.min(length, gut ? SplitTuning.GUT_LONGEST : SplitTuning.END_LONGEST);
        if (length < 0.15F) return;
        Vector3f open = halves.turned(side, strand.y(), -side, 0.0F, 0.0F, new Vector3f());
        Vector3f along = halves.turned(side, strand.y(), 0.0F, 1.0F, 0.0F, new Vector3f());
        float still = 1.0F - Mth.clamp((time - GrabTuning.SPLIT_LAID_TICK + 4.0F) / 4.0F, 0.0F, 1.0F);
        int segments = strand.kind() == Kind.SHEET ? 3 : SplitTuning.END_SEGMENTS;
        Vector3f[] points = new Vector3f[segments + 1];
        float[] widths = new float[segments + 1];
        points[0] = root(strand, side);
        float lean = 0.35F * SplitPose.noise(strand.pick(), 5);
        for (int i = 1; i <= segments; i++) {
            float t = Math.max(0.0F, since - SplitTuning.SWING_LAG * (i - 1));
            // From where it was pulled, over to the other half, down to hanging: swinging past, less and less, its end the heaviest.
            float swing = SplitTuning.SWING_FROM * (1.0F - 0.45F * i / segments) * (float) Math.exp(-t / SplitTuning.SWING_DAMPING) * Mth.cos(Mth.TWO_PI * t / SplitTuning.SWING_PERIOD) * still;
            Vector3f direction = new Vector3f(DOWN).mul(Mth.cos(swing)).add(-side * Mth.sin(swing), 0.0F, lean);
            // Not into the half: along its cut instead.
            float into = direction.dot(open);
            float least = 0.12F - 0.08F * i / segments;
            if (into < least) direction.add(new Vector3f(open).mul(least - into)).add(new Vector3f(along).mul(0.25F * (least - into)));
            direction.normalize().mul(length / segments);
            points[i] = new Vector3f(points[i - 1]).add(direction);
            widths[i] = strand.width() * Mth.lerp((float) i / segments, 1.0F, gut ? 0.45F : 0.3F);
        }
        widths[0] = strand.width();
        line(strand, points, widths, side);
    }

    private void line(Strand strand, Vector3f[] points, float[] widths, float side) {
        GoreMaterial material = switch (strand.kind()) {
            case FIBRE -> strand.pick() % 3 == 0 ? GoreMaterial.SINEW : GoreMaterial.WOUND_EDGE;
            case SHEET -> GoreMaterial.WOUND_EDGE;
            case TENDON -> GoreMaterial.SINEW;
            case GUT -> GoreMaterial.GUT;
        };
        int tint = strand.kind() == Kind.GUT ? GUT_TINT : strand.kind() == Kind.SHEET ? MEMBRANE_TINT : SINEW_TINT;
        float u = material.u() + Math.floorMod(strand.pick() * 5, material.width() - 4);
        float v = material.v() + Math.floorMod(strand.pick() * 3, material.height() - points.length);
        // Across a strip: along the cut's height, so that strips one above the other make one sheet.
        Vector3f strip = halves.turned(side, strand.y(), 0.0F, 1.0F, 0.0F, new Vector3f());
        if (time < strand.snapped()) strip.set(DOWN);
        for (int i = 0; i + 1 < points.length; i++) {
            Vector3f a = points[i];
            Vector3f b = points[i + 1];
            Vector3f along = new Vector3f(b).sub(a);
            if (along.lengthSquared() < 1.0E-6F) continue;
            float v0 = (v + i) / GoreMaterial.TEXTURE_SIZE;
            float v1 = (v + i + 1.0F) / GoreMaterial.TEXTURE_SIZE;
            if (strand.kind() == Kind.SHEET) {
                Vector3f across = new Vector3f(strip);
                quad(a, b, across, widths[i] / 2.0F, widths[i + 1] / 2.0F, null, 0.0F, 0.0F, u, v0, v1, tint);
                continue;
            }
            Vector3f deep = Math.abs(along.z) > 0.9F * along.length() ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 0.0F, 1.0F);
            Vector3f across = new Vector3f(along).cross(deep).normalize();
            deep = new Vector3f(across).cross(along).normalize();
            for (float sign : new float[] {-1.0F, 1.0F}) {
                quad(a, b, across, widths[i] / 2.0F, widths[i + 1] / 2.0F, deep, sign * widths[i] / 2.0F, sign * widths[i + 1] / 2.0F, u, v0, v1, tint);
                quad(a, b, deep, widths[i] / 2.0F, widths[i + 1] / 2.0F, across, sign * widths[i] / 2.0F, sign * widths[i + 1] / 2.0F, u + 1.0F, v0, v1, tint);
            }
        }
    }

    /** A face from {@code a} to {@code b}, {@code halfA} to {@code halfB} either way {@code across}, moved {@code offA} and {@code offB} along {@code off}. */
    private void quad(Vector3f a, Vector3f b, Vector3f across, float halfA, float halfB, Vector3f off, float offA, float offB,
                      float u, float v0, float v1, int tint) {
        Vector3f p = off == null ? new Vector3f(a) : new Vector3f(off).mul(offA).add(a);
        Vector3f q = off == null ? new Vector3f(b) : new Vector3f(off).mul(offB).add(b);
        float u0 = u / GoreMaterial.TEXTURE_SIZE;
        float u1 = (u + 2.0F) / GoreMaterial.TEXTURE_SIZE;
        float[][] corners = {
                {p.x - across.x * halfA, p.y - across.y * halfA, p.z - across.z * halfA, u0, v0},
                {q.x - across.x * halfB, q.y - across.y * halfB, q.z - across.z * halfB, u0, v1},
                {q.x + across.x * halfB, q.y + across.y * halfB, q.z + across.z * halfB, u1, v1},
                {p.x + across.x * halfA, p.y + across.y * halfA, p.z + across.z * halfA, u1, v0}
        };
        Vector3f normal = off == null ? new Vector3f(b).sub(a).cross(across).normalize() : new Vector3f(off).mul(Math.signum(offA));
        into.add(new TornMesh.Quad(corners, normal, tint));
    }
}
