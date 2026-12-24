package fr.nolimbsleft.client.render.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.render.ComposedCube;
import fr.nolimbsleft.client.render.ModelFace;
import fr.nolimbsleft.mixin.client.ModelPartAccessor;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A model part's boxes and their faces ({@link ModelFace}), read once per box. Before 26.1 a box's
 * polygons and corners are classes private to {@code ModelPart}'s package (and Forge's build applies no
 * access transformer to the game it compiles against): the box draws itself once, at rest, into a
 * consumer that keeps what it is given (blocks there, as the box divides by 16: multiplied back, exact).
 * Twin of {@code mc26.ModelGeometry}, same API.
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
        Recorder recorder = new Recorder();
        //? if >=1.21 {
        cube.compile(new PoseStack().last(), recorder, 0, 0, -1);
        //?} else {
        /*cube.compile(new PoseStack().last(), recorder, 0, 0, 1.0F, 1.0F, 1.0F, 1.0F);
        *///?}
        return recorder.faces;
    }

    /** Keeps each corner a box draws, four to a face. */
    private static final class Recorder implements VertexConsumer {

        /** Corners a face: every box face is a quad. */
        private static final int CORNERS = 4;

        private final List<ModelFace> faces = new ArrayList<>();
        private float[][] corners = new float[CORNERS][];
        private int count;

        private void corner(float x, float y, float z, float u, float v, float normalX, float normalY, float normalZ) {
            corners[count++] = new float[] {x * 16.0F, y * 16.0F, z * 16.0F, u, v};
            if (count < CORNERS) return;
            faces.add(new ModelFace(corners, new Vector3f(normalX, normalY, normalZ)));
            corners = new float[CORNERS][];
            count = 0;
        }

        //? if >=1.21 {
        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY,
                              float normalZ) {
            corner(x, y, z, u, v, normalX, normalY, normalZ);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
        //?} else {
        /*@Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay, int light,
                           float normalX, float normalY, float normalZ) {
            corner(x, y, z, u, v, normalX, normalY, normalZ);
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
        *///?}
    }
}
