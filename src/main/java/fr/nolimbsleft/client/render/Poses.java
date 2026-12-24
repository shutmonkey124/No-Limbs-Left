package fr.nolimbsleft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Quaternionfc;

//? if <26.1 {
import org.joml.Quaternionf;
//?}

/**
 * Turning a pose stack, as each generation spells it ({@code mulPose} before 26.1, {@code rotate} since).
 * Not a Stonecutter replacement: {@code rotate} is also JOML's, on vectors and quaternions.
 */
public final class Poses {

    private Poses() {}

    public static void rotate(PoseStack poseStack, Quaternionfc rotation) {
        //? if >=26.1 {
        /*poseStack.rotate(rotation);
        *///?} else {
        poseStack.mulPose(new Quaternionf(rotation));
        //?}
    }

    public static void rotateDegrees(PoseStack poseStack, Axis axis, float degrees) {
        //? if >=26.1 {
        /*poseStack.rotateDegrees(axis, degrees);
        *///?} else {
        poseStack.mulPose(axis.rotationDegrees(degrees));
        //?}
    }
}
