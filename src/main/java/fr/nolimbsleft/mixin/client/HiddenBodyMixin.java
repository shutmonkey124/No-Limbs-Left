package fr.nolimbsleft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.render.ClientTime;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client side, every loader: a body split in half is not drawn once its halves lie on the ground: they
 * are drawn on their own ({@link SplitRemains}), and the body, about to die, would show whole. Nor is a
 * dead player whose corpse has a stand-in ({@link Corpses}). A corpse is culled by where it lies, and lit there.
 */
@Mixin(EntityRenderer.class)
public abstract class HiddenBodyMixin {

    //? if >=26.1 {
    /*@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$splitBody(Entity entity, Frustum frustum, double x, double y, double z, float partialTick,
                                      CallbackInfoReturnable<Boolean> cir) {
        nolimbsleft$corpse(entity, frustum, x, y, z, cir);
    }
    *///?} else {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$splitBody(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        nolimbsleft$corpse(entity, frustum, x, y, z, cir);
    }
    //?}

    @Unique
    private static void nolimbsleft$corpse(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (SplitRemains.hides(entity) || Corpses.hides(entity)) {
            cir.setReturnValue(false);
            return;
        }
        AABB corpse = Corpses.box(entity, ClientTime.partialTick());
        if (corpse != null) cir.setReturnValue(entity.shouldRender(x, y, z) && frustum.isVisible(corpse));
    }

    @ModifyExpressionValue(method = "getPackedLightCoords", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getLightProbePosition(F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 nolimbsleft$corpseLight(Vec3 probe, @Local(argsOnly = true) Entity entity, @Local(argsOnly = true) float partialTick) {
        return Corpses.lightProbe(entity, probe, partialTick);
    }
}
