package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.Grabs;
import fr.nolimbsleft.server.MobHandicaps;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Server side, every loader and version: a mob without arms cannot hit ({@link MobHandicaps#canHit}),
 * and a mob held by a grabber ({@code server.Grabs}) thinks of nothing else: no goals, no pathfinding,
 * no turning of its own while it hangs in their hands.
 */
@Mixin(Mob.class)
public abstract class MobMixin {

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$noArmToHit(CallbackInfoReturnable<Boolean> cir) {
        if (!MobHandicaps.canHit((Mob) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$heldStill(CallbackInfo ci) {
        if (Grabs.isHeld((Mob) (Object) this)) ci.cancel();
    }
}
