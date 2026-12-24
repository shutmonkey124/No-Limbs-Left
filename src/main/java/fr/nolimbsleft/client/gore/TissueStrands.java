package fr.nolimbsleft.client.gore;

import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;

/**
 * Strands of flesh and sinew between two pieces of a body coming apart, as quads in model pixels: each
 * hangs slack, then pulls taut and thin as the pieces part, and snaps at a moment of its own; its two
 * ends spring back to their piece, whip and hang there. A pure function of where the pieces are and of
 * how long ago each strand snapped ({@link Breaks}): the same on every client, at any frame rate. What
 * strands there are is the caller's ({@link LimbTearRenderer}'s for a limb).
 */
final class TissueStrands {

    /**
     * A strand, from {@code from} on one piece to {@code to} on the other (each in its piece's space),
     * {@code width} thick, {@code slack} long before it pulls taut; it snaps once the pieces have parted by
     * the share {@code snapsAt} (past 1: only when they come apart), {@code breaksAt} of its length from the
     * first piece; {@code phase} (0 to 1) sets its own swing and texels apart.
     */
    record Strand(Vector3fc from, Vector3fc to, float width, float slack, float snapsAt, float breaksAt, float phase, GoreMaterial material) {}

    /** How long ago (ticks) a strand that snaps once the pieces have parted by {@code opening} did; negative while it holds. */
    @FunctionalInterface
    interface Breaks {
        float brokenFor(float opening);
    }

    /** Texels (0 to 1 over the texture) strands show, whatever their material, and their colour. */
    record Paint(float u0, float v0, float u1, float v1, int color) {}

    private static final int NODES = 5;
    /** Texels along a strand, whatever its length: they stretch with it. */
    private static final float TEXELS_ALONG = 10.0F;
    /** How much thinner the middle of a strand is just before it snaps, and the end of a snapped one. */
    private static final float THINNING = 0.68F;
    private static final float TAPER = 0.55F;
    private static final float MIN_HALF = 0.09F;
    private static final float MAX_SAG = 0.4F;
    /** A snapped end springs back to about this length (pixels), over this long (ticks), whips and droops. */
    private static final float HANGING = 1.0F;
    private static final float HANGING_MORE = 1.1F;
    private static final float SPRING_BACK = 0.9F;
    private static final float WHIP_PERIOD = 3.5F;
    private static final float WHIP_DAMPING = 2.4F;
    private static final float WHIP = 0.6F;
    private static final float DROOP_TICKS = 4.5F;
    private static final Vector3fc DOWN = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final float WET_LIFT = 1.0F;

    private TissueStrands() {}

    /**
     * Adds {@code strands} to {@code into}: {@code first} and {@code second} place their two pieces,
     * {@code reach} is how far those part in all (pixels), {@code remains} how much of the snapped ends still
     * shows (1: all, 0: gone, drawn back in); in {@code paint} if there is one, else each in its material.
     * With {@code secondEnds} false, only the first piece's ends show (the other is gone).
     */
    static void add(List<TornMesh.Quad> into, List<Strand> strands, Matrix4f first, Matrix4f second, float reach, Breaks breaks, float remains,
                    boolean secondEnds, @Nullable Paint paint) {
        for (Strand strand : strands) {
            Vector3f a = first.transformPosition(new Vector3f(strand.from()));
            Vector3f b = second.transformPosition(new Vector3f(strand.to()));
            Paint own = paint != null ? paint : paint(strand);
            float snapLength = strand.slack() + Math.min(1.0F, strand.snapsAt()) * reach;
            float broken = breaks.brokenFor(strand.snapsAt());
            if (broken < 0.0F) {
                holding(into, strand, a, b, snapLength, own);
            } else {
                snapped(into, strand, a, b, strand.breaksAt() * snapLength, broken, remains, own);
                if (secondEnds) snapped(into, strand, b, a, (1.0F - strand.breaksAt()) * snapLength, broken, remains, own);
            }
        }
    }

    /** Joining the pieces: sagging while slack, thinner in the middle the tauter it is. */
    private static void holding(List<TornMesh.Quad> into, Strand strand, Vector3f a, Vector3f b, float snapLength, Paint paint) {
        float distance = a.distance(b);
        float slack = strand.slack();
        float sag = distance >= slack ? 0.0F : Math.min(MAX_SAG, Mth.sqrt(0.375F * (slack * slack - distance * distance)));
        float taut = Mth.clamp((distance - slack) / Math.max(0.1F, snapLength - slack), 0.0F, 1.0F);
        float aside = (strand.phase() - 0.5F) * sag;
        Vector3f[] nodes = new Vector3f[NODES];
        float[] half = new float[NODES];
        for (int i = 0; i < NODES; i++) {
            float s = i / (NODES - 1.0F);
            float middle = 4.0F * s * (1.0F - s);
            nodes[i] = new Vector3f(a).lerp(b, s).add(aside * middle, sag * middle, -aside * middle);
            half[i] = Math.max(MIN_HALF, strand.width() / 2.0F * (1.0F - THINNING * taut * middle));
        }
        tube(into, nodes, half, paint);
    }

