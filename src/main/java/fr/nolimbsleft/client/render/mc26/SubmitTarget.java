package fr.nolimbsleft.client.render.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.render.DrawTarget;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * The mod's drawing since 26.1: each batch is submitted to the frame's {@link SubmitNodeCollector} as
 * custom geometry, with the pose stack's top as it is now, and emitted when the frame is drawn. Twin of
 * {@code mc1.BufferTarget} and {@code mc1.WorldTarget}.
 */
public record SubmitTarget(SubmitNodeCollector collector) implements DrawTarget {

    @Override
    public void draw(PoseStack poseStack, RenderType type, Geometry geometry) {
        collector.submitCustomGeometry(poseStack, type, geometry::emit);
    }
}
