package fr.nolimbsleft.mixin.client.mc1.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.gore.GeoBodies;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.HostileRig;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;

/** Match only the Entity implementation, never its GeoAnimatable bridge. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.GeoEntityRenderer", remap = false)
public abstract class GeoRenderMixin {
    @Inject(method = "renderRecursively(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/Entity;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIIFFFF)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void nolimbsleft$branch(PoseStack stack, Entity entity, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean layer, float partialTick, int light, int overlay,
            float r, float g, float b, float alpha, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame == null || !frame.mob().isActive()) return;
        HostileRig rig = HostileRig.of(entity);
        if (rig == null) return;
        if (bone.getParent() == null) {
            if (GeoBodies.root(rig, bone, frame, stack, buffers, layer, light, overlay)) ci.cancel();
        } else if (frame.mob().changesModel()) {
            Limb limb = rig.branch(bone.getName());
            // Skip the entire subtree on every pass, including the emissive layer.
            if (limb != null && !frame.mob().isPresent(limb)) ci.cancel();
        }
    }

    @Inject(method = "applyRotations(Lnet/minecraft/world/entity/Entity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            at = @At("RETURN"), remap = false)
    private void nolimbsleft$legless(Entity entity, PoseStack stack, float age, float yaw, float tick, CallbackInfo ci) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame == null || !frame.mob().isActive() || frame.mob().isPresent(Limb.LEFT_LEG)
                || frame.mob().isPresent(Limb.RIGHT_LEG) || entity.isPassenger() || frame.body().isCorpse()) return;
        HostileRig rig = HostileRig.of(entity);
        if (rig != null) stack.translate(0,-Math.max(0,21-rig.pivot(Limb.LEFT_LEG).y())/16f,0);
    }

    @Inject(method = "renderRecursively(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/Entity;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIIFFFF)V",
            at = @At("RETURN"), remap = false, require = 1)
    private void nolimbsleft$wounds(PoseStack stack, Entity entity, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean layer, float partialTick, int light, int overlay,
            float r, float g, float b, float alpha, CallbackInfo ci) {
        if (layer || bone.getParent() != null || entity.isInvisible()) return;
        EntityFrame frame = EntityFrame.of(entity);
        if (frame == null || !frame.mob().changesModel() || frame.body().isCorpse()) return;
        HostileRig rig = HostileRig.of(entity);
        if (rig != null) GeoBodies.wounds(rig, bone, frame, stack, buffers, light, overlay);
    }
}
