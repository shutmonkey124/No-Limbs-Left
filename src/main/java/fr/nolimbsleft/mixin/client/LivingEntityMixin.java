package fr.nolimbsleft.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.handicap.HandicapMovement;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader and version: where {@code LivingEntity.aiStep} jumps and travels, and where
 * the travel on foot ({@code handleRelativeFrictionAndCalculateMovement}, the ground and air path) moves
 * the entity, the local player's missing legs change what vanilla does ({@link HandicapMovement}). Other
 * entities go through untouched. And a dead body that stays on the ground does not vanish in a puff.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Shadow
    protected boolean jumping;

    @WrapOperation(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"))
    private void nolimbsleft$travel(LivingEntity self, Vec3 input, Operation<Void> original) {
        original.call(self, HandicapMovement.beforeTravel(self, input, jumping));
        HandicapMovement.afterTravel();
    }

    @WrapOperation(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;jumpFromGround()V"))
    private void nolimbsleft$jumpFromGround(LivingEntity self, Operation<Void> original) {
        HandicapMovement.jump(self, () -> original.call(self));
    }

    /** The puff a dead body vanishes in: not over one that stays. */
    @Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$noPoof(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Corpses.of(self) != null || SplitRemains.hides(self)) ci.cancel();
    }

    @WrapOperation(method = "handleRelativeFrictionAndCalculateMovement",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void nolimbsleft$move(LivingEntity self, MoverType type, Vec3 movement, Operation<Void> original) {
        original.call(self, type, HandicapMovement.limitMove(self, movement));
    }
}
