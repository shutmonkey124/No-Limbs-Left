package fr.nolimbsleft.client.gore;

import net.minecraft.core.Direction;

/**
 * Where the faces of one of a body's boxes are in its texture (a player's skin, a mob's texture), for the
 * gore meshes cut out of that box ({@link TornMesh}, {@link SpineMesh}): a player's laid out as vanilla
 * lays out a box ({@link GoreFaces.SkinBox}), a mob's read from its model ({@link CubeSkin}). Model
 * pixels, y down; texels.
 */
public interface SkinMap {

    float minX();

    float minY();

    float minZ();

    float maxX();

    float maxY();

    float maxZ();

    /** The texture's size in texels. */
    float textureWidth();

    float textureHeight();

    /** Texels of the point x, y, z of the face looking {@code direction}. */
    float[] uv(Direction direction, float x, float y, float z);

    /** The height at which the sides go from one place of the texture to another (a sleeve's texels, then a hand's); NaN: they do not. */
    default float seam() {
        return Float.NaN;
    }

    /** The same as {@link #uv(Direction, float, float, float)}, for a face that lies on {@code within}'s side of the {@link #seam}. */
    default float[] uv(Direction direction, float x, float y, float z, float within) {
        return uv(direction, x, y, z);
    }
}
