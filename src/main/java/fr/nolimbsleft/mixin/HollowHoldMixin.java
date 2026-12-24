package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.Grabs;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leave PathfinderMob.tick intact. Pause only the encounter AI during a server-confirmed hold. */
@Pseudo
@Mixin(targets = "dev.hai.hollowreborn.entity.StalkerEntity", remap = false)
public abstract class HollowHoldMixin {
    @Inject(method = "m_8119_()V", at = @At(value = "INVOKE",
            target = "Ldev/hai/hollowreborn/HollowReborn;director(Lnet/minecraft/server/MinecraftServer;)Ldev/hai/hollowreborn/world/EncounterDirector;"),
            cancellable = true, require = 0, remap = false)
    private void nolimbsleft$hold(CallbackInfo ci) {
        if (Grabs.isHeld((Entity)(Object)this)) ci.cancel();
    }
}
