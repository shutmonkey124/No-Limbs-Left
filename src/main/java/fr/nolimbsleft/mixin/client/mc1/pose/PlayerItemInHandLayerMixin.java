package fr.nolimbsleft.mixin.client.mc1.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): the same as {@link ItemInHandLayerMixin} for a player's own layer,
 * which draws a spyglass at the eye without its parent's method.
 */
@Mixin(PlayerItemInHandLayer.class)
public abstract class PlayerItemInHandLayerMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$hiddenItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack,
                                       MultiBufferSource buffers, int light, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null && frame.hidesItem(arm)) ci.cancel();
    }
}
