package fr.nolimbsleft.mixin.client.mc1.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc1.BentLimbs;
import fr.nolimbsleft.client.pose.mc1.LimbPoses;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): the player model poses its limbs after vanilla's pose: a held player's
 * from their grab ({@link GrabPose#poseHeld}), then everyone's from the frame's {@link LimbPose}, and an
 * item held in a bent arm follows the forearm. Only while a player's frame is drawn: a piglin's model is
 * a player model too, and the first-person hands pose it outside any frame. Twin of {@code mc26.pose.PlayerModelMixin}.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void nolimbsleft$poseLimbs(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                                      float headPitch, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        LimbPose pose = frame == null ? null : LimbPoses.of(frame);
        if (pose == null) return;
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        GrabPose.poseHeld(model, frame);
        GrabPose.poseCorpse(limb -> BentLimbs.part(model, limb), model.body, frame);
        BentLimbs.pose(model, pose);
        if (frame.body().isCorpse()) model.jacket.copyFrom(model.body);
        frame.body().posed(limb -> BentLimbs.part(model, limb), model.body);
    }

    @Inject(method = "translateToHand", at = @At("TAIL"))
    private void nolimbsleft$handOnForearm(HumanoidArm arm, PoseStack poseStack, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.current();
        LimbPose pose = frame == null ? null : LimbPoses.of(frame);
        if (pose != null) BentLimbs.toForearm(pose, arm, poseStack);
    }
}
