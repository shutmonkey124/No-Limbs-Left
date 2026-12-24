//? if <1.20.5 {
/*package fr.nolimbsleft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.server.MobHandicaps;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/^*
 * Both sides, before 1.20.5 only (listed in the mixin config there): a grabber's jump while holding
 * someone ({@link GrabGeometry#jumpFactor}, decided by the client that moves the player) and a mob's on
 * missing legs ({@link MobHandicaps#jumpFactor}, on the server). Since 1.20.5 modifiers of the jump
 * strength attribute do it; that attribute replaced the base jump scaled here, so the result is the same.
 ^/
@Mixin(LivingEntity.class)
public abstract class LivingEntityJumpMixin {

    @ModifyExpressionValue(method = "getJumpPower", at = @At(value = "CONSTANT", args = "floatValue=0.42F"))
    private float nolimbsleft$weakerJump(float baseJump) {
        LivingEntity self = (LivingEntity) (Object) this;
        return baseJump * (self instanceof Player player ? GrabGeometry.jumpFactor(player) : MobHandicaps.jumpFactor(self));
    }
}
*///?}
