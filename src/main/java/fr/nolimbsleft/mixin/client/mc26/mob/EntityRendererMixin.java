package fr.nolimbsleft.mixin.client.mc26.mob;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.mob.mc26.MobModels;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (26.x): once a mob's render state is wholly extracted (its renderer's own
 * fields too, which a subclass fills after its parent's), before vanilla finishes it (shadow, leash):
 * its limbs and its grab ({@link MobModels#extract}). A player's are taken by {@code pose.AvatarRendererMixin}.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @WrapOperation(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;finalizeRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)V"))
    private void nolimbsleft$mobLimbs(EntityRenderer<?, ?> renderer, Entity entity, EntityRenderState state, Operation<Void> original,
                                     @Local(argsOnly = true) float partialTick) {
        if (entity instanceof LivingEntity living && state instanceof LivingEntityRenderState livingState && !(state instanceof AvatarRenderState)) {
            MobModels.extract(living, livingState, partialTick);
        }
        original.call(renderer, entity, state);
    }
}
