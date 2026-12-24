package fr.nolimbsleft.client.render.mc1;

//? if >=1.21 {
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
//?} else {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
*///?}
import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.render.DrawTarget;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The mod's world drawing before 26.1 (heads, spines, blood, after the entities): into its own immediate
 * buffers, drawn by {@link #flush}. Twin of {@code mc26.SubmitTarget}.
 */
public final class WorldTarget implements DrawTarget {

    //? if >=1.21 {
    private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 20));
    //?} else {
    /*private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(new BufferBuilder(1 << 20));
    *///?}

    @Override
    public void draw(PoseStack poseStack, RenderType type, Geometry geometry) {
        geometry.emit(poseStack.last(), buffers.getBuffer(type));
    }

    /** Draws everything requested since the last flush. */
    public void flush() {
        buffers.endBatch();
    }
}
