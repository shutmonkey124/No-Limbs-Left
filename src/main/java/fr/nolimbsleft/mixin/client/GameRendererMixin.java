package fr.nolimbsleft.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.camera.Quake;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.render.ClientTime;
import fr.nolimbsleft.client.render.Poses;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader: the view of a player in a grab, holding or held, rolls a little while a
 * limb is pulled and kicks at the snap ({@link GrabClient#cameraRoll}), and shakes as an iron golem comes down ({@link Quake}), next to vanilla's tilt when hurt
 * ({@code bobHurt}, whose parameters differ by generation: only its pose stack is read).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void nolimbsleft$grabShake(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
        float roll = GrabClient.cameraRoll(ClientTime.partialTick()) + Quake.roll(ClientTime.partialTick());
        if (roll != 0.0F) Poses.rotateDegrees(poseStack, Axis.ZP, roll);
    }
}
