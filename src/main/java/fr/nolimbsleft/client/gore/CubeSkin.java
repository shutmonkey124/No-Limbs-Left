package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.render.ComposedCube;
import fr.nolimbsleft.client.render.ModelFace;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

//? if >=26.1 {
/*import fr.nolimbsleft.client.render.mc26.ModelGeometry;
*///?} else {
import fr.nolimbsleft.client.render.mc1.ModelGeometry;
//?}

/**
 * Where a model's box is in its texture, read from the box itself: each face's corners carry
 * their texture coordinates, which a point anywhere on the face is interpolated from. So it holds for any
 * texture size, mirrored boxes, boxes grown past their texels (an outer layer)
 * and boxes whose sides are made of two faces, one under the other ({@link ComposedCube}). The texture's size,
 * which a box does not keep, is the power of two its faces' texel density gives. Built by
 * {@link ModelShapes}.
 */
final class CubeSkin implements SkinMap {

    /** Where a corner's texture coordinates are ({@link ModelFace}). */
    private static final int U = 3;
    private static final int V = 4;

    private final float minX;
    private final float minY;
    private final float minZ;
    private final float maxX;
    private final float maxY;
    private final float maxZ;
    private final float textureWidth;
    private final float textureHeight;
    /** Per face ({@link Direction#ordinal}): u then v, each as texels at the origin and per pixel along x, y and z; null if the box has no such face. */
    private final float[][] faces = new float[6][];
    /** The same of what lies under the {@link #seam}, for the sides made of two faces. */
    private final float[][] lowerFaces = new float[6][];
    private float seam = Float.NaN;

    private CubeSkin(ModelPart.Cube cube) {
        minX = cube.minX;
        minY = cube.minY;
        minZ = cube.minZ;
        maxX = cube.maxX;
        maxY = cube.maxY;
        maxZ = cube.maxZ;
        textureWidth = textureSize(cube, 0);
        textureHeight = textureSize(cube, 1);
        for (ModelFace face : ModelGeometry.faces(cube)) {
            Direction direction = facing(face.corners());
            if (direction == null) continue;
            float[] texels = gradients(face.corners());
            float top = top(face.corners());
            if (direction.getAxis() != Direction.Axis.Y && top > minY + 0.5F) {
                lowerFaces[direction.ordinal()] = texels;
                seam = top;
            } else {
                faces[direction.ordinal()] = texels;
            }
        }
    }

    private static float top(float[][] corners) {
        float top = Float.MAX_VALUE;
        for (float[] corner : corners) top = Math.min(top, corner[1]);
        return top;
    }

    static CubeSkin of(ModelPart.Cube cube) {
        return new CubeSkin(cube);
    }

    /**
     * Which face of the box the corners {@code v} ({@link ModelFace}) are, by the plane they lie in (y down:
     * {@code DOWN} is at the box's least y, as vanilla's box names them).
     */
    private Direction facing(float[][] v) {
        if (v.length < 3) return null;
        if (same(v, 0)) return Math.abs(v[0][0] - minX) < Math.abs(v[0][0] - maxX) ? Direction.WEST : Direction.EAST;
        if (same(v, 1)) return Math.abs(v[0][1] - minY) < Math.abs(v[0][1] - maxY) ? Direction.DOWN : Direction.UP;
        if (same(v, 2)) return Math.abs(v[0][2] - minZ) < Math.abs(v[0][2] - maxZ) ? Direction.NORTH : Direction.SOUTH;
        return null;
    }

    private static boolean same(float[][] corners, int axis) {
        for (float[] corner : corners) if (Math.abs(corner[axis] - corners[0][axis]) > 1.0E-4F) return false;
        return true;
    }

    /** The face's texels as affine functions of x, y, z: from its first corner along its two edges. */
    private float[] gradients(float[][] v) {
        float[] result = new float[8];
        float[] gradientU = new float[3];
        float[] gradientV = new float[3];
        for (float[] other : new float[][] {v[1], v[v.length - 1]}) {
            for (int axis = 0; axis < 3; axis++) {
                float along = other[axis] - v[0][axis];
                if (Math.abs(along) < 1.0E-5F) continue;
                gradientU[axis] = (other[U] - v[0][U]) * textureWidth / along;
                gradientV[axis] = (other[V] - v[0][V]) * textureHeight / along;
            }
        }
        result[0] = v[0][U] * textureWidth - gradientU[0] * v[0][0] - gradientU[1] * v[0][1] - gradientU[2] * v[0][2];
        result[4] = v[0][V] * textureHeight - gradientV[0] * v[0][0] - gradientV[1] * v[0][1] - gradientV[2] * v[0][2];
        System.arraycopy(gradientU, 0, result, 1, 3);
        System.arraycopy(gradientV, 0, result, 5, 3);
        return result;
    }

    /**
     * The texture's width ({@code uv} 0) or height (1), in texels: the longest edge's extent in pixels
     * over its extent in texture coordinates, a texel a pixel, rounded to a power of two (a grown box's
     * faces are a little bigger than their texels, the least so on its longest edge).
     */
    private static float textureSize(ModelPart.Cube cube, int uv) {
        float longest = 0.0F;
        float size = 64.0F;
        for (ModelFace face : ModelGeometry.faces(cube)) {
            float[][] v = face.corners();
            for (int i = 0; i < v.length; i++) {
                float[] a = v[i];
                float[] b = v[(i + 1) % v.length];
                float texture = Math.abs(b[U + uv] - a[U + uv]);
                if (texture <= longest) continue;
                longest = texture;
                size = (float) Math.sqrt(square(b[0] - a[0]) + square(b[1] - a[1]) + square(b[2] - a[2])) / texture;
            }
        }
        if (size < 1.0F) return 64.0F;
        return (float) Math.pow(2.0, Math.round(Math.log(size) / Math.log(2.0)));
    }

    private static float square(float value) {
        return value * value;
    }

    @Override
    public float[] uv(Direction direction, float x, float y, float z) {
        return uv(direction, x, y, z, y);
    }

    @Override
    public float seam() {
        return seam;
    }

    @Override
    public float[] uv(Direction direction, float x, float y, float z, float within) {
        float[] face = within > seam ? lowerFaces[direction.ordinal()] : null;
        if (face == null) face = faces[direction.ordinal()];
        if (face == null) face = firstFace();
        return new float[] {face[0] + face[1] * x + face[2] * y + face[3] * z, face[4] + face[5] * x + face[6] * y + face[7] * z};
    }

    /** A box without the face asked for (a flat one) shows another's texels. */
    private float[] firstFace() {
        for (float[] face : faces) if (face != null) return face;
        return new float[8];
    }

    @Override
    public float minX() {
        return minX;
    }

    @Override
    public float minY() {
        return minY;
    }

    @Override
    public float minZ() {
        return minZ;
    }

    @Override
    public float maxX() {
        return maxX;
    }

    @Override
    public float maxY() {
        return maxY;
    }

    @Override
    public float maxZ() {
        return maxZ;
    }

    @Override
    public float textureWidth() {
        return textureWidth;
    }

    @Override
    public float textureHeight() {
        return textureHeight;
    }
}
