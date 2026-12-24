package fr.nolimbsleft.mixin.client.mc26.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.gore.GoreTuning;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.gore.mc26.Stumps;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import fr.nolimbsleft.client.mob.mc26.MobLimbs;
import fr.nolimbsleft.client.mob.mc26.MobModels;
import fr.nolimbsleft.client.pose.BodyBends;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): a mob without legs lies down to crawl ({@link MobModels#lieDown});
 * a player's (or mannequin's, or mob's) body jolts when a limb is torn off ({@link TearEffects#jolt},
 * turning the whole model about the hips, its layers and stumps with it), and the stumps of its missing
 * limbs are submitted with it ({@link Stumps}, {@link MobModels#submit}), right after vanilla posed the
 * model for its layers. A held body then swings and leans about the grip ({@link GrabPose#tilt}): after
 * the jolt (injectors at the same point run in the order they are written), as the grab's scene expects.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Unique
    private final float[] nolimbsleft$jolt = new float[2];

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void nolimbsleft$crawl(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo ci) {
        MobModels.lieDown(state, poseStack);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void nolimbsleft$jolt(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo ci) {
        MobLimbs mob = MobLimbs.of(state);
        int id;
        float size;
        if (state instanceof AvatarRenderState avatar) {
            id = avatar.id;
            size = 1.0F;
        } else if (mob.isActive()) {
            id = mob.entityId();
            size = mob.drawScale();
        } else {
            return;
        }
        if (!TearEffects.jolt(id, state.ageInTicks, nolimbsleft$jolt)) return;
        // Turned about the hips. Here (before the model's flip) x points to the body's right, z to its back.
        float pivot = GoreTuning.JOLT_PIVOT_HEIGHT * size;
        poseStack.translate(0.0F, pivot, 0.0F);
        poseStack.rotateDegrees(Axis.ZP, nolimbsleft$jolt[0]);
        poseStack.rotateDegrees(Axis.XP, nolimbsleft$jolt[1]);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void nolimbsleft$heldTilt(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo ci) {
        GrabPose.tilt(state, poseStack);
    }

    /** A corpse is turned as it lies ({@link DrawnBody#turn}), instead of all the above; of any other body, the whole turn is noted. */
    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V"))
    private void nolimbsleft$turnBody(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderState state, PoseStack poseStack, float bodyRot,
                                     float entityScale, Operation<Void> original) {
        CorpseStates.of(state).turn(poseStack, () -> original.call(renderer, state, poseStack, bodyRot, entityScale));
    }

    /** The wings of a corpse folded at its waist hang from its shoulders (its cape is a part of a model, bent as one). */
    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private void nolimbsleft$wings(RenderLayer<?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector, int light, EntityRenderState state,
                                  float yRot, float xRot, Operation<Void> original) {
        BodyBends bends = layer instanceof WingsLayer<?, ?> && state instanceof LivingEntityRenderState living ? CorpseStates.of(living).bends() : null;
        if (bends == null) {
            original.call(layer, poseStack, collector, light, state, yRot, xRot);
            return;
        }
        poseStack.pushPose();
        bends.turnUpper(poseStack);
        original.call(layer, poseStack, collector, light, state, yRot, xRot);
        poseStack.popPose();
    }

    @Inject(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V",
            shift = At.Shift.AFTER))
    private void nolimbsleft$stumps(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera,
                                 CallbackInfo ci) {
        LivingEntityRenderer<?, ?, ?> renderer = (LivingEntityRenderer<?, ?, ?>) (Object) this;
        if (state instanceof AvatarRenderState avatar) {
            if (renderer.getModel() instanceof PlayerModel model) Stumps.submit(avatar, model, poseStack, collector);
        } else {
            MobModels.submit(renderer, state, poseStack, collector);
        }
    }
}
