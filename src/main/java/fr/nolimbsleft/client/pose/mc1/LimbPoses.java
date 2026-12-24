package fr.nolimbsleft.client.pose.mc1;

import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

//? if >=1.20.2 {
import net.minecraft.client.resources.PlayerSkin;
//?}

/**
 * A player's {@link LimbPose} for the frame (1.x), carried by its {@link EntityFrame} and taken when the
 * game starts drawing it ({@link #extract}): the grabber's hands from {@link GrabPose}, the crawl from
 * the player, and what a missing part takes off the frame with it. Twin of {@code mc26.LimbPoses}.
 */
public final class LimbPoses {

    /** The head's height (blocks at scale 1): its 8 pixels. */
    private static final double HEAD_HEIGHT = 8.0F * Limb.PIXEL;

    private LimbPoses() {}

    /** The pose of the player drawn in {@code frame}, null for any other entity. */
    @Nullable
    public static LimbPose of(EntityFrame frame) {
        return frame.limbs();
    }

    /**
     * The game starts drawing {@code player} in {@code frame}: takes its posed limbs at the frame's partial
     * tick and moves the model by their offset. A missing limb's held item goes with it.
     */
    public static void extract(AbstractClientPlayer player, EntityFrame frame, boolean local) {
        LimbPose pose = frame.limbs();
        float partialTick = frame.partialTick();
        pose.begin(player, partialTick, local);
        // A grabber's hands go where the grab puts them (on the held body).
        GrabPose grab = GrabPose.of(frame);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            Vec3 hand = grab.handTarget(arm);
            if (hand != null) pose.aim(arm, hand, grab.handWeight(arm), grab.armScale(arm));
        }
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) {
            Vec3 foot = grab.handTarget(leg);
            if (foot != null) pose.brace(leg, foot, grab.handWeight(leg), grab.knee(leg));
        }
        // The walk's phase as LivingEntityRenderer.render gives it to the model.
        float walkPosition = !player.isPassenger() && player.isAlive() ? player.walkAnimation.position(partialTick) : 0.0F;
        pose.crawl(player.isVisuallySwimming() && !player.isInWater() && !frame.body().isCorpse(), walkPosition, player.getSwimAmount(partialTick), player.getScale());
        if (!pose.isPresent(Limb.RIGHT_ARM)) frame.hideItem(HumanoidArm.RIGHT);
        if (!pose.isPresent(Limb.LEFT_ARM)) frame.hideItem(HumanoidArm.LEFT);
        if (!pose.isPresent(Limb.HEAD)) withoutHead(frame, player.getScale());
        place(player, frame, local);
    }

    /** Takes off what sits on a missing head: worn block or skull, ears (the helmet goes with the head part); the name floats where the head was. */
    private static void withoutHead(EntityFrame frame, float scale) {
        frame.headGearHidden = true;
        frame.nameDrop = HEAD_HEIGHT * scale;
    }

    /**
     * {@code frame}'s place was set again after extraction (the first-person body, under the camera):
     * moves it by the pose's offset again and aims the limbs from there.
     */
    public static void refit(EntityFrame frame) {
        place((AbstractClientPlayer) frame.entity(), frame, true);
    }

    /** Moves the model by the offset and puts the posed limbs' targets in its space. */
    private static void place(AbstractClientPlayer player, EntityFrame frame, boolean local) {
        LimbPose pose = frame.limbs();
        Vec3 offset = pose.offset();
        frame.x += offset.x;
        frame.y += offset.y;
        frame.z += offset.z;
        pose.place(new Vec3(frame.x, frame.y, frame.z), frame.bodyRot, player.getScale(), slimArms(player), local);
    }

    /** Whether {@code player} is drawn with slim arms (the renderer the game picks for them). */
    private static boolean slimArms(AbstractClientPlayer player) {
        //? if >=1.20.2 {
        return player.getSkin().model() == PlayerSkin.Model.SLIM;
        //?} else {
        /*return "slim".equals(player.getModelName());
        *///?}
    }
}
