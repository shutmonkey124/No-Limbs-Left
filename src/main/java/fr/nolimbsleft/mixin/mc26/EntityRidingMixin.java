package fr.nolimbsleft.mixin.mc26;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.nolimbsleft.server.Grabs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Server side, every loader (26.x): since 26.1 an entity only rides one its type saves, which players
 * are not. A grab mounts the held player on their grabber all the same ({@link Grabs#isMounting}).
 */
@Mixin(Entity.class)
public abstract class EntityRidingMixin {

    @WrapOperation(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
    private boolean nolimbsleft$rideGrabber(EntityType<?> type, Operation<Boolean> original) {
        return original.call(type) || Grabs.isMounting();
    }
}
