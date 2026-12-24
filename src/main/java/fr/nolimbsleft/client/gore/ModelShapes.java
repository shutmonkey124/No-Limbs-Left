package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.render.ModelFace;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

//? if >=26.1 {
/*import fr.nolimbsleft.client.render.mc26.ModelGeometry;
*///?} else {
import fr.nolimbsleft.client.render.mc1.ModelGeometry;
//?}

/**
 * A mob's {@link BodyShape}, read from its model: each limb's first box and where it is in the
 * texture ({@link CubeSkin}), the head's box, the torso's width, and the whole head as drawn (every box
 * of the head and its children: hat, nose, snout, ears), at rest. One per model (known by its head
 * part, its own), kept as long as the model (the renderers', remade when the resources reload).
 */
public final class ModelShapes {

    /** By the model's head part. */
    private static final Map<ModelPart, BodyShape> SHAPES = new WeakHashMap<>();
    /** Models that have no shape (a limb without a box): not read again. */
    private static final Map<ModelPart, Boolean> SHAPELESS = new WeakHashMap<>();

    private ModelShapes() {}

    /** The shape of the model whose torso is {@code body} and head and limbs {@code parts}; null if a part has no box to cut. */
    @Nullable
    public static BodyShape of(ModelPart body, Function<Limb, ModelPart> parts) {
        ModelPart head = parts.apply(Limb.HEAD);
        BodyShape shape = SHAPES.get(head);
        if (shape != null || SHAPELESS.containsKey(head)) return shape;
        shape = read(body, parts);
        if (shape == null) SHAPELESS.put(head, true);
        else SHAPES.put(head, shape);
        return shape;
    }

    @Nullable
    private static BodyShape read(ModelPart torso, Function<Limb, ModelPart> parts) {
        Map<Limb, BodyShape.LimbBox> limbs = new EnumMap<>(Limb.class);
        Map<Limb, Vector3fc> pivots = new EnumMap<>(Limb.class);
        for (Limb limb : Limb.values()) pivots.put(limb, pivot(parts.apply(limb)));
        for (Limb limb : Limb.LIMBS) {
            ModelPart.Cube cube = firstCube(parts.apply(limb));
            if (cube == null) return null;
            limbs.put(limb, new BodyShape.LimbBox(cube.minX, cube.maxX, cube.minZ, cube.maxZ, cube.minY, cube.maxY, CubeSkin.of(cube), null));
        }
        ModelPart headPart = parts.apply(Limb.HEAD);
        ModelPart.Cube head = firstCube(headPart);
        ModelPart.Cube body = firstCube(torso);
        if (head == null || body == null) return null;
        List<TornMesh.Quad> headModel = new ArrayList<>();
        addQuads(headPart, new Matrix4f(), headModel);
        return new BodyShape(limbs, CubeSkin.of(head), null, headModel, Math.max(Math.abs(body.minX), Math.abs(body.maxX)),
                Math.max(Math.abs(body.minZ), Math.abs(body.maxZ)), body.minY, BodyKind.FLESH, pivots);
    }

    /** Where {@code part} hangs at rest (model pixels). */
    public static Vector3f pivot(ModelPart part) {
        PartPose rest = part.getInitialPose();
        //? if >=26.1 {
        /*return new Vector3f(rest.x(), rest.y(), rest.z());
        *///?} else {
        return new Vector3f(rest.x, rest.y, rest.z);
        //?}
    }

    /** Every face of {@code part}'s boxes and its visible children's, in its own space (model pixels). */
    static List<TornMesh.Quad> quads(ModelPart part) {
        List<TornMesh.Quad> quads = new ArrayList<>();
        addQuads(part, new Matrix4f(), quads);
        return quads;
    }

    /** The same, turned by {@code matrix}. */
    static List<TornMesh.Quad> quads(ModelPart part, Matrix4f matrix) {
        List<TornMesh.Quad> quads = new ArrayList<>();
        addQuads(part, matrix, quads);
        return quads;
    }

    /** The box {@code part} is made of, without what is drawn over it; null if it has none. */
    @Nullable
    public static ModelPart.Cube firstCube(ModelPart part) {
        List<ModelPart.Cube> cubes = ModelGeometry.cubes(part);
        return cubes.isEmpty() ? null : cubes.get(0);
    }

    /** Every face of {@code part}'s boxes and its visible children's, placed by {@code matrix} (model pixels). */
    private static void addQuads(ModelPart part, Matrix4f matrix, List<TornMesh.Quad> into) {
        Matrix3f normals = new Matrix3f(matrix).invert().transpose();
        for (ModelPart.Cube cube : ModelGeometry.cubes(part)) {
            for (ModelFace face : ModelGeometry.faces(cube)) {
                float[][] vertices = face.corners();
                if (vertices.length != 4) continue;
                float[][] corners = new float[4][];
                for (int i = 0; i < 4; i++) {
                    float[] vertex = vertices[i];
                    Vector3f at = matrix.transformPosition(vertex[0], vertex[1], vertex[2], new Vector3f());
                    corners[i] = new float[] {at.x, at.y, at.z, vertex[3], vertex[4]};
                }
                Vector3f normal = normals.transform(new Vector3f(face.normal())).normalize();
                into.add(new TornMesh.Quad(corners, normal, 0xFFFFFFFF));
            }
        }
        for (ModelPart child : ModelGeometry.children(part).values()) {
            if (!child.visible || child.skipDraw) continue;
            Matrix4f placed = new Matrix4f(matrix).translate(child.x, child.y, child.z)
                    .rotateZYX(child.zRot, child.yRot, child.xRot)
                    .scale(child.xScale, child.yScale, child.zScale);
            addQuads(child, placed, into);
        }
    }
}
