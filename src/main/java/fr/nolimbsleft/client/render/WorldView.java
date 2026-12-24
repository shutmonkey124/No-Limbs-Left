package fr.nolimbsleft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jetbrains.annotations.Nullable;

/**
 * Where the camera's rotation is when the mod draws in the world after the entities, before 26.1. Since
 * 1.20.5 it is already in RenderSystem's model-view: camera-relative world coordinates are drawn as they
 * are. Before, it is only in the level's PoseStack, which vanilla bakes into each entity's vertices: the
 * mod's vertices (and normals, for the lighting) must get it too.
 */
public final class WorldView {

    private WorldView() {}

    /** A PoseStack that starts at the camera's rotation, from the level's {@code levelPose} (only read before 1.20.5). */
    public static PoseStack newPoseStack(@Nullable PoseStack levelPose) {
        PoseStack stack = new PoseStack();
        //? if <1.20.5 {
        /*if (levelPose != null) {
            stack.last().pose().set(levelPose.last().pose());
            stack.last().normal().set(levelPose.last().normal());
        }
        *///?}
        return stack;
    }
}
