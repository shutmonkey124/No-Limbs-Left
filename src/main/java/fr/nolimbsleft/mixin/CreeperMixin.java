package fr.nolimbsleft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.nolimbsleft.grab.HeldFuse;
import fr.nolimbsleft.server.Grabs;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both sides, every loader and version: a creeper in a grabber's hands tries to explode, its fuse burning slowly ({@link HeldFuse}), until
 * the grabber starts tearing its head off, which puts it out, flint and steel's too ({@link Grabs#isDefused}). It explodes as vanilla has it.
 */
@Mixin(Creeper.class)
public abstract class CreeperMixin implements HeldFuse.Holder {

    @Shadow
    @Final
    private static EntityDataAccessor<Boolean> DATA_IS_IGNITED;
    @Shadow
    private int swell;
    @Shadow
    private int maxSwell;
    @Unique
    private final HeldFuse nolimbsleft$fuse = new HeldFuse();

    @Shadow
    public abstract void setSwellDir(int direction);

    @Override
    public HeldFuse nolimbsleft$fuse() {
        return nolimbsleft$fuse;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void nolimbsleft$lightOrPutOut(CallbackInfo ci) {
        Creeper creeper = (Creeper) (Object) this;
        if (creeper.level().isClientSide() || !Grabs.isHeld(creeper)) return;
        boolean defused = Grabs.isDefused(creeper);
        if (defused) creeper.getEntityData().set(DATA_IS_IGNITED, false);
        setSwellDir(defused ? -1 : 1);
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Creeper;getSwellDir()I"))
    private int nolimbsleft$burn(int way) {
        return nolimbsleft$fuse.tick(swell, maxSwell, way, HeldFuse.isHeld((Creeper) (Object) this));
    }

    /** Between two of vanilla's counts, a slowed fuse shows how far it really is. */
    @Inject(method = "getSwelling", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$swellSmoothly(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (Math.abs(nolimbsleft$fuse.burnt(1.0F) - swell) < 1.0F) cir.setReturnValue(nolimbsleft$fuse.burnt(partialTick) / (maxSwell - 2));
    }
}
