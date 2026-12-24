package fr.nolimbsleft.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.world.entity.animal.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Client side, every loader (1.x): an iron golem sways as it walks, turned after everything the mod turns it by: not with someone on its
 * back, whose hands are where the mod alone leans it, nor on its torso, without legs. Twin of {@code mc26.mob.IronGolemRendererMixin}.
 */
@Mixin(IronGolemRenderer.class)
public abstract class IronGolemRendererMixin {

    //? if >=1.20.5 {
    @ModifyArg(method = "setupRotations(Lnet/minecraft/world/entity/animal/IronGolem;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
    //?} else {
    /*@ModifyArg(method = "setupRotations(Lnet/minecraft/world/entity/animal/IronGolem;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
    *///?}
            at = @At(value = "INVOKE", target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;"))
    private float nolimbsleft$steady(float sway, @Local(argsOnly = true) IronGolem golem) {
        EntityFrame frame = EntityFrame.of(golem);
        return frame == null ? sway : sway * GrabPose.sway(frame);
    }
}
