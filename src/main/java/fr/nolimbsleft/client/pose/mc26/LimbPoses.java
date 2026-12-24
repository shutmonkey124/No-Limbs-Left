package fr.nolimbsleft.client.pose.mc26;

import fr.nolimbsleft.client.grab.mc26.GrabPose;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A player's {@link LimbPose} for the frame (26.x), carried by its render state ({@link Holder}, added by
 * {@code mixin.client.mc26.pose.AvatarRenderStateMixin}) and taken from it at extraction
 * ({@link #extract}): the grabber's hands from {@link GrabPose}, the crawl from the state, and what a
 * missing part takes off the state with it.
 */
public final class LimbPoses {

    /** What the player's render state carries. */
    public interface Holder {
        LimbPose nolimbsleft$limbPose();
    }

    /** The head's height (blocks at scale 1): its 8 pixels. */
    private static final double HEAD_HEIGHT = 8.0F * Limb.PIXEL;

    private LimbPoses() {}

    public static LimbPose of(AvatarRenderState state) {
        return ((Holder) state).nolimbsleft$limbPose();
    }

    /**
     * {@code state} has just been extracted for {@code player}: takes its posed limbs at {@code partialTick}
     * and moves the model by their offset. A missing limb's held item goes with it.
     */
    public static void extract(Entity player, AvatarRenderState state, float partialTick, boolean local) {
        LimbPose pose = of(state);
        pose.begin(player, partialTick, local);
        // A grabber's hands go where the grab puts them (on the held body).
        GrabPose grab = GrabPose.of(state);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            Vec3 hand = grab.handTarget(arm);
            if (hand != null) pose.aim(arm, hand, grab.handWeight(arm), grab.armScale(arm));
        }
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) {
            Vec3 foot = grab.handTarget(leg);
            if (foot != null) pose.brace(leg, foot, grab.handWeight(leg), grab.knee(leg));
        }
        pose.crawl(state.isVisuallySwimming && !state.isInWater && !pose.isCorpse(), state.walkAnimationPos, state.swimAmount, state.scale);
        if (!pose.isPresent(Limb.RIGHT_ARM)) state.rightHandItemState.clear();
        if (!pose.isPresent(Limb.LEFT_ARM)) state.leftHandItemState.clear();
        if (!pose.isPresent(Limb.HEAD)) withoutHead(state);
        place(state, local);
    }

    /** Takes off what sits on a missing head: helmet, worn block or skull, ears; the name floats where the head was. */
    private static void withoutHead(AvatarRenderState state) {
        state.headEquipment = ItemStack.EMPTY;
        state.headItem.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        state.heldOnHead.clear();
        state.showExtraEars = false;
        if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.subtract(0.0, HEAD_HEIGHT * state.scale, 0.0);
    }

    /**
     * {@code state}'s place was set again after extraction (the first-person body, under the camera):
     * moves it by the pose's offset again and aims the limbs from there.
     */
    public static void refit(AvatarRenderState state) {
        place(state, true);
    }

    /** Moves the model by the offset and puts the posed limbs' targets in its space. */
    private static void place(AvatarRenderState state, boolean local) {
        LimbPose pose = of(state);
        Vec3 offset = pose.offset();
        state.x += offset.x;
        state.y += offset.y;
        state.z += offset.z;
        pose.place(new Vec3(state.x, state.y, state.z), state.bodyRot, state.scale, state.skin.model() == PlayerModelType.SLIM, local);
    }
}
