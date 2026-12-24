package fr.nolimbsleft.mixin.client.mc26.body;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Client side, every loader (26.x): extracts again what an entity's render state takes from its place
 * (its shadow), once the first-person body has been moved under the camera.
 */
@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {

    @Invoker("finalizeRenderState")
    void nolimbsleft$finalizeRenderState(Entity entity, EntityRenderState state);
}
