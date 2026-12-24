package fr.nolimbsleft.mixin.client.mc1.camera;

import fr.nolimbsleft.client.body.mc1.FirstPersonBody;
import fr.nolimbsleft.client.camera.VictimCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (1.20.1 to 1.21.x; twin of {@code mc26.camera.CameraMixin}), once vanilla
 * has placed the camera: while a player watches their own head torn off ({@link VictimCamera}), it is
 * put where that says (the view being detached); in first person, held by someone with the body shown, it
 * goes to the eyes of the body the grab hangs ({@link FirstPersonBody#heldEyes}).
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract boolean isDetached();

    @Inject(method = "setup", at = @At("TAIL"))
    private void nolimbsleft$victimCamera(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick,
            CallbackInfo ci) {
        VictimCamera.Shot shot = VictimCamera.shot(entity, partialTick);
        if (shot != null) {
            setPosition(shot.position());
            setRotation(shot.yaw(), shot.pitch());
            return;
        }
        Vec3 heldEyes = isDetached() ? null : FirstPersonBody.heldEyes(entity, partialTick);
        if (heldEyes != null) setPosition(heldEyes);
    }
}
