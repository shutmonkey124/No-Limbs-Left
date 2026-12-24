package fr.nolimbsleft.mixin.client.mc26.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc26.LimbPoses;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): a vanilla first-person hand is not drawn, with what it holds, when
 * its arm is missing, or when the mod poses that arm (a grabber's hand) and the first-person body shows it there
 * (see {@code body.mc26.FirstPersonBody}). Read from the player's render state of the frame.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$armElsewhere(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
                                       InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack,
                                       SubmitNodeCollector collector, int light, CallbackInfo ci) {
        AvatarRenderState avatar = playerState.avatarRenderState;
        if (avatar == null) return;
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? avatar.mainArm : avatar.mainArm.getOpposite();
        Limb limb = arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        LimbPose pose = LimbPoses.of(avatar);
        LocalPlayer player = Minecraft.getInstance().player;
        boolean elsewhere = pose.weight(limb) > 0 || player != null && GrabClient.isTearing(player, limb, partialTicks);
        if (!pose.isPresent(limb) || elsewhere && BodyView.isDrawn()) ci.cancel();
    }
}
