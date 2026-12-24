package fr.nolimbsleft.client.render;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

import java.util.EnumSet;
import java.util.List;

/**
 * A model box whose texels come from several places of its texture, which vanilla's box cannot say: its faces are given one by
 * one, and a side may be made of several, one under another. Known by its {@link ModelFace}s (each generation's
 * {@code ModelGeometry}), which the mod draws and cuts; the game never draws it.
 */
public final class ComposedCube extends ModelPart.Cube {

    private final List<ModelFace> faces;

    /** The box from ({@code minX}, {@code minY}, {@code minZ}), as big as given (model pixels), that {@code faces} close. */
    public ComposedCube(float minX, float minY, float minZ, float width, float height, float depth, List<ModelFace> faces) {
        super(0, 0, minX, minY, minZ, width, height, depth, 0.0F, 0.0F, 0.0F, false, 64.0F, 64.0F, EnumSet.allOf(Direction.class));
        this.faces = List.copyOf(faces);
    }

    public List<ModelFace> faces() {
        return faces;
    }
}
