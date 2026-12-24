package fr.nolimbsleft.mixin.client.mc26.pose;

import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc26.LimbPoses;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Client side, every loader (26.x): a player's render state carries its limbs' pose for the frame ({@link LimbPose}). */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements LimbPoses.Holder {

    @Unique
    private final LimbPose nolimbsleft$limbPose = new LimbPose();

    @Override
    public LimbPose nolimbsleft$limbPose() {
        return nolimbsleft$limbPose;
    }
}
