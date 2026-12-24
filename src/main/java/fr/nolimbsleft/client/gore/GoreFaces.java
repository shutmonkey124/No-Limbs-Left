package fr.nolimbsleft.client.gore;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The faces of the boxes the gore meshes are made of ({@link TornMesh}, {@link SpineMesh}): their
 * corners in the order of vanilla's {@code ModelPart.Cube}, and their texture coordinates, on the
 * body's texture ({@link SkinMap}) or on a patch of a {@link GoreMaterial}. Model
 * pixels, y down; texture coordinates from 0 to 1.
 */
final class GoreFaces {

    private static final float SKIN_TEXTURE_SIZE = 64.0F;

    private GoreFaces() {}

    /** The texture coordinates on the player's skin of a box, as vanilla's box lays them out. */
    record SkinBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
                   float u, float v, float width, float height, float depth) implements SkinMap {

        @Override
        public float textureWidth() {
            return SKIN_TEXTURE_SIZE;
        }

        @Override
        public float textureHeight() {
            return SKIN_TEXTURE_SIZE;
        }

        @Override
        public float[] uv(Direction direction, float x, float y, float z) {
            float fx = (x - minX) / (maxX - minX);
            float fy = (y - minY) / (maxY - minY);
            float fz = (z - minZ) / (maxZ - minZ);
            float u1 = u + depth;
            float u2 = u1 + width;
            float v1 = v + depth;
            return switch (direction) {
                case DOWN -> new float[] {u1 + fx * width, v1 - fz * depth};
                case UP -> new float[] {u2 + fx * width, v1 - fz * depth};
                case WEST -> new float[] {u1 - fz * depth, v1 + fy * height};
                case NORTH -> new float[] {u1 + fx * width, v1 + fy * height};
                case EAST -> new float[] {u2 + fz * depth, v1 + fy * height};
                case SOUTH -> new float[] {u2 + depth + width - fx * width, v1 + fy * height};
            };
        }
    }

    /** The four corners of a box's face looking {@code direction}: {x, y, z, u, v}, u and v left to fill. */
    static float[][] corners(Direction direction, float xa, float xb, float ya, float yb, float za, float zb) {
        float[][] positions = switch (direction) {
            case DOWN -> new float[][] {{xb, ya, zb}, {xa, ya, zb}, {xa, ya, za}, {xb, ya, za}};
            case UP -> new float[][] {{xb, yb, za}, {xa, yb, za}, {xa, yb, zb}, {xb, yb, zb}};
            case WEST -> new float[][] {{xa, ya, za}, {xa, ya, zb}, {xa, yb, zb}, {xa, yb, za}};
            case NORTH -> new float[][] {{xb, ya, za}, {xa, ya, za}, {xa, yb, za}, {xb, yb, za}};
            case EAST -> new float[][] {{xb, ya, zb}, {xb, ya, za}, {xb, yb, za}, {xb, yb, zb}};
            case SOUTH -> new float[][] {{xa, ya, zb}, {xb, ya, zb}, {xb, yb, zb}, {xa, yb, zb}};
        };
        float[][] corners = new float[4][];
        for (int i = 0; i < 4; i++) corners[i] = new float[] {positions[i][0], positions[i][1], positions[i][2], 0, 0};
        return corners;
    }

    /**
     * The skin's texels at each corner, seen from {@code direction}; at height {@code y} if it is a number (a texel row).
     *
     * <p>A face seen from another side than its own (the neck's sides, in the chin's texels) shows one
     * row or column of texels: when that falls on the line between two, each pixel would pick either and
     * the face would flicker in stripes. It is moved half a texel towards the middle of the box's face.
     */
    static void skinUv(float[][] corners, SkinMap box, Direction direction, float y) {
        float[][] texels = new float[corners.length][];
        float within = 0.0F;
        for (float[] corner : corners) within += (Float.isNaN(y) ? corner[1] : y) / corners.length;
        for (int i = 0; i < corners.length; i++) {
            float[] corner = corners[i];
            texels[i] = box.uv(direction, corner[0], Float.isNaN(y) ? corner[1] : y, corner[2], within);
        }
        float[] middle = box.uv(direction, (box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2, within);
        for (int axis = 0; axis < 2; axis++) {
            float value = texels[0][axis];
            boolean single = true;
            for (float[] texel : texels) single &= Math.abs(texel[axis] - value) < 1.0E-4F;
            if (!single || Math.abs(value - Math.round(value)) > 1.0E-4F) continue;
            float nudge = Math.signum(middle[axis] - value) * 0.5F;
            for (float[] texel : texels) texel[axis] = Math.round(value) + nudge;
        }
        for (int i = 0; i < corners.length; i++) {
            corners[i][3] = texels[i][0] / box.textureWidth();
            corners[i][4] = texels[i][1] / box.textureHeight();
        }
    }

    /** A random patch of the material's tile at the gore texture's density (the whole tile for the marrow). */
    static void goreUv(float[][] corners, Direction direction, GoreMaterial material, RandomSource random) {
        int s = direction.getAxis() == Direction.Axis.X ? 2 : 0;
        int t = direction.getAxis() == Direction.Axis.Y ? 2 : 1;
        float sMin = Float.MAX_VALUE;
        float sMax = -Float.MAX_VALUE;
        float tMin = Float.MAX_VALUE;
        float tMax = -Float.MAX_VALUE;
        for (float[] corner : corners) {
            sMin = Math.min(sMin, corner[s]);
            sMax = Math.max(sMax, corner[s]);
            tMin = Math.min(tMin, corner[t]);
            tMax = Math.max(tMax, corner[t]);
        }
        float texelsS = Math.max((sMax - sMin) * GoreTuning.GORE_TEXELS_PER_PIXEL, 1.0E-3F);
        float texelsT = Math.max((tMax - tMin) * GoreTuning.GORE_TEXELS_PER_PIXEL, 1.0E-3F);
        boolean whole = material == GoreMaterial.MARROW;
        float scaleS = whole ? material.width() / texelsS : Math.min(1.0F, material.width() / texelsS);
        float scaleT = whole ? material.height() / texelsT : Math.min(1.0F, material.height() / texelsT);
        float offsetS = random.nextFloat() * (material.width() - texelsS * scaleS);
        float offsetT = random.nextFloat() * (material.height() - texelsT * scaleT);
        for (float[] corner : corners) {
            float u = material.u() + offsetS + (corner[s] - sMin) * GoreTuning.GORE_TEXELS_PER_PIXEL * scaleS;
            float v = material.v() + offsetT + (corner[t] - tMin) * GoreTuning.GORE_TEXELS_PER_PIXEL * scaleT;
            corner[3] = u / GoreMaterial.TEXTURE_SIZE;
            corner[4] = v / GoreMaterial.TEXTURE_SIZE;
        }
    }

    /**
     * {@code corners} in the order a vanilla box's face looking {@code outwards} has them: since 26.x, the
     * two sides of a face are lit apart, told by that order.
     */
    static float[][] wound(float[][] corners, Vector3fc outwards) {
        float[] a = corners[0];
        float[] b = corners[1];
        float[] c = corners[2];
        Vector3f normal = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]).cross(c[0] - b[0], c[1] - b[1], c[2] - b[2]);
        if (normal.dot(outwards) >= 0.0F) return corners;
        return new float[][] {corners[3], corners[2], corners[1], corners[0]};
    }

    /** An opaque {@code rgb} darkened to {@code shade} (0 to 1). */
    static int tint(int rgb, float shade) {
        float s = Math.min(1.0F, Math.max(0.0F, shade));
        return 0xFF000000 | Math.round((rgb >> 16 & 0xFF) * s) << 16 | Math.round((rgb >> 8 & 0xFF) * s) << 8 | Math.round((rgb & 0xFF) * s);
    }

    /** 0 to 1 with no jump in speed at either end. */
    static float smooth(float t) {
        float x = Math.min(1.0F, Math.max(0.0F, t));
        return x * x * (3.0F - 2.0F * x);
    }

    /** An opaque grey (ARGB) of {@code shade} (0 to 1). */
    static int grey(float shade) {
        int grey = Math.round(Math.min(1.0F, Math.max(0.0F, shade)) * 255.0F);
        return 0xFF000000 | grey << 16 | grey << 8 | grey;
    }
}
