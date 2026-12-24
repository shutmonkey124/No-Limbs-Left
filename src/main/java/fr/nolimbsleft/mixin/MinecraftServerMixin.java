package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.ServerEvents;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** Server side, every loader and version: the end of each server tick, once the worlds and players have ticked ({@link ServerEvents#onServerTickEnd}). */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {

    @Inject(method = "tickChildren", at = @At("TAIL"))
    private void nolimbsleft$tickEnd(BooleanSupplier haveTime, CallbackInfo ci) {
        ServerEvents.onServerTickEnd((MinecraftServer) (Object) this);
    }
}
