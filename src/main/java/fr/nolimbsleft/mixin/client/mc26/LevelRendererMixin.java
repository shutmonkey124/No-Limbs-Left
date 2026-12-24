package fr.nolimbsleft.mixin.client.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.ClientEvents;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): the world's entities have been submitted, the mod submits what it
 * draws in the world right after them, to the same collector. Where the loaders' {@code AFTER_ENTITIES}
 * stage stood before 26.1.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void nolimbsleft$entitiesDone(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector output, CallbackInfo ci) {
        ClientEvents.onWorldEntitiesSubmitted(output, poseStack);
    }
}
