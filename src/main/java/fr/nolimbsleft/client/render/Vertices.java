package fr.nolimbsleft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Writing an entity vertex, and turning a normal by a pose, as each version spells it. */
public final class Vertices {

    private Vertices() {}

    /** One vertex of an entity render type: position, colour ({@code argb}), texture, overlay, light, normal. */
    public static void put(VertexConsumer buffer, float x, float y, float z, int argb, float u, float v, int overlay, int light,
                           float normalX, float normalY, float normalZ) {
        //? if >=1.21 {
        buffer.addVertex(x, y, z, argb, u, v, overlay, light, normalX, normalY, normalZ);
        //?} else {
        /*buffer.vertex(x, y, z, (argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F,
                (argb >>> 24) / 255.0F, u, v, overlay, light, normalX, normalY, normalZ);
        *///?}
    }

    /** {@code normal} turned by {@code pose}, into {@code dest}. */
    public static Vector3f normal(PoseStack.Pose pose, Vector3fc normal, Vector3f dest) {
        return normal(pose, normal.x(), normal.y(), normal.z(), dest);
    }

    /** The normal ({@code x}, {@code y}, {@code z}) turned by {@code pose}, into {@code dest}. */
    public static Vector3f normal(PoseStack.Pose pose, float x, float y, float z, Vector3f dest) {
        //? if >=1.21 {
        return pose.transformNormal(x, y, z, dest);
        //?} else {
        /*return pose.normal().transform(x, y, z, dest);
        *///?}
    }
}
