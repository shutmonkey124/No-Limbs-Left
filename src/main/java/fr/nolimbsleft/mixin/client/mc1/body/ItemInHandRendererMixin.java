package fr.nolimbsleft.mixin.client.mc1.body;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): a vanilla first-person hand is not drawn, with what it holds, when
 * its arm is missing, or when the mod poses that arm (a grabber's hand) and the first-person body shows it there
 * (see {@code body.mc1.FirstPersonBody}). The hands are drawn after the level: the pose is taken again
 * for the same partial tick. Twin of {@code mc26.pose.FirstPersonHandsMixin}.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$armElsewhere(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float attack,
                                       ItemStack stack, float equip, PoseStack poseStack, MultiBufferSource buffers, int light,
                                       CallbackInfo ci) {
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        Limb limb = arm == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        if (!LimbPresence.isPresent(player, limb) || BodyView.isDrawn() && posed(player, limb, partialTick)) ci.cancel();
    }

    /** Whether the grab {@code player} holds someone with poses {@code arm} this frame (as {@code grab.mc1.GrabPose} gives it), or someone is tearing it off them. */
    private static boolean posed(AbstractClientPlayer player, Limb arm, float partialTick) {
        GrabScene grabbing = GrabClient.asGrabber(player, partialTick);
        return grabbing != null && grabbing.handWeight(arm) > 0 || GrabClient.isTearing(player, arm, partialTick);
    }
}
