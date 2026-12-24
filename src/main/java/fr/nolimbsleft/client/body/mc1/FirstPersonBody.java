package fr.nolimbsleft.client.body.mc1;

import fr.nolimbsleft.client.body.BodyTuning;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeldFrame;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc1.BentLimbs;
import fr.nolimbsleft.client.pose.mc1.LimbPoses;
import fr.nolimbsleft.client.render.ClientTime;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.mixin.client.mc1.body.ItemInHandRendererAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer.HandRenderSelection;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The player's own body in first person (1.x): the vanilla player model, drawn in the world like any
 * other entity, as in third person. Called by the mixins of {@code mixin.client.mc1}, in the order of a
 * frame: the level's entities are about to be drawn ({@link #beginFrame}); the camera's own player is
 * kept ({@link #shows}) and its {@link EntityFrame} fitted for the first-person view and placed under the
 * camera ({@link #prepare}); its models are drawn without the parts that must not show
 * ({@link #hideParts}, {@link #restoreParts}). What is left out, and why: see {@code mc26.FirstPersonBody},
 * its twin, same API.
 */
public final class FirstPersonBody {

    /** The player model's scale (vanilla's). */
    private static final double MODEL_SCALE = 0.9375;
    /** The model's eyes (its pixels, from the neck): in front of it by {@link BodyTuning#EYE_FORWARD}, up by {@link BodyTuning#EYE_ABOVE_NECK}. */
    private static final Vector3fc EYES = new Vector3f(0.0F, (float) (-BodyTuning.EYE_ABOVE_NECK * 16.0 / MODEL_SCALE),
            (float) (-BodyTuning.EYE_FORWARD * 16.0 / MODEL_SCALE));
    /** The parts {@link #hideParts} may hide: head, hat, arms and sleeves. */
    private static final int HIDDEN_PARTS = 6;

    private static final boolean[] wasVisible = new boolean[HIDDEN_PARTS];

    private FirstPersonBody() {}

    /**
     * The level's entities are about to be drawn for a new frame: where the body will sit is known from
     * now on ({@link BodyView#shift}), before any entity is, so that what aims from it (a grab's hands,
     * {@code client.grab.GrabScene}) uses this frame's place and not the last one's.
     */
    public static void beginFrame(Camera camera) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean moved = player != null && shows(player, camera) && heldFrame(player, ClientTime.partialTick()) == null;
        BodyView.setDrawn(false, moved ? shift(camera, player.getScale()) : Vec3.ZERO);
    }

    /**
     * Where the camera goes this frame for the local player held by someone, with the body shown: at the
     * eyes of the model the grab places, so that the body is under the eyes; null when the game's own
     * place stands.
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

    /**
     * How far the body sits from the camera, horizontally: the camera stays where the model's eyes would
     * be, in front of the neck, and further forward as the head bends down.
     */
    private static Vec3 shift(Camera camera, float scale) {
        float pitch = Math.max(0.0F, camera.getXRot()) * Mth.DEG_TO_RAD;
        float yaw = camera.getYRot() * Mth.DEG_TO_RAD;
        double back = scale * (BodyTuning.EYE_FORWARD + BodyTuning.EYE_ABOVE_NECK * Mth.sin(pitch * BodyTuning.NECK_SHARE_OF_PITCH));
        return new Vec3(Mth.sin(yaw) * back, 0, -Mth.cos(yaw) * back);
    }

    /** Is {@code entity} the camera's own player, to be drawn in first person this frame? */
    public static boolean shows(Entity entity, Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        return BodyView.isEnabled() && entity == mc.player && camera.getEntity() == entity && !camera.isDetached() && canBeSeen(mc.player);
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
                && !LivingEntityRenderer.isEntityUpsideDown(player);
    }

    /** The game starts drawing the body in {@code frame}: takes off what must not show and places the model under the camera. */
    public static void prepare(LocalPlayer player, EntityFrame frame, Camera camera) {
        frame.firstPersonBody = true;
        HandRenderSelection hands = handSelection(player);
        boolean mainArmTaken = hands != null && hands.renderMainHand;
        boolean offArmTaken = hands != null && vanillaDrawsOffHand(hands);
        // An arm the mod poses, or a grabber has hold of, is shown there instead of its vanilla hand.
        LimbPose limbs = LimbPoses.of(frame);
        frame.hideRightArm = (player.getMainArm() == HumanoidArm.RIGHT ? mainArmTaken : offArmTaken) && !shownThere(player, limbs, Limb.RIGHT_ARM);
        frame.hideLeftArm = (player.getMainArm() == HumanoidArm.LEFT ? mainArmTaken : offArmTaken) && !shownThere(player, limbs, Limb.LEFT_ARM);
        if (frame.hideRightArm) frame.hideItem(HumanoidArm.RIGHT);
        if (frame.hideLeftArm) frame.hideItem(HumanoidArm.LEFT);
        frame.headGearHidden = true;

        // Held, the body stays where the grab hangs it: the camera is at its eyes (heldEyes).
        if (heldFrame(player, frame.partialTick()) != null) {
            BodyView.setDrawn(true, Vec3.ZERO);
            return;
        }
        // Only the horizontal part is followed, the feet stay on the ground. Placed from the camera itself,
        // so that the body moves with it in the same frame, whatever moves it; its shadow follows the model.
        Vec3 shift = shift(camera, player.getScale());
        Vec3 eye = camera.getPosition();
        frame.x = eye.x + shift.x;
        frame.z = eye.z + shift.z;
        BodyView.setDrawn(true, shift);
        LimbPoses.refit(frame);
    }

    private static boolean shownThere(LocalPlayer player, LimbPose limbs, Limb arm) {
        return limbs.weight(arm) > 0 || GrabClient.isTearing(player, arm, ClientTime.partialTick());
    }

    /**
     * The hands the vanilla first-person view draws (their arm, or their item), under the same conditions as
     * {@code GameRenderer.renderItemInHand} and {@code ItemInHandRenderer.renderHandsWithItems}; null when it
     * draws none. The empty main hand shows its arm (the body is not drawn for an invisible player).
     */
    @Nullable
    private static HandRenderSelection handSelection(LocalPlayer player) {
        if (Minecraft.getInstance().options.hideGui || player.isScoping()) return null;
        return ItemInHandRenderer.evaluateWhichHandsToRender(player);
    }

    /** The off hand when it holds something, or with a map in the main hand held with both arms. */
    private static boolean vanillaDrawsOffHand(HandRenderSelection hands) {
        ItemInHandRendererAccessor drawn = (ItemInHandRendererAccessor) Minecraft.getInstance().gameRenderer.itemInHandRenderer;
        ItemStack main = drawn.nolimbsleft$mainHandItem();
        ItemStack off = drawn.nolimbsleft$offHandItem();
        boolean twoHandedMap = hands.renderMainHand && main.is(Items.FILLED_MAP) && off.isEmpty();
        return twoHandedMap || hands.renderOffHand && !off.isEmpty();
    }

    /**
     * {@code model} is about to be drawn for {@code frame}: if it is the body (the player model, or one of
     * the armour models drawn over it), hides the head and the arms the vanilla view stands in for. True
     * when parts were hidden, to be shown again by {@link #restoreParts} once drawn (the models are shared
     * by every player).
     */
    public static boolean hideParts(HumanoidModel<?> model, EntityFrame frame) {
        if (!frame.firstPersonBody) return false;
        ModelPart[] parts = parts(model);
        boolean[] hide = {true, true, frame.hideRightArm, frame.hideRightArm, frame.hideLeftArm, frame.hideLeftArm};
        for (int i = 0; i < HIDDEN_PARTS; i++) {
            wasVisible[i] = parts[i].visible;
            if (hide[i]) parts[i].visible = false;
        }
        return true;
    }

    public static void restoreParts(HumanoidModel<?> model) {
        ModelPart[] parts = parts(model);
        // Backwards: an armour model has no sleeves, its arm stands for both (first saved, last put back).
        for (int i = HIDDEN_PARTS - 1; i >= 0; i--) parts[i].visible = wasVisible[i];
    }

    private static ModelPart[] parts(HumanoidModel<?> model) {
        return new ModelPart[] {model.head, model.hat, model.rightArm, BentLimbs.outerLayer(model, Limb.RIGHT_ARM), model.leftArm,
                BentLimbs.outerLayer(model, Limb.LEFT_ARM)};
    }
}
