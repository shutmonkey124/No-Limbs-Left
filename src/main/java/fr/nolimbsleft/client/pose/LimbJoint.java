package fr.nolimbsleft.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.render.ModelFace;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.client.render.Vertices;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

//? if >=26.1 {
/*import fr.nolimbsleft.client.render.mc26.ModelGeometry;
*///?} else {
import fr.nolimbsleft.client.render.mc1.ModelGeometry;
//?}

/**
 * A model part drawn bent at its {@link Fold}, from its own boxes: a limb at its elbow or knee, a torso at
 * its waist, with their outer layers ({@link BentBody} for a body, each generation's {@code BentLimbs} for
 * a player's posed limbs). Each face of each box is cut at the joint, texture included, so the skin of
 * each segment is the matching piece of the vanilla part's; only the faces' edges at the joint lean.
 */
public final class LimbJoint {

    private LimbJoint() {}

    /**
     * Draws a limb part and its children (the outer layer), in the part's own space where the joint is at
     * {@code jointY}, bent by {@code bend} (radians), all below the pivot {@code lengthScale} times as long
     * (texture stretched with it).
     */
    public static void drawPart(ModelPart part, float jointY, float bend, float lengthScale, PoseStack poseStack, VertexConsumer buffer,
                                int light, int overlay, int color) {
        drawPart(part, Fold.hinge(jointY, bend, lengthScale), poseStack, buffer, light, overlay, color);
    }

    /** Draws {@code part} and its children, straight. */
    public static void drawPart(ModelPart part, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        drawPart(part, null, poseStack, buffer, light, overlay, color);
    }

    /** Draws {@code part} and its children, folded at {@code fold} (in the part's own space); null: straight. */
    static void drawPart(ModelPart part, @Nullable Fold fold, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        if (!part.visible) return;
        poseStack.pushPose();
        part.translateAndRotate(poseStack);
        if (!part.skipDraw) {
            PoseStack.Pose pose = poseStack.last();
            Fold.Sink sink = (corners, normal) -> quad(corners, normal, pose, buffer, light, overlay, color);
            for (ModelPart.Cube cube : ModelGeometry.cubes(part)) {
                Iterable<ModelFace> faces = ModelGeometry.faces(cube);
                Fold.Seam seam = fold == null ? null : seam(fold, faces);
                for (ModelFace face : faces) {
                    if (fold == null) sink.quad(face.corners(), new Vector3f(face.normal()));
                    else fold.cut(face.corners(), face.normal(), seam, sink);
                }
            }
        }
        for (ModelPart child : ModelGeometry.children(part).values()) {
            if (fold == null || isLayer(child)) {
                drawPart(child, fold, poseStack, buffer, light, overlay, color);
                continue;
            }
            // Something hung on the part (a cape): stiff, it goes with the side it hangs from.
            poseStack.pushPose();
            turnAt(fold, child.y, poseStack);
            drawPart(child, null, poseStack, buffer, light, overlay, color);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** Whether {@code child} is drawn exactly around its parent (a sleeve, a jacket). */
    private static boolean isLayer(ModelPart child) {
        return child.x == 0.0F && child.y == 0.0F && child.z == 0.0F && child.xRot == 0.0F && child.yRot == 0.0F && child.zRot == 0.0F;
    }

    private static Fold.Seam seam(Fold fold, Iterable<ModelFace> faces) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        Vector3f at = new Vector3f();
        for (ModelFace face : faces) {
            for (float[] corner : face.corners()) {
                at.set(corner[0], corner[1], corner[2]);
                min.min(at);
                max.max(at);
            }
        }
        return fold.seam(min.x, min.y, min.z, max.x, max.y, max.z);
    }

    /** Turns {@code poseStack}, in the space of a part folded at {@code fold}, with what hangs from it at height {@code y} (model pixels). */
    public static void turnAt(Fold fold, float y, PoseStack poseStack) {
        Vector3fc joint = fold.joint();
        poseStack.translate(joint.x() / 16.0F, joint.y() / 16.0F, joint.z() / 16.0F);
        Poses.rotate(poseStack, fold.turnAt(y));
        poseStack.translate(-joint.x() / 16.0F, -joint.y() / 16.0F, -joint.z() / 16.0F);
    }

    /**
     * Moves {@code poseStack}, at the hand of {@code arm} as vanilla holds an item there, to the end of its
     * forearm bent by {@code bend} and {@code lengthScale} times as long: the item follows the forearm.
     */
    public static void toForearm(Limb arm, float bend, float lengthScale, PoseStack poseStack) {
        if (bend == 0 && lengthScale == 1.0F) return;
        // The hand at the end of the forearm: the joint moved down the longer upper arm, the forearm longer too.
        poseStack.translate(0, arm.jointY() * lengthScale / 16.0F, 0);
        Poses.rotate(poseStack, new Quaternionf().rotationX(bend));
        poseStack.translate(0, (-arm.jointY() + (lengthScale - 1.0F) * (arm.endY() - arm.jointY())) / 16.0F, 0);
    }

    private static void quad(float[][] corners, Vector3f normal, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        Matrix4f matrix = pose.pose();
        Vector3f n = Vertices.normal(pose, normal, new Vector3f());
        Vector3f position = new Vector3f();
        for (float[] corner : corners) {
            matrix.transformPosition(corner[0] / 16.0F, corner[1] / 16.0F, corner[2] / 16.0F, position);
            Vertices.put(buffer, position.x, position.y, position.z, color, corner[3], corner[4], overlay, light, n.x, n.y, n.z);
        }
    }
}
