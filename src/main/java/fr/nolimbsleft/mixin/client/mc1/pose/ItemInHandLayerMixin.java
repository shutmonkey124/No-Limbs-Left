package fr.nolimbsleft.mixin.client.mc1.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.pose.BodyBends;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): an item is not drawn in a hand whose arm is missing, or left to the
 * vanilla first-person hand ({@link EntityFrame#hidesItem}). In 26.x the render state's item is cleared instead.
 * See {@link PlayerItemInHandLayerMixin} for a player's own layer.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$hiddenItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack,
                                       MultiBufferSource buffers, int light, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null && frame.hidesItem(arm)) ci.cancel();
    }

    /** What a corpse holds goes with its bent forearm. */
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            shift = At.Shift.AFTER))
    private void nolimbsleft$handOnForearm(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack,
                                          MultiBufferSource buffers, int light, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        BodyBends bends = frame == null ? null : frame.body().bends();
        if (bends != null) bends.toForearm(arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM, poseStack);
    }
}
