package fr.nolimbsleft.client.render.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.render.DrawTarget;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * Drawing into an entity's {@link MultiBufferSource} before 26.1 (stumps, severed limbs): each batch is
 * emitted at once, in the pose stack's top. Twin of {@code mc26.SubmitTarget}.
 */
public record BufferTarget(MultiBufferSource buffers) implements DrawTarget {

    @Override
    public void draw(PoseStack poseStack, RenderType type, Geometry geometry) {
        geometry.emit(poseStack.last(), buffers.getBuffer(type));
    }
}
