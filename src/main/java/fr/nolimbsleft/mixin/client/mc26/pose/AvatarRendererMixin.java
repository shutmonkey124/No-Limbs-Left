package fr.nolimbsleft.mixin.client.mc26.pose;

import fr.nolimbsleft.client.pose.mc26.LimbPoses;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side, every loader (26.x): once a player's (or mannequin's) render state is extracted, the grab
 * it is in places it ({@link GrabPose#extract}), then its limbs' pose for the frame is solved into it
 * ({@link LimbPoses#extract}, the grabber's hands included), at the frame's partial tick.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void nolimbsleft$extractLimbs(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        CorpseStates.begin(avatar, state, partialTick);
        GrabPose.extract(avatar, state, partialTick);
        LimbPoses.extract(avatar, state, partialTick, avatar == Minecraft.getInstance().player);
        CorpseStates.place(state);
    }
}
