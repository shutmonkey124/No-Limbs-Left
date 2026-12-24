package fr.nolimbsleft.mixin.client.mc26.mob;

import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Client side, every loader (26.x): an iron golem sways as it walks, turned after everything the mod turns it by: not with someone on its
 * back, whose hands are where the mod alone leans it, nor on its torso, without legs. Twin of {@code mc1.mob.IronGolemRendererMixin}.
 */
@Mixin(IronGolemRenderer.class)
public abstract class IronGolemRendererMixin {

    @ModifyArg(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/IronGolemRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V"), index = 1)
    private float nolimbsleft$steady(float sway, @Local(argsOnly = true) IronGolemRenderState state) {
        return sway * GrabPose.sway(state);
    }
}
