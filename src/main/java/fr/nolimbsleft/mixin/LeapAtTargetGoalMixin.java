package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.MobHandicaps;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Server side, every loader and version: a spider with too few legs does not leap at its prey ({@link MobHandicaps#canLeap}). */
@Mixin(LeapAtTargetGoal.class)
public abstract class LeapAtTargetGoalMixin {

    @Shadow
    @Final
    private Mob mob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$needsLegs(CallbackInfoReturnable<Boolean> cir) {
        if (!MobHandicaps.canLeap(mob)) cir.setReturnValue(false);
    }
}
