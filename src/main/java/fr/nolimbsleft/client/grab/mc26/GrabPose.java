package fr.nolimbsleft.client.grab.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.gore.HeadGear;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.grab.HeldFrame;
import fr.nolimbsleft.client.grab.LimbTear;
import fr.nolimbsleft.client.grab.SpiderPose;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.mc26.MobLimbs;
import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * A grab as one frame draws it (26.x), carried by each living entity's render state ({@link Holder}, added
 * by {@code mixin.client.mc26.mob.LivingEntityRenderStateMixin}): taken at extraction from {@link GrabClient}
 * ({@link #extract}, before {@code LimbPose}, which takes the grabber's hands from here), then applied
 * where the model is placed ({@link #tilt}) and posed ({@link #poseHeld}); a body being split in half
 * leaves its head and torso out of the model's draw ({@link #hideSplit}). The grabber's body faces
 * where they look; the one held (a player, or a mob) is moved to where they hang, facing the grabber,
 * tilted and posed.
 */
public final class GrabPose {

    /** What the player's render state carries. */
    public interface Holder {
        GrabPose nolimbsleft$grabPose();
    }

    @Nullable
    private GrabScene asGrabber;
    @Nullable
    private GrabScene asHeld;
    /** The body's own model, whose head and torso are drawn cut apart from the gore's side: every other is something it wears. */
    @Nullable
    private Model<?> cutModel;
    /** The model whose limb the mod draws half torn off this frame, in its place. */
    @Nullable
    private Object tornModel;
    /** The body's own model, its neck drawn torn this frame. */
    @Nullable
    private Object neckModel;
    @Nullable
    private UUID owner;

    public static GrabPose of(LivingEntityRenderState state) {
        return ((Holder) state).nolimbsleft$grabPose();
    }

    /**
     * {@code state} has just been extracted for {@code entity} (a player, or a mob that can lose its limbs),
     * at {@code partialTick}: takes the grab it is in, and places it.
     */
    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        GrabPose pose = of(state);
        pose.asGrabber = null;
        pose.asHeld = null;
        pose.cutModel = null;
        pose.tornModel = null;
        pose.neckModel = null;
        pose.owner = entity.getUUID();
        if (Corpses.of(entity) != null) return;
        // Only a grab mounts a body on a player: never drawn sitting.
        if (entity.getVehicle() instanceof Player && state instanceof HumanoidRenderState humanoid) humanoid.isPassenger = false;
        GrabScene grabbing = entity instanceof Player player ? GrabClient.asGrabber(player, partialTick) : null;
        GrabScene held = GrabClient.asHeld(entity, partialTick);
        if (grabbing == null && held == null) return;
        float headYaw = state.bodyRot + state.yRot;

        if (grabbing != null) {
            pose.asGrabber = grabbing;
            // The body turns to face what the hands hold (and back, as they let go).
            float hands = Math.max(grabbing.handWeight(Limb.RIGHT_ARM), grabbing.handWeight(Limb.LEFT_ARM));
            state.bodyRot = Mth.rotLerp(hands, state.bodyRot, GrabScene.viewYaw((Player) entity, partialTick) + grabbing.grabberTurn());
            state.y -= grabbing.braceDrop() * Limb.PIXEL * state.scale;
            HeldFrame climber = grabbing.climber();
            if (climber != null) {
                // On a golem's back, turned with it.
                state.x = grabbing.climberFeet().x;
                state.y = grabbing.climberFeet().y;
                state.z = grabbing.climberFeet().z;
                state.bodyRot = climber.bodyYaw();
                if (state instanceof HumanoidRenderState humanoid) humanoid.isPassenger = false;
            }
        }

        if (held != null) {
            pose.asHeld = held;
            if (held.letDown() != null) {
                state.x += held.letDown().x;
                state.y += held.letDown().y;
                state.z += held.letDown().z;
            }
            if (held.holdsBody()) {
                HeldFrame frame = held.heldFrame();
                state.x = frame.feet().x;
                state.y = frame.feet().y;
                state.z = frame.feet().z;
                state.bodyRot = frame.bodyYaw();
                // Hanging, not sitting.
                if (state instanceof HumanoidRenderState humanoid) humanoid.isPassenger = false;
            }
        }
        state.yRot = Mth.clamp(Mth.wrapDegrees(headYaw - state.bodyRot), -75.0F, 75.0F);
    }

    /** Where {@code arm} of this grabber's hand (or a climber's foot) goes this frame (world), if the grab moves it. */
    @Nullable
    public Vec3 handTarget(Limb arm) {
        return asGrabber == null || asGrabber.handWeight(arm) <= 0 ? null : asGrabber.handTarget(arm);
    }

    /** How long this grabber's {@code arm} is drawn (multiplier of each segment). */
    public float armScale(Limb arm) {
        return asGrabber == null ? 1.0F : asGrabber.armScale(arm);
    }

    /** Which way this climber's {@code leg} bends. */
    @Nullable
    public Vector3fc knee(Limb leg) {
        return asGrabber == null ? null : asGrabber.knee(leg);
    }

    public float handWeight(Limb arm) {
        return asGrabber == null ? 0.0F : asGrabber.handWeight(arm);
    }

    /**
     * After vanilla turned the model by its body's yaw ({@code LivingEntityRenderer.setupRotations}), after
     * the tear's jolt: the held player's swing and lean, about the grip, as {@link HeldFrame#tilt} has it.
     */
    public static void tilt(LivingEntityRenderState state, PoseStack poseStack) {
        GrabScene grabbing = of(state).asGrabber;
        if (grabbing != null && grabbing.climber() != null) lean(grabbing.climber(), 1.0F, poseStack);
        GrabScene held = of(state).asHeld;
        // A spider, turned belly up, rights itself as it is let go.
        if (held != null && (held.holdsBody() || held.spider() != null)) lean(held.heldFrame(), held.tiltScale(), poseStack);
    }

    private static void lean(HeldFrame frame, float scale, PoseStack poseStack) {
        float pivot = frame.tiltPivot() * scale;
        poseStack.translate(0.0F, pivot, 0.0F);
        poseStack.rotateDegrees(Axis.ZP, frame.tiltRollPitch()[0]);
        poseStack.rotateDegrees(Axis.XP, frame.tiltRollPitch()[1]);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    /**
     * At the end of vanilla's {@code PlayerModel.setupAnim}, before the limbs' own pose: the held player's limbs
     * dangle, thrash, and the torn one is pulled and stretched (blended with vanilla's as they are let go);
     * a head being torn off is pulled up off the neck.
     */
    public static void poseHeld(PlayerModel model, LivingEntityRenderState state) {
        poseHeld(limb -> part(model, limb), state);
        brace(model, state);
    }

    /** A grabber pulling a limb off stands with their feet apart. */
    private static void brace(PlayerModel model, LivingEntityRenderState state) {
        GrabScene grabbing = of(state).asGrabber;
        if (grabbing == null || grabbing.brace() <= 0) return;
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) {
            ModelPart part = part(model, leg);
            Vector3fc braced = grabbing.bracedLeg(leg);
            part.xRot = Mth.lerp(grabbing.brace(), part.xRot, braced.x());
            part.yRot = Mth.lerp(grabbing.brace(), part.yRot, braced.y());
            part.zRot = Mth.lerp(grabbing.brace(), part.zRot, braced.z());
        }
    }

    /** The same for a body whose parts are {@code parts} (a mob's, once vanilla posed it). */
    public static void poseHeld(Function<Limb, ModelPart> parts, LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        if (held == null || held.heldWeight() <= 0) return;
        float weight = held.heldWeight();
        for (Limb limb : Limb.LIMBS) {
            Vector3fc rotation = held.rotation(limb);
            if (rotation == null) continue;
            ModelPart part = parts.apply(limb);
            float own = weight * held.limbWeight(limb);
            part.xRot = Mth.lerp(own, part.xRot, rotation.x());
            part.yRot = Mth.lerp(own, part.yRot, rotation.y());
            part.zRot = Mth.lerp(own, part.zRot, rotation.z());
            part.yScale = Mth.lerp(own, part.yScale, held.stretch(limb));
        }
        // Out of its joint, the limb is drawn as far from it as the pull has it; the torn joint, by the mod.
        LimbTear tear = held.limbTear();
        if (tear != null && tear.isOpen() && !tear.isSnapped()) {
            ModelPart part = parts.apply(tear.limb());
            float w = weight * state.ageScale;
            part.setPos(part.x + tear.offset().x() * w, part.y + tear.offset().y() * w, part.z + tear.offset().z() * w);
        }
        Vector3fc pulled = held.headOffset();
        if (pulled != null) {
            // The head pulled up off the neck, turned as the hand holds it (its hat layer with it, a child).
            float w = held.headWeight() * weight;
            float moved = w * state.ageScale;
            ModelPart head = parts.apply(Limb.HEAD);
            Quaternionf own = new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot);
            Vector3f angles = own.slerp(held.headTurn(), w).getEulerAnglesZYX(new Vector3f());
            head.setRotation(angles.x, angles.y, angles.z);
            head.setPos(head.x + pulled.x() * moved, head.y + pulled.y() * moved, head.z + pulled.z() * moved);
        }
        // Split in half: each limb goes with its half, turned as the half is where it hangs from.
        SplitPose split = held.holdsBody() ? held.split() : null;
        if (split == null) return;
        Vector3f at = new Vector3f();
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = parts.apply(limb);
            split.placeLimb(limb, part.x, part.y, part.z, part.xRot, at);
            part.zRot += split.limbTurn(limb, part.y);
            part.setPos(at.x, at.y, at.z);
        }
    }

    /** How the held body is bent apart this frame, being split in half; null when it is not. */
    @Nullable
    public static SplitPose split(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        return held == null || !held.holdsBody() ? null : held.split();
    }

    /** {@code model}, the own model of a body being split in half, is drawn cut apart this frame. */
    public static void cut(LivingEntityRenderState state, Model<?> model) {
        of(state).cutModel = model;
    }

    /** Whether {@code model} draws the body {@code own} does: itself, or a villager's without its hat, for its clothes. */
    private static boolean isOwn(Object model, @Nullable Object own) {
        return model == own || model instanceof SeparateArms.Holder && own instanceof SeparateArms.Holder;
    }

    /** How to cut {@code model} apart as something worn by a body being split in half; null if it is not one. */
    @Nullable
    public static SplitPose splitWorn(LivingEntityRenderState state, Model<?> model) {
        return isOwn(model, of(state).cutModel) ? null : split(state);
    }

    /** Where the held body's model is placed this frame (only while it is held). */
    @Nullable
    public static HeldFrame heldFrame(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        return held == null || !held.holdsBody() ? null : held.heldFrame();
    }

    /**
     * A model about to be drawn for a body being split in half: its head and torso parts (and what hangs
     * from them) are left out, the mod draws them cut apart ({@code client.gore.SplitRenderer}). Returns what
     * to {@link ModelChanges#undo} once it is drawn, or null if it is not being split.
     */
    @Nullable
    public static ModelChanges hideSplit(LivingEntityRenderState state, ModelPart... parts) {
        if (split(state) == null) return null;
        ModelChanges changes = new ModelChanges();
        for (ModelPart part : parts) if (part != null) changes.hide(part);
        return changes;
    }

    /** The limb being torn off the held body this frame, or just gone; null when there is none. */
    @Nullable
    public static LimbTear limbTear(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        return held == null ? null : held.limbTear();
    }

    /** The head being torn off the held body this frame, or off and still in the hand; null when there is none. */
    @Nullable
    public static HeadTear headTear(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        return held == null ? null : held.headTear();
    }

    /** How much of its own swaying walk an iron golem keeps: none with someone on its back, nor on its torso. */
    public static float sway(LivingEntityRenderState state) {
        return (1.0F - heldWeight(state)) * (1.0F - MobLimbs.of(state).golemStance().down());
    }

    /** {@code model} is the body's own, whose neck is drawn torn this frame: what other models draw over its head is headgear ({@link #noteHeadGear}). */
    public static void drawnNeck(LivingEntityRenderState state, Object model) {
        of(state).neckModel = model;
    }

    /**
     * {@code model} is about to be drawn for {@code state} with {@code renderType}: over a head being torn off,
     * still on, its head part is what that head wears ({@link HeadGear}).
     */
    public static void noteHeadGear(LivingEntityRenderState state, HumanoidModel<?> model, RenderType renderType, int color, @Nullable UvMapping texels) {
        GrabPose pose = of(state);
        HeadTear tear = headTear(state);
        if (tear == null || tear.isSnapped() || pose.neckModel == null || pose.neckModel == model || pose.owner == null) return;
        HeadGear.record(pose.owner, renderType, List.of(model.head), model.head.xScale / state.ageScale, color, texels == null ? buffer -> buffer : texels::wrap);
    }

    /** How the grab has a spider's legs and head; null for any other body, or free. */
    @Nullable
    public static SpiderPose spider(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        return held == null ? null : held.spider();
    }

    /** How much the held body's limbs follow the grab (1 while held, down to 0 once let go). */
    public static float heldWeight(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        return held == null ? 0.0F : held.heldWeight();
    }

    /** {@code model}'s limb is drawn half torn off by the mod this frame ({@code client.gore.LimbTearRenderer}): it is left out of its draw ({@link #hideTorn}). */
    public static void drawnTorn(LivingEntityRenderState state, Object model) {
        of(state).tornModel = model;
    }

    /**
     * {@code model} about to be drawn, its parts {@code parts}: the limb the mod
     * draws half torn off is left out. Only of that model: its armour's goes with the limb. Returns
     * {@code changes} (or new ones, if null) with it.
     */
    @Nullable
    public static ModelChanges hideTorn(LivingEntityRenderState state, Object model, Function<Limb, ModelPart> parts, @Nullable ModelChanges changes) {
        LimbTear tear = limbTear(state);
        if (tear == null || !isOwn(model, of(state).tornModel)) return changes;
        if (changes == null) changes = new ModelChanges();
        changes.hide(parts.apply(tear.limb()));
        return changes;
    }

    /** How far the held player's head is pulled up off the neck, still on, as drawn (model pixels); null when it is not pulled up. */
    @Nullable
    public static Vector3f headPull(LivingEntityRenderState state) {
        GrabScene held = of(state).asHeld;
        Vector3fc pulled = held == null ? null : held.headOffset();
        if (pulled == null || pulled.y() >= 0) return null;
        return new Vector3f(pulled).mul(held.headWeight() * held.heldWeight());
    }

    private static ModelPart part(PlayerModel model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
