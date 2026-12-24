package fr.nolimbsleft.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.mob.mc1.MobLimbs;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.x): a mob without legs is posed crawling, the swimming pose out of water
 * (its renderer lays it down, {@code mc1.MobModels.lieDown}). Whatever poses a humanoid model for it (its
 * own, a layer's) goes through here; its armour copies the pose. In 26.x, {@code mc26.MobLimbs} sets the
 * same in the render state.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

    @Inject(method = "prepareMobModel(Lnet/minecraft/world/entity/LivingEntity;FFF)V", at = @At("TAIL"))
    private void nolimbsleft$crawlAmount(LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick, CallbackInfo ci) {
        if (nolimbsleft$crawls(entity)) ((HumanoidModel<?>) (Object) this).swimAmount = 1.0F;
    }

    @ModifyExpressionValue(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isVisuallySwimming()Z"))
    private boolean nolimbsleft$crawlPose(boolean swimming, @Local(argsOnly = true) LivingEntity entity) {
        return swimming || nolimbsleft$crawls(entity);
    }

    @Unique
    private static boolean nolimbsleft$crawls(LivingEntity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return frame != null && MobLimbs.of(frame).isCrawling();
    }
}
