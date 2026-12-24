package fr.nolimbsleft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;

/**
 * Where the mod's geometry goes, written once for both generations: since 26.1 the frame's
 * {@code SubmitNodeCollector} ({@code mc26.SubmitTarget}), which draws it later; before, a
 * {@code MultiBufferSource}, an entity's ({@code mc1.BufferTarget}) or the mod's own after the entities
 * ({@code mc1.WorldTarget}), which draw it now.
 */
@FunctionalInterface
public interface DrawTarget {

    /** Draws what {@code geometry} emits with {@code type}, placed by {@code poseStack} as it is now. */
    void draw(PoseStack poseStack, RenderType type, Geometry geometry);

    /** A batch of vertices, emitted in {@code pose} (the pose stack's top when it was drawn). */
    @FunctionalInterface
    interface Geometry {
        void emit(PoseStack.Pose pose, VertexConsumer buffer);
    }
}
