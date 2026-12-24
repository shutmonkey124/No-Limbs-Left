package fr.nolimbsleft.client.render.mc26;

import fr.nolimbsleft.client.render.ComposedCube;
import fr.nolimbsleft.client.render.ModelFace;
import fr.nolimbsleft.mixin.client.ModelPartAccessor;
import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A model part's boxes and their faces ({@link ModelFace}, read once per box from its polygons, which 26.x
 * keeps as public records). Twin of {@code mc1.ModelGeometry}, same API.
 */
public final class ModelGeometry {

    private static final Map<ModelPart.Cube, List<ModelFace>> FACES = new WeakHashMap<>();

    private ModelGeometry() {}

    public static List<ModelPart.Cube> cubes(ModelPart part) {
        return ((ModelPartAccessor) (Object) part).nolimbsleft$cubes();
    }

    public static Map<String, ModelPart> children(ModelPart part) {
        return ((ModelPartAccessor) (Object) part).nolimbsleft$children();
    }

    /** {@code cube}'s faces, in the order it draws them. */
    public static List<ModelFace> faces(ModelPart.Cube cube) {
        return cube instanceof ComposedCube composed ? composed.faces() : FACES.computeIfAbsent(cube, ModelGeometry::read);
    }

    private static List<ModelFace> read(ModelPart.Cube cube) {
        List<ModelFace> faces = new ArrayList<>(cube.polygons.length);
        for (ModelPart.Polygon polygon : cube.polygons) {
            ModelPart.Vertex[] vertices = polygon.vertices();
            float[][] corners = new float[vertices.length][];
            for (int i = 0; i < vertices.length; i++) {
                ModelPart.Vertex v = vertices[i];
                corners[i] = new float[] {v.x(), v.y(), v.z(), v.u(), v.v()};
            }
            faces.add(new ModelFace(corners, polygon.normal()));
        }
        return faces;
    }
}
