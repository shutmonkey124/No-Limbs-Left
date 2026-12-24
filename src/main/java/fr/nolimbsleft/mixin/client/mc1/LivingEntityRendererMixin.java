package fr.nolimbsleft.mixin.client.mc1;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.gore.GoreTuning;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.gore.mc1.Stumps;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.mc1.MobLimbs;
import fr.nolimbsleft.client.mob.mc1.MobModels;
import fr.nolimbsleft.client.pose.BodyBends;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.Deadmau5EarsLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.StuckInBodyLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): a living entity is drawn as its {@link EntityFrame} says. Its body and
 * head turn as the frame turns them (a grab), a passenger held by a grab hangs rather than sits; then,
 * once vanilla turned the model by its body's yaw, a mob without legs lies down to crawl
 * ({@link MobModels#lieDown}), the body jolts when a limb is torn off ({@link TearEffects#jolt}, about the
 * hips) and a held body swings and leans about the grip ({@link GrabPose#tilt}), in that order; a corpse is
 * turned as it lies instead of all that. Once
 * vanilla posed the model, the stumps of its missing limbs are drawn with it ({@link Stumps},
 * {@link MobModels#submit}); its layers then leave out what the frame hides (what sits on a missing head,
 * what the first-person body must not show), and a folded corpse's cape and wings hang from its shoulders. Twin of {@code mc26.gore.LivingEntityRendererMixin}.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Unique
    private final float[] nolimbsleft$jolt = new float[2];

    //? if >=1.20.5 {
    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"),
            index = 3)
    //?} else {
    /*@ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"),
            index = 3)
    *///?}
    private float nolimbsleft$bodyRot(float bodyRot, @Local(argsOnly = true) LivingEntity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return frame != null && frame.turned ? frame.bodyRot : bodyRot;
    }

    /** A corpse is turned as it lies ({@link DrawnBody#turn}); of any other body, the whole turn is noted. */
    //? if >=1.20.5 {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"))
    private void nolimbsleft$turnBody(LivingEntityRenderer<?, ?> renderer, LivingEntity entity, PoseStack poseStack, float bob, float bodyRot,
                                     float partialTick, float scale, Operation<Void> original) {
        nolimbsleft$turnBody(entity, poseStack, () -> original.call(renderer, entity, poseStack, bob, bodyRot, partialTick, scale));
    }
    //?} else {
    /*@WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"))
    private void nolimbsleft$turnBody(LivingEntityRenderer<?, ?> renderer, LivingEntity entity, PoseStack poseStack, float bob, float bodyRot,
                                     float partialTick, Operation<Void> original) {
        nolimbsleft$turnBody(entity, poseStack, () -> original.call(renderer, entity, poseStack, bob, bodyRot, partialTick));
    }
    *///?}

    @Unique
    private static void nolimbsleft$turnBody(LivingEntity entity, PoseStack poseStack, Runnable vanilla) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame == null) vanilla.run();
        else frame.body().turn(poseStack, vanilla);
    }

    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"),
            index = 4)
    private float nolimbsleft$headYaw(float netHeadYaw, @Local(argsOnly = true) LivingEntity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return frame != null && frame.turned ? frame.netHeadYaw : netHeadYaw;
    }

    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isPassenger()Z"))
    private boolean nolimbsleft$hanging(boolean passenger, @Local(argsOnly = true) LivingEntity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return passenger && (frame == null || !frame.notSitting);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void nolimbsleft$turnModel(CallbackInfo ci, @Local(argsOnly = true) LivingEntity entity, @Local(argsOnly = true) PoseStack poseStack,
                                      @Local(argsOnly = true, ordinal = 0) float ageInTicks) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame == null) return;
        MobModels.lieDown(frame, poseStack);
        nolimbsleft$applyJolt(frame, ageInTicks, poseStack);
        GrabPose.tilt(frame, poseStack);
    }

    @Unique
    private void nolimbsleft$applyJolt(EntityFrame frame, float ageInTicks, PoseStack poseStack) {
        MobLimbs mob = MobLimbs.of(frame);
        float size;
        if (frame.entity() instanceof Player) {
            size = 1.0F;
        } else if (mob.isActive()) {
            size = mob.drawScale();
        } else {
            return;
        }
        if (!TearEffects.jolt(frame.entity().getId(), ageInTicks, nolimbsleft$jolt)) return;
        // Turned about the hips. Here (before the model's flip) x points to the body's right, z to its back.
        float pivot = GoreTuning.JOLT_PIVOT_HEIGHT * size;
        poseStack.translate(0.0F, pivot, 0.0F);
        Poses.rotateDegrees(poseStack, Axis.ZP, nolimbsleft$jolt[0]);
        Poses.rotateDegrees(poseStack, Axis.XP, nolimbsleft$jolt[1]);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER))
    private void nolimbsleft$stumps(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light,
                                   CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame == null) return;
        LivingEntityRenderer<?, ?> renderer = (LivingEntityRenderer<?, ?>) (Object) this;
        if (entity instanceof Player) {
            if (renderer.getModel() instanceof PlayerModel<?> model) Stumps.submit(frame, model, poseStack, buffers, light);
        } else {
            MobModels.submit(renderer, frame, poseStack, buffers, light);
        }
    }

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    private void nolimbsleft$layer(RenderLayer<?, ?> layer, PoseStack poseStack, MultiBufferSource buffers, int light, Entity entity, float limbSwing,
                                  float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch,
                                  Operation<Void> original) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null) {
            if (frame.headGearHidden && (layer instanceof CustomHeadLayer<?, ?> || layer instanceof Deadmau5EarsLayer)) return;
            if (frame.firstPersonBody && (layer instanceof ParrotOnShoulderLayer<?> || layer instanceof StuckInBodyLayer<?, ?>)) return;
            if (frame.turned) netHeadYaw = frame.netHeadYaw;
            // Split in half, no back for them to hang from, and drawn otherwise than the models: not cut apart.
            if (GrabPose.split(frame) != null && (layer instanceof CapeLayer || layer instanceof ElytraLayer<?, ?>)) return;
            buffers = GrabPose.layerBuffers(frame, buffers);
        }
        if (frame != null && layer instanceof CrossedArmsItemLayer<?, ?> && nolimbsleft$itemInHand(frame, poseStack, buffers, light)) return;
        BodyBends bends = frame == null ? null : frame.body().bends();
        boolean fromShoulders = bends != null && (layer instanceof CapeLayer || layer instanceof ElytraLayer<?, ?>);
        if (fromShoulders) {
            poseStack.pushPose();
            bends.turnUpper(poseStack);
        }
        original.call(layer, poseStack, buffers, light, entity, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
        if (fromShoulders) poseStack.popPose();
    }

    /** What a villager or a witch whose arms are not crossed holds hangs from its hand; false: they are crossed, vanilla draws it. */
    @Unique
    private boolean nolimbsleft$itemInHand(EntityFrame frame, PoseStack poseStack, MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        boolean apart = MobModels.toHand(frame, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), poseStack);
        if (apart) {
            LivingEntity entity = frame.entity();
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer()
                    .renderItem(entity, entity.getMainHandItem(), ItemDisplayContext.GROUND, false, poseStack, buffers, light);
        }
        poseStack.popPose();
        return apart;
    }
}
