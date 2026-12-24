package fr.nolimbsleft.mixin.client.mc26.mob;

import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import fr.nolimbsleft.client.mob.mc26.MobLimbs;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Client side, every loader (26.x): a living entity's render state carries the grab it is in
 * ({@link GrabPose}, a player's or a mob's), its corpse if it is one ({@link DrawnBody}) and, for a mob, its
 * limbs for the frame ({@link MobLimbs}).
 */
@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements GrabPose.Holder, MobLimbs.Holder, DrawnBody.Holder {

    @Unique
    private final GrabPose nolimbsleft$grabPose = new GrabPose();

    @Unique
    private final MobLimbs nolimbsleft$mobLimbs = new MobLimbs();

    @Unique
    private final DrawnBody nolimbsleft$drawnBody = new DrawnBody();

    @Override
    public DrawnBody nolimbsleft$drawnBody() {
        return nolimbsleft$drawnBody;
    }

    @Override
    public GrabPose nolimbsleft$grabPose() {
        return nolimbsleft$grabPose;
    }

    @Override
    public MobLimbs nolimbsleft$mobLimbs() {
        return nolimbsleft$mobLimbs;
    }
}
