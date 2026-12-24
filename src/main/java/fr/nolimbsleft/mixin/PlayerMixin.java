package fr.nolimbsleft.mixin;

import fr.nolimbsleft.limb.Crawling;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both sides, every loader and version: a player without legs lies down to crawl ({@link Crawling}):
 * the pose {@code updatePlayerPose} sets at the end of every tick, on the server and on each client
 * alike. A player held by another ({@code server.Grabs}) cannot get off by
 * sneaking: only the grabber, or what breaks the hold, lets go.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {

    @ModifyArg(method = "updatePlayerPose",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setPose(Lnet/minecraft/world/entity/Pose;)V"))
    private Pose nolimbsleft$crawlWithoutLegs(Pose pose) {
        return Crawling.pose((Player) (Object) this, pose);
    }

    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$heldTight(CallbackInfoReturnable<Boolean> cir) {
        if (((Player) (Object) this).getVehicle() instanceof Player) cir.setReturnValue(false);
    }
}
