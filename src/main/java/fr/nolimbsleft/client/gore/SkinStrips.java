package fr.nolimbsleft.client.gore;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The skin (or the cloth) around a limb that comes away from the body, a pixel-wide strip after another
 * around it: each strip holds the two pieces together, stretching and narrowing over the gap so that the
 * flesh shows between them, until it splits, the split running round the limb both ways from where it
 * began; its two ends then peel back and leave the ragged edge under them ({@link TornMesh}) bare. While
 * nothing has parted, the strips are the limb's own skin, exactly. Quads in model pixels, a pure function of
 * where the pieces are and how long ago each strip split.
 */
final class SkinStrips {

    /** How far each strip lies over the two pieces, past where they part (pixels): over the raggedest of their edges. */
    static final float OVERLAP = 3.25F;
    /** Of that, what stretches along with the gap. */
    private static final float STRETCHED = 0.75F;
    /** The strips lie this far over the skin. */
    private static final float LIFT = 0.05F;
    /** Fully stretched, the middle of a strip keeps this share of its width, and sinks in by this much. */
    private static final float WAIST = 0.25F;
    private static final float EDGE_WAIST = 0.88F;
    private static final float SINK = 0.35F;
    /** The gap at which strips are half as stretched as they go (pixels). */
    private static final float HALF_STRETCHED = 2.4F;
    /** Split, the ends peel back over this long (ticks), curling out by this much. */
    private static final float PEEL_TICKS = 4.0F;
    private static final float SPRING_TICKS = 1.4F;
    private static final float CURL = 0.1F;
    /** The middle, sunk in, comes back up this fast once split (ticks): its ends must not cut through the skin they peel off. */
    private static final float RISE_TICKS = 0.6F;
    /** How unevenly the split runs. */
    private static final float UNEVEN = 0.09F;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private final List<TornMesh.Quad> into;
    private final SkinMap map;
    private final float tearY;
    private final float up;
    private final float down;
    private final Matrix4f first;
    private final Matrix4f second;
    private final float stretched;
    private final boolean raw;
    /** The side against the body: its strips do not curl out into it. */
    @Nullable
    private final Direction against;

    /**
     * @param into   where the quads go
     * @param map    the box whose sides are cut into strips, and its texels
     * @param tearY  the height where the pieces part, in the box's space
     * @param first  places the piece above it
     * @param second places the piece below it
     * @param gap    how far they have parted (pixels)
     * @param raw    whether the stretched skin reddens
     * @param against the side against the body, if any
     */
    SkinStrips(List<TornMesh.Quad> into, SkinMap map, float tearY, Matrix4f first, Matrix4f second, float gap, boolean raw,
               @Nullable Direction against) {
        this.into = into;
        this.map = map;
        this.tearY = tearY;
        up = Math.min(OVERLAP, tearY - map.minY());
        down = Math.min(OVERLAP, map.maxY() - tearY);
        this.first = first;
        this.second = second;
        stretched = Math.max(0.0F, gap) / (Math.max(0.0F, gap) + HALF_STRETCHED);
        this.raw = raw;
        this.against = against;
    }

    /**
     * Adds every strip: they split from the share {@code from} of the opening to {@code to}, starting on the
     * side {@code seed} picks; {@code breaks} tells when each did.
     */
    void add(float from, float to, int seed, TissueStrands.Breaks breaks) {
        float start = noise(seed, 0) * Mth.PI;
        float middleX = (map.minX() + map.maxX()) / 2.0F;
        float middleZ = (map.minZ() + map.maxZ()) / 2.0F;
        int index = 1;
        for (Direction side : SIDES) {
            boolean alongX = side.getAxis() == Direction.Axis.Z;
            float min = alongX ? map.minX() : map.minZ();
            float max = alongX ? map.maxX() : map.maxZ();
            int count = Math.max(1, Math.round(max - min));
            float width = (max - min) / count;
            for (int i = 0; i < count; i++, index++) {
                float middle = min + (i + 0.5F) * width;
                float x = alongX ? middle : side == Direction.WEST ? map.minX() : map.maxX();
                float z = alongX ? side == Direction.NORTH ? map.minZ() : map.maxZ() : middle;
                float angle = (float) Mth.atan2(z - middleZ, x - middleX) - start;
                float round = Math.abs(Mth.wrapDegrees(angle * Mth.RAD_TO_DEG)) / 180.0F;
                float splitsAt = Math.max(0.0F, Mth.lerp(round, from, to) + UNEVEN * noise(seed, index) * (to - from) / 0.5F);
                float split = breaks.brokenFor(splitsAt);
                if (split < 0.0F) holding(side, middle, width / 2.0F);
                else if (split < PEEL_TICKS) split(side, middle, width / 2.0F, split);
            }
        }
    }

