package fr.nolimbsleft.client.body.mc26;

import fr.nolimbsleft.client.body.BodyTuning;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc26.LimbPoses;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeldFrame;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.mixin.client.mc26.body.EntityRendererInvoker;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState.HandRenderSelection;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The player's own body in first person (26.x): the vanilla player model, drawn in the world like any
 * other entity, with its skin, armour, animations and the body's lagging turn, as in third person.
 * Called by the mixins of {@code mixin.client.mc26.body}, in the order of a frame:
 * <ol>
 *   <li>the level's entities are picked: the camera's own player is kept ({@link #shows}) and its
 *   render state is fitted for the first-person view and placed under the camera ({@link #prepare});</li>
 *   <li>the model is drawn: the parts that must not show are hidden for that draw only
 *   ({@link #hideParts}, {@link #restoreParts}).</li>
 * </ol>
 *
 * <p>What is not drawn, and why:
 * <ul>
 *   <li>the head and everything on it (hat layer, helmet, worn block or skull, ears, the spyglass at the
 *   eye, shoulder parrots): the camera is inside the head;</li>
 *   <li>the arm of a hand the vanilla first-person view draws (its arm or its item), with that arm's
 *   item: the vanilla hand is the same arm, raised in front of the eyes, and it carries the game's
 *   feedback (swing, use, mining). An arm the vanilla view leaves out (an empty off hand, both with the
 *   HUD hidden) hangs from the model. An arm the mod poses (a grabber's hand on the one held) is shown there
 *   instead, and its vanilla hand left out ({@code pose.mc26});</li>
 *   <li>arrows and stingers stuck in the body (they may sit in the hidden head), and the burning
 *   flames (the vanilla fire overlay already covers the screen).</li>
 * </ul>
 * Held by a grabber, the body is drawn where the grab hangs it, and the camera moved to its eyes
 * ({@link #heldEyes}). The whole body is left out when the vanilla model cannot be seen from its own eyes: spectator,
 * invisible, asleep (vanilla draws the sleeper itself), dead, swimming or crawling, gliding, riptide,
 * looking through a spyglass, upside down. The shadow and light are the entity's own.
 */
public final class FirstPersonBody {

    /** The player model's scale (vanilla's). */
    private static final double MODEL_SCALE = 0.9375;
    /** The model's eyes (its pixels, from the neck): in front of it by {@link BodyTuning#EYE_FORWARD}, up by {@link BodyTuning#EYE_ABOVE_NECK}. */
    private static final Vector3fc EYES = new Vector3f(0.0F, (float) (-BodyTuning.EYE_ABOVE_NECK * 16.0 / MODEL_SCALE),
            (float) (-BodyTuning.EYE_FORWARD * 16.0 / MODEL_SCALE));

    /** The render state of this frame's body, or null when it is not drawn. */
    @Nullable
    private static AvatarRenderState body;
    private static boolean hideRightArm;
    private static boolean hideLeftArm;

    private static boolean headWasVisible;
    private static boolean rightArmWasVisible;
    private static boolean leftArmWasVisible;

    private FirstPersonBody() {}

    /**
     * The level's entities are about to be picked for a new frame: where the body will sit is known
     * from now on ({@link BodyView#shift}), before any entity is extracted, so that what aims from it
     * (a grab's hands, {@code client.grab.GrabScene}) uses this frame's place and not the last one's.
     */
    public static void beginFrame(Camera camera) {
        body = null;
        LocalPlayer player = Minecraft.getInstance().player;
        boolean moved = player != null && shows(player, camera) && heldFrame(player, partialTick()) == null;
        BodyView.setDrawn(false, moved ? shift(camera, player.getScale()) : Vec3.ZERO);
    }

    /**
     * Where the camera goes this frame for the local player held by someone, with the body shown: at the
     * eyes of the model the grab places (hanging in front of the grabber, swinging, jolted by a tear), so
     * that the body is under the eyes; null when the game's own place stands ({@code mixin.client.mc26.camera.CameraMixin}).
     */
    @Nullable
    public static Vec3 heldEyes(Entity entity, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (entity != player || !BodyView.isEnabled() || !canBeSeen(player)) return null;
        HeldFrame frame = heldFrame(player, partialTick);
        return frame == null ? null : frame.toWorld(EYES);
    }

    /** Where the grab draws {@code player} this frame, held (or still held while let go), or null. */
    @Nullable
    private static HeldFrame heldFrame(LocalPlayer player, float partialTick) {
        GrabScene scene = GrabClient.asHeld(player, partialTick);
        return scene != null && scene.holdsBody() ? scene.heldFrame() : null;
    }

    private static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    /**
     * How far the body sits from the camera, horizontally: the camera stays where the model's eyes would
     * be, in front of the neck, and further forward as the head bends down.
     */
    private static Vec3 shift(Camera camera, float scale) {
        float pitch = Math.max(0.0F, camera.xRot()) * Mth.DEG_TO_RAD;
        float yaw = camera.yRot() * Mth.DEG_TO_RAD;
        double back = scale * (BodyTuning.EYE_FORWARD + BodyTuning.EYE_ABOVE_NECK * Mth.sin(pitch * BodyTuning.NECK_SHARE_OF_PITCH));
        return new Vec3(Mth.sin(yaw) * back, 0, -Mth.cos(yaw) * back);
    }

    /** Is {@code entity} the camera's own player, to be drawn in first person this frame? */
    public static boolean shows(Entity entity, Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        return BodyView.isEnabled() && entity == mc.player && camera.entity() == entity && !camera.isDetached() && canBeSeen(mc.player);
    }

    private static boolean canBeSeen(LocalPlayer player) {
        Pose pose = player.getPose();
        return (pose == Pose.STANDING || pose == Pose.CROUCHING)
                && !player.isSpectator()
                && !player.isInvisible()
                && !player.isDeadOrDying()
                && !player.isFallFlying()
                && !player.isAutoSpinAttack()
                && !player.isScoping()
                // Swimming tilts the model about its feet, ahead of the eyes, for a few ticks after the pose.
                && player.getSwimAmount(0.0F) == 0.0F && player.getSwimAmount(1.0F) == 0.0F
                && !(player.isModelPartShown(PlayerModelPart.CAPE) && AvatarRenderer.isPlayerUpsideDown(player));
    }

    /**
     * The body's render state has just been extracted for this frame: takes off what must not show and
     * places the model. {@code hands} is the vanilla first-person view of the same frame, extracted
     * before the entities.
     */
    public static void prepare(LocalPlayer player, AvatarRenderState state, FirstPersonHandsAndItemsRenderState hands, Camera camera) {
        body = state;

        boolean mainArmTaken = vanillaDrawsMainHand(hands);
        boolean offArmTaken = vanillaDrawsOffHand(hands);
        // An arm the mod poses, or a grabber has hold of, is shown there instead of its vanilla hand (mc26.pose.FirstPersonHandsMixin).
        LimbPose limbs = LimbPoses.of(state);
        hideRightArm = (state.mainArm == HumanoidArm.RIGHT ? mainArmTaken : offArmTaken) && !shownThere(player, limbs, Limb.RIGHT_ARM);
        hideLeftArm = (state.mainArm == HumanoidArm.LEFT ? mainArmTaken : offArmTaken) && !shownThere(player, limbs, Limb.LEFT_ARM);
        if (hideRightArm) state.rightHandItemState.clear();
        if (hideLeftArm) state.leftHandItemState.clear();

        state.headEquipment = ItemStack.EMPTY;
        state.headItem.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        state.heldOnHead.clear();
        state.showExtraEars = false;
        state.parrotOnLeftShoulder = null;
        state.parrotOnRightShoulder = null;
        state.arrowCount = 0;
        state.stingerCount = 0;
        state.displayFireAnimation = false;

        // Held, the body stays where the grab hangs it: the camera is at its eyes (heldEyes).
        if (heldFrame(player, partialTick()) != null) {
            BodyView.setDrawn(true, Vec3.ZERO);
            return;
        }
        // Only the horizontal part is followed, the feet stay on the ground. Placed from the camera itself,
        // so that the body moves with it in the same frame, whatever moves it.
        Vec3 shift = shift(camera, state.scale);
        Vec3 eye = camera.position();
        Vec3 passengerOffset = state.passengerOffset != null ? state.passengerOffset : Vec3.ZERO;
        state.x = eye.x + shift.x - passengerOffset.x;
        state.z = eye.z + shift.z - passengerOffset.z;
        BodyView.setDrawn(true, shift);
        LimbPoses.refit(state);
        // The shadow, extracted for the entity's own place, follows the model.
        ((EntityRendererInvoker) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player)).nolimbsleft$finalizeRenderState(player, state);
    }

    private static boolean shownThere(LocalPlayer player, LimbPose limbs, Limb arm) {
        return limbs.weight(arm) > 0 || GrabClient.isTearing(player, arm, partialTick());
    }

    /**
     * The vanilla first-person view draws the main hand (its arm, or its item) under the same conditions
     * as {@code GameRenderer.renderItemInHand} and {@code FirstPersonHandsAndItemsRenderer}.
     */
    private static boolean vanillaDrawsMainHand(FirstPersonHandsAndItemsRenderState hands) {
        HandRenderSelection selection = handSelection(hands);
        // The empty main hand shows its arm (the body is not drawn for an invisible player).
        return selection != null && selection.renderMainHand;
    }

    private static boolean vanillaDrawsOffHand(FirstPersonHandsAndItemsRenderState hands) {
        HandRenderSelection selection = handSelection(hands);
        if (selection == null) return false;
        // A map in the main hand with nothing in the other is held with both arms.
        boolean twoHandedMap = selection.renderMainHand && hands.mainHandItem.has(DataComponents.MAP_ID) && hands.offHandItem.isEmpty();
        return twoHandedMap || selection.renderOffHand && !hands.offHandItem.isEmpty();
    }

    @Nullable
    private static HandRenderSelection handSelection(FirstPersonHandsAndItemsRenderState hands) {
        if (Minecraft.getInstance().gui.hud.isHidden() || hands.isScoping) return null;
        return hands.handRenderSelection;
    }

    /**
     * The model is about to be drawn for {@code state}: if it is the body (the player model, or one of the
     * armour models drawn over it), hides the head and the arms the vanilla view stands in for. True when
     * parts were hidden, to be shown again by {@link #restoreParts} once drawn (the models are shared by
     * every player).
     */
    public static boolean hideParts(Model<?> model, Object state) {
        if (state != body || !(model instanceof HumanoidModel<?> humanoid)) return false;
        headWasVisible = humanoid.head.visible;
        rightArmWasVisible = humanoid.rightArm.visible;
        leftArmWasVisible = humanoid.leftArm.visible;
        humanoid.head.visible = false;
        if (hideRightArm) humanoid.rightArm.visible = false;
        if (hideLeftArm) humanoid.leftArm.visible = false;
        return true;
    }

    public static void restoreParts(Model<?> model) {
        HumanoidModel<?> humanoid = (HumanoidModel<?>) model;
        humanoid.head.visible = headWasVisible;
        humanoid.rightArm.visible = rightArmWasVisible;
        humanoid.leftArm.visible = leftArmWasVisible;
    }
}
