package fr.nolimbsleft.client.grab.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.corpse.LeggedParts;
import fr.nolimbsleft.client.gore.HeadGear;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.grab.HeldFrame;
import fr.nolimbsleft.client.grab.LimbTear;
import fr.nolimbsleft.client.grab.SpiderPose;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.GolemStance;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A grab as one frame draws it (1.x), carried by the entity's {@link EntityFrame}: taken when the game
 * starts drawing it from {@link GrabClient} ({@link #extract}, before {@code LimbPose}, which takes the
 * grabber's hands from here), then applied where the model is placed ({@link #tilt}) and posed
 * ({@link #poseHeld}). The grabber's body faces where they look; the one held (a player, or a mob) is
 * moved to where they hang, facing the grabber, tilted and posed. Twin of {@code mc26.GrabPose}.
 */
public final class GrabPose {

    /** A young model's head is drawn three quarters its size, its body half ({@code AgeableListModel}): the body's pixels, in the head's. */
    private static final float BABY_HEAD_PULL = 0.5F / 0.75F;
    private static final float BABY_HEAD_GEAR = 0.75F / 0.5F;

    @Nullable
    private GrabScene asGrabber;
    @Nullable
    private GrabScene asHeld;
    /** The body's own model, whose head and torso are drawn cut apart from the gore's side: every other is something it wears. */
    @Nullable
    private EntityModel<?> cutModel;
    /** The model whose limb the mod draws half torn off this frame, in its place. */
    @Nullable
    private Object tornModel;
    /** The body's own model, its neck drawn torn this frame. */
    @Nullable
    private Object neckModel;
    /** The parts the held pose moved, as vanilla had them: put back once the entity is drawn ({@link #restore}). */
    private final List<Moved> moved = new ArrayList<>();

    private record Moved(ModelPart part, PartPose pose, float xScale, float yScale, float zScale) {}

    public static GrabPose of(EntityFrame frame) {
        return frame.grab();
    }

    /** The game starts drawing {@code entity} (a player, or a mob that can lose its limbs): takes the grab it is in, and places it. */
    public static void extract(LivingEntity entity, EntityFrame frame) {
        GrabPose pose = of(frame);
        pose.asGrabber = null;
        pose.asHeld = null;
        pose.tornModel = null;
        pose.neckModel = null;
        // Only a grab mounts a body on a player: never drawn sitting.
        if (entity.getVehicle() instanceof Player) frame.notSitting = true;
        if (frame.body().isCorpse()) return;
        float partialTick = frame.partialTick();
        GrabScene grabbing = entity instanceof Player player ? GrabClient.asGrabber(player, partialTick) : null;
        GrabScene held = GrabClient.asHeld(entity, partialTick);
        if (grabbing == null && held == null) return;
        float headYaw = frame.bodyRot + frame.netHeadYaw;

        if (grabbing != null) {
            pose.asGrabber = grabbing;
            // The body turns to face what the hands hold (and back, as they let go).
            float hands = Math.max(grabbing.handWeight(Limb.RIGHT_ARM), grabbing.handWeight(Limb.LEFT_ARM));
            frame.bodyRot = Mth.rotLerp(hands, frame.bodyRot, GrabScene.viewYaw((Player) entity, partialTick) + grabbing.grabberTurn());
            frame.y -= grabbing.braceDrop() * Limb.PIXEL * entity.getScale();
            HeldFrame climber = grabbing.climber();
            if (climber != null) {
                // On a golem's back, turned with it.
                frame.x = grabbing.climberFeet().x;
                frame.y = grabbing.climberFeet().y;
                frame.z = grabbing.climberFeet().z;
                frame.bodyRot = climber.bodyYaw();
                frame.notSitting = true;
            }
        }

        if (held != null) {
            pose.asHeld = held;
            if (held.letDown() != null) {
                frame.x += held.letDown().x;
                frame.y += held.letDown().y;
                frame.z += held.letDown().z;
            }
            if (held.holdsBody()) {
                HeldFrame heldFrame = held.heldFrame();
                frame.x = heldFrame.feet().x;
                frame.y = heldFrame.feet().y;
                frame.z = heldFrame.feet().z;
                frame.bodyRot = heldFrame.bodyYaw();
                // Hanging, not sitting.
                frame.notSitting = true;
            }
        }
        frame.netHeadYaw = Mth.clamp(Mth.wrapDegrees(headYaw - frame.bodyRot), -75.0F, 75.0F);
        frame.turned = true;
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
    public static void tilt(EntityFrame frame, PoseStack poseStack) {
        GrabScene grabbing = of(frame).asGrabber;
        if (grabbing != null && grabbing.climber() != null) lean(grabbing.climber(), 1.0F, poseStack);
        GrabScene held = of(frame).asHeld;
        // A spider, turned belly up, rights itself as it is let go.
        if (held != null && (held.holdsBody() || held.spider() != null)) lean(held.heldFrame(), held.tiltScale(), poseStack);
    }

    private static void lean(HeldFrame heldFrame, float scale, PoseStack poseStack) {
        float pivot = heldFrame.tiltPivot() * scale;
        poseStack.translate(0.0F, pivot, 0.0F);
        Poses.rotateDegrees(poseStack, Axis.ZP, heldFrame.tiltRollPitch()[0]);
        Poses.rotateDegrees(poseStack, Axis.XP, heldFrame.tiltRollPitch()[1]);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    /**
     * At the end of vanilla's {@code PlayerModel.setupAnim}, before the limbs' own pose: the held player's limbs
     * dangle, thrash, and the torn one is pulled and stretched (blended with vanilla's as they are let go);
     * a head being torn off is pulled up off the neck. The outer layers follow afterwards ({@code pose.mc1.BentLimbs}).
     */
    public static void poseHeld(PlayerModel<?> model, EntityFrame frame) {
        poseHeld(limb -> part(model, limb), frame);
        brace(model, frame);
    }

    /** A grabber pulling a limb off stands with their feet apart. */
    private static void brace(PlayerModel<?> model, EntityFrame frame) {
        GrabScene grabbing = of(frame).asGrabber;
        if (grabbing == null || grabbing.brace() <= 0) return;
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) {
            ModelPart part = part(model, leg);
            of(frame).remember(part);
            Vector3fc braced = grabbing.bracedLeg(leg);
            part.xRot = Mth.lerp(grabbing.brace(), part.xRot, braced.x());
            part.yRot = Mth.lerp(grabbing.brace(), part.yRot, braced.y());
            part.zRot = Mth.lerp(grabbing.brace(), part.zRot, braced.z());
        }
    }

    /** The same for a body whose parts are {@code parts} (a mob's, once vanilla posed it). */
    public static void poseHeld(Function<Limb, ModelPart> parts, EntityFrame frame) {
        GrabPose pose = of(frame);
        GrabScene held = pose.asHeld;
        if (held == null || held.heldWeight() <= 0) return;
        float weight = held.heldWeight();
        for (Limb limb : Limb.LIMBS) {
            Vector3fc rotation = held.rotation(limb);
            if (rotation == null) continue;
            ModelPart part = parts.apply(limb);
            pose.remember(part);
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
            PartPose rest = pose.remember(part);
            part.setPos(rest.x + tear.offset().x() * weight, rest.y + tear.offset().y() * weight, rest.z + tear.offset().z() * weight);
        }
        Vector3fc pulled = held.headOffset();
        if (pulled != null) {
            // The head pulled up off the neck, turned as the hand holds it.
            float w = held.headWeight() * weight;
            float moved = frame.entity().isBaby() ? w * BABY_HEAD_PULL : w;
            ModelPart head = parts.apply(Limb.HEAD);
            pose.remember(head);
            Quaternionf own = new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot);
            Vector3f angles = own.slerp(held.headTurn(), w).getEulerAnglesZYX(new Vector3f());
            head.setRotation(angles.x, angles.y, angles.z);
            head.setPos(head.x + pulled.x() * moved, head.y + pulled.y() * moved, head.z + pulled.z() * moved);
        }
        // Split in half: each limb goes with its half, turned as the half is where it hangs from. From where
        // the limb hangs at rest: vanilla does not set a leg's place again for each frame (26.x resets the pose).
        SplitPose split = held.holdsBody() ? held.split() : null;
        if (split == null) return;
        Vector3f at = new Vector3f();
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = parts.apply(limb);
            pose.remember(part);
            PartPose rest = part.getInitialPose();
            split.placeLimb(limb, rest.x, rest.y, rest.z, part.xRot, at);
            part.zRot += split.limbTurn(limb, rest.y);
            part.setPos(at.x, at.y, at.z);
        }
    }

    /** The parts of a corpse's model as it lies ({@code client.corpse.DrawnBody}), put back with the held body's. */
    public static void poseCorpse(Function<Limb, ModelPart> parts, ModelPart torso, EntityFrame frame) {
        frame.body().pose(parts, torso, of(frame)::remember);
    }

    /** What to hand each part of the held body's model to, before posing it: put back once it is drawn. */
    public static Consumer<ModelPart> remembering(EntityFrame frame) {
        return of(frame)::remember;
    }

    /** The same for a trunk on legs. */
    public static void poseCorpse(LeggedParts parts, EntityFrame frame) {
        frame.body().pose(parts, of(frame)::remember);
    }

    /** Keeps {@code part} as vanilla posed it this frame, the first time the held pose changes it; returns that pose. */
    private PartPose remember(ModelPart part) {
        for (Moved m : moved) if (m.part() == part) return m.pose();
        Moved kept = new Moved(part, part.storePose(), part.xScale, part.yScale, part.zScale);
        moved.add(kept);
        return kept.pose();
    }

    /**
     * The entity of {@code frame} is drawn: the parts its held pose moved go back as vanilla had them. The
     * models are shared, and 1.x vanilla never sets again a leg's sideways place, the head's place forward
     * and its roll, nor any scale: the next body drawn with them would have its legs apart (a split), its
     * head off its neck (a head pulled) or a limb stretched (a tear).
     */
    public static void restore(EntityFrame frame) {
        GrabPose pose = of(frame);
        for (Moved m : pose.moved) {
            // loadPose sets the scales to 1.
            m.part().loadPose(m.pose());
            m.part().xScale = m.xScale();
            m.part().yScale = m.yScale();
            m.part().zScale = m.zScale();
        }
        pose.moved.clear();
    }

    /** How the held body is bent apart this frame, being split in half; null when it is not. */
    @Nullable
    public static SplitPose split(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        return held == null || !held.holdsBody() ? null : held.split();
    }

    /** {@code model}, the own model of a body being split in half, is drawn cut apart this frame. */
    public static void cut(EntityFrame frame, EntityModel<?> model) {
        of(frame).cutModel = model;
    }

    /** How to cut {@code model} apart as something worn by a body being split in half; null if it is not one. */
    @Nullable
    public static SplitPose splitWorn(EntityFrame frame, EntityModel<?> model) {
        return model == of(frame).cutModel ? null : split(frame);
    }

    /** Where the held body's model is placed this frame (only while it is held). */
    @Nullable
    public static HeldFrame heldFrame(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        return held == null || !held.holdsBody() ? null : held.heldFrame();
    }

    /**
     * A model about to be drawn for a body being split in half: its head and torso parts (and what hangs
     * from them) are left out, the mod draws them cut apart ({@code client.gore.SplitRenderer}). Returns what
     * to {@link ModelChanges#undo} once it is drawn, or null if it is not being split.
     */
    @Nullable
    public static ModelChanges hideSplit(EntityFrame frame, ModelPart... parts) {
        if (split(frame) == null) return null;
        ModelChanges changes = new ModelChanges();
        for (ModelPart part : parts) if (part != null) changes.hide(part);
        return changes;
    }

    /** The limb being torn off the held body this frame, or just gone; null when there is none. */
    @Nullable
    public static LimbTear limbTear(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        return held == null ? null : held.limbTear();
    }

    /** The head being torn off the held body this frame, or off and still in the hand; null when there is none. */
    @Nullable
    public static HeadTear headTear(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        return held == null ? null : held.headTear();
    }

    /** {@code model} is the body's own, whose neck is drawn torn this frame: what other models draw over its head is headgear ({@link #noteHeadGear}). */
    public static void drawnNeck(EntityFrame frame, Object model) {
        of(frame).neckModel = model;
    }

    /**
     * {@code model} is about to be drawn for {@code frame} into {@code buffer}: over a head being torn off,
     * still on, its head part is what that head wears ({@link HeadGear}), but a trim (its texels are a sprite's).
     */
    public static void noteHeadGear(EntityFrame frame, HumanoidModel<?> model, VertexConsumer buffer, int color) {
        GrabPose pose = of(frame);
        if (pose.neckModel == null || pose.neckModel == model || frame.layerType == null || buffer instanceof SpriteCoordinateExpander) return;
        HeadGear.record(frame.entity().getUUID(), frame.layerType, List.of(model.head, model.hat), model.young ? BABY_HEAD_GEAR : 1.0F, color, vertices -> vertices);
    }

    /**
     * The buffers for a layer of {@code frame}'s entity: while it is split in half, or its neck being torn,
     * which type each is of is kept, for what the layer draws ({@link EntityFrame#layerType}).
     */
    public static MultiBufferSource layerBuffers(EntityFrame frame, MultiBufferSource buffers) {
        HeadTear tear = headTear(frame);
        if (split(frame) == null && (tear == null || tear.isSnapped())) return buffers;
        return type -> {
            frame.layerType = type;
            return buffers.getBuffer(type);
        };
    }

    /** How the grab has a spider's legs and head; null for any other body, or free. */
    @Nullable
    public static SpiderPose spider(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        return held == null ? null : held.spider();
    }

    /** How much the held body's limbs follow the grab (1 while held, down to 0 once let go). */
    public static float heldWeight(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        return held == null ? 0.0F : held.heldWeight();
    }

    /** How much of its own swaying walk an iron golem keeps: none with someone on its back, nor on its torso. */
    public static float sway(EntityFrame frame) {
        return (1.0F - heldWeight(frame)) * (1.0F - GolemStance.of(frame.entity(), frame.partialTick()).down());
    }

    /** {@code model}'s limb is drawn half torn off by the mod this frame ({@code client.gore.LimbTearRenderer}): it is left out of its draw ({@link #hideTorn}). */
    public static void drawnTorn(EntityFrame frame, Object model) {
        of(frame).tornModel = model;
    }

    /**
     * {@code model} about to be drawn, its parts {@code parts} (and their outer layers beside them): the limb the mod
     * draws half torn off is left out. Only of that model: its armour's goes with the limb. Returns
     * {@code changes} (or new ones, if null) with it.
     */
    @Nullable
    public static ModelChanges hideTorn(EntityFrame frame, Object model, Function<Limb, ModelPart> parts, Function<Limb, ModelPart> outerLayers, @Nullable ModelChanges changes) {
        LimbTear tear = limbTear(frame);
        if (tear == null || of(frame).tornModel != model) return changes;
        if (changes == null) changes = new ModelChanges();
        changes.hide(parts.apply(tear.limb()));
        changes.hide(outerLayers.apply(tear.limb()));
        return changes;
    }

    /** How far the held player's head is pulled up off the neck, still on, as drawn (model pixels); null when it is not pulled up. */
    @Nullable
    public static Vector3f headPull(EntityFrame frame) {
        GrabScene held = of(frame).asHeld;
        Vector3fc pulled = held == null ? null : held.headOffset();
        if (pulled == null || pulled.y() >= 0) return null;
        return new Vector3f(pulled).mul(held.headWeight() * held.heldWeight());
    }

    private static ModelPart part(PlayerModel<?> model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
