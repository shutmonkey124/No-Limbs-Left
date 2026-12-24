package fr.nolimbsleft.mixin.client.mc1;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=1.20.5 {
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
//?}

/**
 * Client side, every loader (1.x): the name of a body without its head floats where the head was
 * ({@link EntityFrame#nameDrop}); a corpse has none. In 26.x the render state's name tag attachment is moved instead.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$namelessCorpse(CallbackInfo ci, @Local(argsOnly = true) Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        if (frame != null && frame.body().isCorpse()) ci.cancel();
    }

    //? if >=1.20.5 {
    @Nullable
    @ModifyExpressionValue(method = "renderNameTag", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityAttachments;getNullable(Lnet/minecraft/world/entity/EntityAttachment;IF)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 nolimbsleft$nameWithoutHead(@Nullable Vec3 attachment, @Local(argsOnly = true) Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return attachment == null || frame == null || frame.nameDrop == 0 ? attachment : attachment.subtract(0.0, frame.nameDrop, 0.0);
    }
    //?} else {
    /*@ModifyExpressionValue(method = "renderNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getNameTagOffsetY()F"))
    private float nolimbsleft$nameWithoutHead(float offset, @Local(argsOnly = true) Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return frame == null ? offset : offset - (float) frame.nameDrop;
    }
    *///?}
}
