package fr.nolimbsleft.mixin.client.mc26.body;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.nolimbsleft.client.body.mc26.FirstPersonBody;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.grab.GrabClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): where the game picks the entities of the frame, the camera's own
 * player is kept in first person and its render state fitted for that view (see {@link FirstPersonBody}).
 * The game leaves the camera's entity out unless the camera is detached: that test is the one widened.
 * The vanilla first-person hands are extracted just before ({@code extractPlayerState}).
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {

    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void nolimbsleft$beginFrame(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
        FirstPersonBody.beginFrame(camera);
        Corpses.beginFrame(deltaTracker.getGameTimeDeltaPartialTick(false));
        GrabClient.handOver(deltaTracker.getGameTimeDeltaPartialTick(false));
    }

    @ModifyExpressionValue(method = "extractVisibleEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;isDetached()Z"))
    private boolean nolimbsleft$keepOwnBody(boolean detached, @Local Entity entity, @Local(argsOnly = true) Camera camera) {
        return detached || FirstPersonBody.shows(entity, camera);
    }

    @ModifyExpressionValue(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState nolimbsleft$fitOwnBody(EntityRenderState state, @Local Entity entity, @Local(argsOnly = true) Camera camera,
                                                  @Local(argsOnly = true) LevelRenderState output) {
        if (state instanceof AvatarRenderState avatar && entity instanceof LocalPlayer player && FirstPersonBody.shows(entity, camera)) {
            FirstPersonBody.prepare(player, avatar, output.playerRenderState.firstPersonHandsAndItems, camera);
        }
        return state;
    }
}
