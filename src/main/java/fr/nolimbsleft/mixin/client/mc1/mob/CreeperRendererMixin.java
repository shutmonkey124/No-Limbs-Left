package fr.nolimbsleft.mixin.client.mc1.mob;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.grab.CreeperFuse;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (1.x): a creeper in a grabber's hands flashes quicker and quicker ({@link CreeperFuse#flash}); dead without its
 * head, it is not swollen any more. Twin of {@code mc26.mob.CreeperRendererMixin}.
 */
@Mixin(CreeperRenderer.class)
public abstract class CreeperRendererMixin {

    @ModifyExpressionValue(method = {"scale(Lnet/minecraft/world/entity/monster/Creeper;Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
            "getWhiteOverlayProgress(Lnet/minecraft/world/entity/monster/Creeper;F)F"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Creeper;getSwelling(F)F"))
    private float nolimbsleft$corpse(float swelling, @Local(argsOnly = true) Creeper creeper) {
        return Corpses.of(creeper) != null ? 0.0F : swelling;
    }

    @ModifyReturnValue(method = "getWhiteOverlayProgress(Lnet/minecraft/world/entity/monster/Creeper;F)F", at = @At("RETURN"))
    private float nolimbsleft$flash(float white, @Local(argsOnly = true) Creeper creeper, @Local(argsOnly = true) float partialTick) {
        float flash = CreeperFuse.flash(creeper, partialTick);
        return Float.isNaN(flash) ? white : flash;
    }
}
