package fr.nolimbsleft.mixin;

import fr.nolimbsleft.grab.Climb;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.server.EntityLimbs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both sides, every loader and version: a player carrying a player, or a mob that can lose its limbs,
 * holds them (only a grab mounts one on a player, {@code server.Grabs}). The one held is placed in front
 * of the grabber, facing them, at their hands' height ({@link GrabGeometry#heldFeet}), the same on the
 * server and every client; let go, they are put down where they were held, unless that is inside a
 * block. A player hanging on to an iron golem is placed on its back the same way ({@link Climb}). On the server, an entity leaving its world takes its missing limbs with it ({@link EntityLimbs#onRemoved}).
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$holdInFront(Entity passenger, Entity.MoveFunction move, CallbackInfo ci) {
        if (passenger instanceof Player && nolimbsleft$placeOnBack(passenger, move)) {
            ci.cancel();
            return;
        }
        if (!((Object) this instanceof Player grabber) || !LimbBodies.canLoseLimbs(passenger)) return;
        Vec3 feet = GrabGeometry.heldFeet(grabber.position(), grabber.getYRot(), grabber.getScale(), passenger);
        move.accept(passenger, feet.x, feet.y, feet.z);
        ci.cancel();
    }

    /** Whether {@code climber} hangs on to this entity's back: they are where the {@link Climb} has them. */
    @Unique
    private boolean nolimbsleft$placeOnBack(Entity climber, Entity.MoveFunction move) {
        Climb climb = (Object) this instanceof LivingEntity ? Climb.of((Entity) (Object) this) : null;
        if (climb == null) return false;
        LivingEntity climbed = (LivingEntity) (Object) this;
        Vec3 feet = climb.feet(new BodyFrame(climbed.position(), climbed.getYRot(), LimbBodies.frameScale(climbed)));
        move.accept(climber, feet.x, feet.y, feet.z);
        return true;
    }

    /** Off a golem's back: down behind it, unless something is there. */
    @Inject(method = "getDismountLocationForPassenger", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$downBehind(LivingEntity passenger, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        if (!(passenger instanceof Player) || Climb.of(self) == null) return;
        Vec3 behind = Climb.behind(self.position(), self.getYRot(), Math.max(self.getY(), passenger.getY()));
        if (passenger.level().noCollision(passenger, passenger.getBoundingBox().move(behind.subtract(passenger.position())))) cir.setReturnValue(behind);
    }

    @Inject(method = "getDismountLocationForPassenger", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$letDownWhereHeld(LivingEntity passenger, CallbackInfoReturnable<Vec3> cir) {
        if ((Object) this instanceof Player && LimbBodies.canLoseLimbs(passenger) && passenger.level().noCollision(passenger, passenger.getBoundingBox())) {
            cir.setReturnValue(passenger.position());
        }
    }

    @Inject(method = "setRemoved", at = @At("TAIL"))
    private void nolimbsleft$forgetLimbs(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (!entity.level().isClientSide()) EntityLimbs.onRemoved(entity);
    }
}