    private void holding(Direction side, float middle, float half) {
        float edge = Mth.lerp(stretched, 1.0F, EDGE_WAIST);
        float[][] top = ends(first, side, middle, half, tearY - up, 0.0F);
        float[][] high = ends(first, side, middle, half * edge, tearY - Math.min(STRETCHED, up), 0.0F);
        float[][] waist = waist(side, middle, half, SINK * stretched);
        float[][] low = ends(second, side, middle, half * edge, tearY + Math.min(STRETCHED, down), 0.0F);
        float[][] bottom = ends(second, side, middle, half, tearY + down, 0.0F);
        quad(top, high, side, first, 0.0F);
        quad(high, waist, side, first, stretched);
        quad(waist, low, side, second, stretched);
        quad(low, bottom, side, second, 0.0F);
    }

    /** The middle of a strip, half way between the pieces, narrowed and sunk in. */
    private float[][] waist(Direction side, float middle, float half, float sink) {
        float width = half * Mth.lerp(stretched, 1.0F, WAIST);
        float[][] above = ends(first, side, middle, width, tearY, -sink);
        float[][] below = ends(second, side, middle, width, tearY, -sink);
        return between(above, below, 0.5F);
    }

    /** The two ends of a strip that split {@code ago}: springing back from the middle, then peeling off the edge. */
    private void split(Direction side, float middle, float half, float ago) {
        float peel = GoreFaces.smooth(ago / PEEL_TICKS);
        float spring = GoreFaces.smooth(ago / SPRING_TICKS);
        float curl = side == against ? 0.0F : CURL * Mth.sin(Mth.PI * peel);
        float[][] waist = waist(side, middle, half, SINK * stretched * Math.max(0.0F, 1.0F - ago / RISE_TICKS));
        for (int end = 0; end < 2; end++) {
            Matrix4f piece = end == 0 ? first : second;
            float away = end == 0 ? -up : down;
            float stretchedPart = Math.signum(away) * Math.min(STRETCHED, Math.abs(away));
            float tipY = tearY + away * peel;
            float bendY = Math.abs(away * peel) > Math.abs(stretchedPart) ? tipY : tearY + stretchedPart;
            float[][] kept = ends(piece, side, middle, half, tearY + away, 0.0F);
            float[][] bend = ends(piece, side, middle, half, bendY, 0.0F);
            float[][] tip = between(waist, ends(piece, side, middle, half * 0.8F, tipY, curl), spring);
            quad(kept, bend, side, piece, 0.0F);
            quad(bend, tip, side, piece, stretched);
        }
    }

    /** The two corners of a strip across {@code side} at height {@code y}, moved {@code out} of the box, placed by {@code piece}: {x, y, z, u, v} each. */
    private float[][] ends(Matrix4f piece, Direction side, float middle, float half, float y, float out) {
        boolean alongX = side.getAxis() == Direction.Axis.Z;
        float[][] corners = new float[2][];
        for (int i = 0; i < 2; i++) {
            float along = middle + (i == 0 ? -half : half);
            float x = alongX ? along : side == Direction.WEST ? map.minX() : map.maxX();
            float z = alongX ? side == Direction.NORTH ? map.minZ() : map.maxZ() : along;
            float[] uv = map.uv(side, x, y, z);
            Vector3f at = piece.transformPosition(x + side.getStepX() * (LIFT + out), y, z + side.getStepZ() * (LIFT + out), new Vector3f());
            corners[i] = new float[] {at.x, at.y, at.z, uv[0] / map.textureWidth(), uv[1] / map.textureHeight()};
        }
        return corners;
    }

    private static float[][] between(float[][] a, float[][] b, float t) {
        float[][] corners = new float[2][5];
        for (int i = 0; i < 2; i++) for (int k = 0; k < 5; k++) corners[i][k] = Mth.lerp(t, a[i][k], b[i][k]);
        return corners;
    }

    private void quad(float[][] a, float[][] b, Direction side, Matrix4f piece, float strain) {
        Vector3f normal = piece.transformDirection(side.getStepX(), 0.0F, side.getStepZ(), new Vector3f()).normalize();
        into.add(new TornMesh.Quad(GoreFaces.wound(new float[][] {a[0], a[1], b[1], b[0]}, normal), normal, colour(strain)));
    }

    /** The skin's own colour, redder (or only darker) the more it is stretched. */
    private int colour(float strain) {
        int red = Math.round(255.0F * (1.0F - 0.08F * strain));
        int rest = Math.round(255.0F * (1.0F - (raw ? 0.45F : 0.15F) * strain));
        return 0xFF000000 | red << 16 | rest << 8 | rest;
    }

    /** A number between -1 and 1 for {@code seed} and {@code i}, always the same. */
    private static float noise(int seed, int i) {
        int h = seed * 0x27D4EB2D + i * 0x165667B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 32767.5F - 1.0F;
    }
}
