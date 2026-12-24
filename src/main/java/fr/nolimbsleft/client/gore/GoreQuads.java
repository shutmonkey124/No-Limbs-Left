package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.pose.Fold;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Vertices;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;

/** Draws the quads of a {@link TornMesh}, in model pixels, as the pose stack places them. */
final class GoreQuads {

    /** No change to the quads' own colours. */
    static final int UNTINTED = -1;

    /** Drawn bigger than this (blocks a unit), it is not in the world but on a screen, seen from another place than the camera's. */
    static final float ON_SCREEN = 12.0F;

    /**
     * An elbow or a knee ({@link Fold}): the mesh, with its faces cut there already, bends at {@code fold}, cut
     * along {@code seam}; both null: it is straight.
     */
    record Bend(@Nullable Fold fold, @Nullable Fold.Seam seam) {

        static final Bend NONE = new Bend(null, null);

        /** The joint of a limb whose box is {@code box}, at {@code jointY} (not a number: it has none), bent by {@code angle} (radians, about x). */
        static Bend at(float jointY, float angle, BodyShape.LimbBox box) {
            if (angle == 0.0F || Float.isNaN(jointY)) return NONE;
            Fold fold = Fold.hinge(jointY, angle, 1.0F);
            return new Bend(fold, fold.seam(box.x0(), box.top(), box.z0(), box.x1(), box.bottom(), box.z1()));
        }
    }

    private GoreQuads() {}

    static void draw(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, int light, int overlay) {
        draw(target, poseStack, renderType, quads, Bend.NONE, UNTINTED, light, overlay);
    }

    /** The same, for quads that close a shape, wound outwards: those that face away from the camera are left out. */
    static void drawClosed(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, int light, int overlay) {
        drawClosed(target, poseStack, renderType, quads, Bend.NONE, UNTINTED, light, overlay);
    }

    static void drawClosed(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, Bend bend, int tint, int light,
                           int overlay) {
        if (quads.isEmpty()) return;
        target.draw(poseStack, renderType, (pose, buffer) -> emit(quads, bend, tint, eye(pose.pose()), pose, buffer, light, overlay));
    }

    /**
     * Where the camera is in the space {@code pose} places (model pixels): poses are relative to it in the
     * world; null on a screen (an inventory).
     */
    @Nullable
    static Vector3f eye(Matrix4f pose) {
        if (pose.getScale(new Vector3f()).x > ON_SCREEN) return null;
        return new Matrix4f(pose).invert().transformPosition(new Vector3f()).mul(16.0F);
    }

    /** Whether the face of {@code corners}, wound outwards, is seen from {@code eye}. */
    static boolean faces(float[][] corners, Vector3f eye) {
        float[] a = corners[0];
        float[] b = corners[1];
        float[] c = corners[2];
        float[] d = corners[3];
        float px = c[0] - a[0];
        float py = c[1] - a[1];
        float pz = c[2] - a[2];
        float qx = d[0] - b[0];
        float qy = d[1] - b[1];
        float qz = d[2] - b[2];
        return (py * qz - pz * qy) * (eye.x - a[0]) + (pz * qx - px * qz) * (eye.y - a[1]) + (px * qy - py * qx) * (eye.z - a[2]) > 0.0F;
    }

    /** The same, bent, its colours multiplied by {@code tint} (ARGB). */
    static void draw(DrawTarget target, PoseStack poseStack, RenderType renderType, List<TornMesh.Quad> quads, Bend bend, int tint, int light, int overlay) {
        if (quads.isEmpty()) return;
        target.draw(poseStack, renderType, (pose, buffer) -> emit(quads, bend, tint, null, pose, buffer, light, overlay));
    }

    /** Emits {@code quads} into {@code buffer}, their colours multiplied by {@code tint} (ARGB). */
    static void emit(List<TornMesh.Quad> quads, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int tint) {
        emit(quads, Bend.NONE, tint, null, pose, buffer, light, overlay);
    }

    /** {@code eye}: where they are seen from, those facing away left out; null: all are drawn. */
    private static void emit(List<TornMesh.Quad> quads, Bend bend, int tint, @Nullable Vector3f eye, PoseStack.Pose pose, VertexConsumer buffer,
                             int light, int overlay) {
        Vector3f turned = new Vector3f();
        Vector3f position = new Vector3f();
        for (TornMesh.Quad quad : quads) {
            int color = multiply(quad.color(), tint);
            if (bend.fold() == null) {
                emit(quad.corners(), quad.normal(), color, eye, pose, buffer, light, overlay, turned, position);
            } else {
                bend.fold().cut(quad.corners(), quad.normal(), bend.seam(), (corners, normal) -> emit(corners, normal, color, eye, pose, buffer, light, overlay, turned, position));
            }
        }
    }

    private static void emit(float[][] corners, Vector3fc faceNormal, int color, @Nullable Vector3f eye, PoseStack.Pose pose, VertexConsumer buffer,
                             int light, int overlay, Vector3f turned, Vector3f position) {
        if (eye != null && !faces(corners, eye)) return;
        Matrix4f matrix = pose.pose();
        Vector3f normal = Vertices.normal(pose, faceNormal, turned);
        for (float[] corner : corners) {
            matrix.transformPosition(corner[0] / 16.0F, corner[1] / 16.0F, corner[2] / 16.0F, position);
            Vertices.put(buffer, position.x, position.y, position.z, color, corner[3], corner[4], overlay, light, normal.x, normal.y, normal.z);
        }
    }

    /** {@code argb} multiplied by {@code tint} (ARGB), channel by channel. */
    static int multiply(int argb, int tint) {
        if (tint == UNTINTED) return argb;
        if (argb == UNTINTED) return tint;
        int color = 0;
        for (int shift = 0; shift < 32; shift += 8) color |= (argb >>> shift & 0xFF) * (tint >>> shift & 0xFF) / 255 << shift;
        return color;
    }
}
