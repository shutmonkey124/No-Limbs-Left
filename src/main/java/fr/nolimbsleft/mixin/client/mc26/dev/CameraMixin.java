package fr.nolimbsleft.mixin.client.mc26.dev;

import fr.nolimbsleft.client.dev.DevCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x), automatic test only: in a detached view (F5), the camera can be put
 * anywhere ({@link DevCamera}), to film the local player from the side. Does nothing unless the test set it.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract boolean isDetached();

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void nolimbsleft$testCamera(float partialTick, CallbackInfo ci) {
        DevCamera.Shot shot = DevCamera.shot();
        if (shot == null || !isDetached()) return;
        setPosition(shot.position());
        setRotation(shot.yaw(), shot.pitch());
    }
}