    /** One end of a snapped strand, {@code length} long as it snapped, left on the piece it holds to at {@code root}. */
    private static void snapped(List<TornMesh.Quad> into, Strand strand, Vector3f root, Vector3f other, float length, float broken, float remains,
                                Paint paint) {
        float hanging = Math.min(length, HANGING + HANGING_MORE * strand.phase());
        float now = (hanging + (length - hanging) * (float) Math.exp(-broken / SPRING_BACK)) * remains;
        if (now < 0.05F) return;
        Vector3f along = new Vector3f(other).sub(root);
        if (along.lengthSquared() < 1.0E-6F) along.set(DOWN);
        along.normalize();
        Vector3f across = new Vector3f(along).cross(DOWN);
        if (across.lengthSquared() < 1.0E-4F) across.set(1.0F, 0.0F, 0.0F);
        across.normalize();
        float t = broken / DROOP_TICKS;
        float droop = t >= 1.0F ? 1.0F : t * t * (3.0F - 2.0F * t);
        float whip = WHIP * now * (float) Math.exp(-broken / WHIP_DAMPING) * Mth.sin(Mth.TWO_PI * broken / WHIP_PERIOD)
                * (strand.phase() < 0.5F ? 1.0F : -1.0F);
        Vector3f[] nodes = new Vector3f[NODES];
        float[] half = new float[NODES];
        for (int i = 0; i < NODES; i++) {
            float s = i / (NODES - 1.0F);
            nodes[i] = new Vector3f(along).mul(now * s * (1.0F - 0.5F * droop * s))
                    .add(new Vector3f(DOWN).mul(0.65F * now * droop * s * s))
                    .add(new Vector3f(across).mul(whip * s * s)).add(root);
            half[i] = Math.max(MIN_HALF, strand.width() / 2.0F * (1.0F - TAPER * s));
        }
        tube(into, nodes, half, paint);
    }

    /** A square tube through {@code nodes}, closed at its end. */
    private static void tube(List<TornMesh.Quad> into, Vector3f[] nodes, float[] half, Paint paint) {
        int last = nodes.length - 1;
        Vector3f axis = new Vector3f(nodes[last]).sub(nodes[0]);
        if (axis.lengthSquared() < 1.0E-6F) return;
        // One frame for the whole tube: its rings line up.
        Vector3f u = new Vector3f(axis).cross(Math.abs(axis.z) > Math.abs(axis.x) + Math.abs(axis.y) ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 0.0F, 1.0F))
                .normalize();
        Vector3f v = new Vector3f(axis).cross(u).normalize();
        float[] aroundU = {1.0F, 1.0F, -1.0F, -1.0F};
        float[] aroundV = {1.0F, -1.0F, -1.0F, 1.0F};
        for (int side = 0; side < 4; side++) {
            int next = (side + 1) % 4;
            Vector3f outwards = new Vector3f(u).mul(aroundU[side] + aroundU[next]).add(new Vector3f(v).mul(aroundV[side] + aroundV[next])).normalize();
            Vector3f normal = new Vector3f(outwards).add(0.0F, -WET_LIFT, 0.0F).normalize();
            for (int i = 0; i < last; i++) {
                float v0 = Mth.lerp((float) i / last, paint.v0(), paint.v1());
                float v1 = Mth.lerp((i + 1.0F) / last, paint.v0(), paint.v1());
                into.add(new TornMesh.Quad(GoreFaces.wound(new float[][] {
                        corner(nodes[i], u, v, half[i] * aroundU[side], half[i] * aroundV[side], paint.u0(), v0),
                        corner(nodes[i], u, v, half[i] * aroundU[next], half[i] * aroundV[next], paint.u1(), v0),
                        corner(nodes[i + 1], u, v, half[i + 1] * aroundU[next], half[i + 1] * aroundV[next], paint.u1(), v1),
                        corner(nodes[i + 1], u, v, half[i + 1] * aroundU[side], half[i + 1] * aroundV[side], paint.u0(), v1)
                }, outwards), normal, paint.color()));
            }
        }
        float[][] end = new float[4][];
        for (int side = 0; side < 4; side++) {
            end[side] = corner(nodes[last], u, v, half[last] * aroundU[side], half[last] * aroundV[side], paint.u0(), paint.v1());
        }
        axis.normalize();
        into.add(new TornMesh.Quad(GoreFaces.wound(end, axis), axis, paint.color()));
    }

    private static float[] corner(Vector3f at, Vector3f u, Vector3f v, float du, float dv, float texU, float texV) {
        return new float[] {at.x + u.x * du + v.x * dv, at.y + u.y * du + v.y * dv, at.z + u.z * du + v.z * dv, texU, texV};
    }

    /** A strip of the strand's material, as wide as it is. */
    private static Paint paint(Strand strand) {
        GoreMaterial material = strand.material();
        float across = Math.max(1.0F, Math.round(strand.width() * GoreTuning.GORE_TEXELS_PER_PIXEL));
        float u = material.u() + (float) Math.floor(strand.phase() * (material.width() - across));
        float v = material.v() + (float) Math.floor(strand.phase() * 7.3F % 1.0F * (material.height() - TEXELS_ALONG));
        float size = GoreMaterial.TEXTURE_SIZE;
        return new Paint(u / size, v / size, (u + across) / size, (v + TEXELS_ALONG) / size, GoreFaces.grey(0.86F + 0.14F * strand.phase()));
    }
}
