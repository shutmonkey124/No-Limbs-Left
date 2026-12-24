package fr.nolimbsleft.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.mob.mc1.MobModels;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): a layer that poses a model of its own anew (a drowned's or a stray's
 * outer layer) poses it held too ({@link MobModels#poseLayer}), right after vanilla's pose. The mob's own
 * model is posed held once ({@code LivingEntityRendererMixin}) and the armour copies it: in 26.x every
 * model is posed again when drawn instead ({@code mc26.mob.ModelFeatureRendererMixin}).
 */
@Mixin(RenderLayer.class)
public abstract class RenderLayerMixin {

    @Inject(method = "coloredCutoutModelCopyLayerRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private static void nolimbsleft$poseHeld(CallbackInfo ci, @Local(argsOnly = true, ordinal = 1) EntityModel<?> model,
                                            @Local(argsOnly = true) LivingEntity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null) MobModels.poseLayer(model, frame);
    }
}
