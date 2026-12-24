package fr.nolimbsleft.mixin.client.mc26.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.pose.BodyBends;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client side, every loader (26.x): what a corpse holds, a player's or a mob's, goes with its bent forearm ({@link BodyBends#toForearm}). */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            shift = At.Shift.AFTER))
    private void nolimbsleft$handOnForearm(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack poseStack,
                                          SubmitNodeCollector collector, int light, CallbackInfo ci) {
        BodyBends bends = CorpseStates.of(state).bends();
        if (bends != null) bends.toForearm(arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM, poseStack);
    }
}
