package fr.nolimbsleft.mixin.client.mc1;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.body.mc1.FirstPersonBody;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.mc1.MobModels;
import fr.nolimbsleft.client.pose.mc1.LimbPoses;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): where the game starts and ends drawing any entity, a living one gets
 * its {@link EntityFrame}, filled as 26.x extracts its render state: the grab it is in places it
 * ({@link GrabPose#extract}), then a player's limbs' pose for the frame ({@link LimbPoses#extract}, the
 * grabber's hands included) or a mob's limbs ({@link MobModels#extract}), then the first-person body
 * ({@link FirstPersonBody#prepare}), then a corpse is put where it lies ({@link EntityFrame#placeBody}). In the level, its model is drawn where the frame places it, its
 * flames with it and its shadow under it (drawn after, in the same pose). Twin of {@code mc26.pose.AvatarRendererMixin},
 * {@code mc26.mob.EntityRendererMixin} and {@code mc26.body.EntityRendererInvoker}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void nolimbsleft$beginFrame(Entity entity, double x, double y, double z, float yaw, float partialTick, PoseStack poseStack,
                                       MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof LivingEntity living)) return;
        EntityFrame frame = EntityFrame.begin(living, partialTick);
        if (!(living instanceof AbstractClientPlayer player)) {
            MobModels.extract(living, frame);
            frame.placeBody();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        GrabPose.extract(player, frame);
        LimbPoses.extract(player, frame, player == mc.player);
        Camera camera = mc.gameRenderer.getMainCamera();
        if (player instanceof LocalPlayer local && frame.inLevel() && FirstPersonBody.shows(local, camera)) {
            FirstPersonBody.prepare(local, frame, camera);
        }
        frame.placeBody();
    }

    /** A corpse does not crouch, nor shiver (an angry enderman). */
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getRenderOffset(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 nolimbsleft$stillCorpse(Vec3 offset, @Local(argsOnly = true) Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return frame != null && frame.body().isCorpse() ? Vec3.ZERO : offset;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void nolimbsleft$placeModel(EntityRenderer<Entity> renderer, Entity entity, float yaw, float partialTick, PoseStack poseStack,
                                       MultiBufferSource buffers, int light, Operation<Void> original) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null && frame.inLevel()) {
            // From where LevelRenderer.renderEntity placed it to where the frame does; not popped: the shadow follows (on the ground, see below).
            poseStack.translate(frame.x - Mth.lerp(partialTick, entity.xOld, entity.getX()),
                    frame.y - Mth.lerp(partialTick, entity.yOld, entity.getY()),
                    frame.z - Mth.lerp(partialTick, entity.zOld, entity.getZ()));
        }
        original.call(renderer, entity, yaw, partialTick, poseStack, buffers, light);
    }

    /**
     * The shadow follows the model across the ground, not up or down: vanilla works it out for the blocks
     * under the entity's own place, so it is drawn at that height (a held body is drawn higher or lower).
     */
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/Entity;FFLnet/minecraft/world/level/LevelReader;F)V"))
    private void nolimbsleft$shadowOnGround(PoseStack poseStack, MultiBufferSource buffers, Entity entity, float strength, float partialTick,
                                           LevelReader level, float radius, Operation<Void> original) {
        EntityFrame frame = EntityFrame.of(entity);
        double drop = frame != null && frame.inLevel() ? frame.y - Mth.lerp(partialTick, entity.yOld, entity.getY()) : 0;
        poseStack.translate(0, -drop, 0);
        original.call(poseStack, buffers, entity, strength, partialTick, level, radius);
        poseStack.translate(0, drop, 0);
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;displayFireAnimation()Z"))
    private boolean nolimbsleft$noOwnFlames(boolean burning, @Local(argsOnly = true) Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        // The vanilla fire overlay already covers the screen.
        return burning && (frame == null || !frame.firstPersonBody);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void nolimbsleft$endFrame(Entity entity, double x, double y, double z, float yaw, float partialTick, PoseStack poseStack,
                                     MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof LivingEntity)) return;
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null) GrabPose.restore(frame);
        EntityFrame.end();
    }
}
