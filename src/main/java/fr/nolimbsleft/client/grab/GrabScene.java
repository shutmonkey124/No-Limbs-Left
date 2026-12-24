package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.pose.TwoBoneIk;
import fr.nolimbsleft.client.gore.GoreTuning;
import fr.nolimbsleft.client.gore.HeadPlacement;
import fr.nolimbsleft.client.gore.NeckPlaces;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.LimbBuild;
import fr.nolimbsleft.limb.WardenBody;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Arrays;

/**
 * One frame of a grab, worked out from the hold ({@link GrabClient.Hold}) and the two players at the
 * frame's partial tick, the same way for the grabber's model and the held player's (so the hands land
 * on the body as drawn) and on every client (from the same times, the same positions). Simulates only:
 * the renderer reads it ({@code client.grab.mc26.GrabPose}).
 *
 * <p>The held player hangs in front of the grabber, lifted, swinging with the grabber's moves, legs
 * kicking and arms thrashing. A tear: the hand nearest the limb leaves the ribs and grips it (reach),
 * pushes it in (wind-up), pulls while the limb holds and gives little by little ({@link LimbTear}), the
 * body dragged, twisted and shaken, the grabber braced against it (tension); at the snap the limb is gone,
 * the hand carries on with the pull and comes back to the ribs, the body sways back. The head: the hand grips the top of it, pushes it down, pulls it up while the neck holds and gives
 * little by little ({@link HeadTear}), the other hand pushing the body down and the body's arms clutching
 * at the hand; at the snap it comes off in the hand, which pulls the spine out of the body in heaves (the
 * spine itself is {@code client.gore.Decapitations}'), holds it up, swings it back and throws it, while the
 * headless body goes limp. A split: the body is set down on its feet, both hands take the skull, one on
 * each side, and pull it apart: the tear runs down the middle to the crotch, each half bending away from
 * the other as it goes ({@link SplitPose}), then the halves fall to either side. Everything is a smooth
 * function of time: no frame jumps.
 */
public final class GrabScene {

    private static final int LIMBS = Limb.values().length;
    private static final Vector3fc DOWN = new Vector3f(0.0F, 1.0F, 0.0F);
    /** The model's flip (x and y), as a turn: half a turn about z. */
    static final Quaternionfc FLIP = new Quaternionf().rotationZ((float) Math.PI);

    /** Whether the held player is drawn held (false once let go: only their limbs blend back). */
    final boolean holdsBody;
    final HeldFrame heldFrame;
    /** How much the held player's limbs follow this pose rather than their own motion. */
    final float heldWeight;
    final boolean[] posed = new boolean[LIMBS];
    final Vector3f[] rotation = new Vector3f[LIMBS];
    final float[] stretch = new float[LIMBS];
    /** The grabber's hands: where each goes (world) and how much it follows that (indexed by {@link Limb#ordinal()}; their feet too, climbing). */
    final Vec3[] handTarget = new Vec3[LIMBS];
    final float[] handWeight = new float[LIMBS];
    /** The grabber's hands in the grabber's model pixels, kept by the hold to let go smoothly. */
    final Vector3f[] handModel = new Vector3f[LIMBS];
    /** The view's roll for the two players (degrees). */
    final float cameraRoll;
    /** How long the grabber's arms are drawn (multiplier of each segment; 1: as vanilla). */
    final float armScale;
    /** A head being pulled while still on: its pivot's move (model pixels), its turn, and how much the pull holds it. */
    @Nullable
    Vector3f headOffset;
    Quaternionf headTurn = new Quaternionf();
    float headWeight;
    /** A head torn off, in the tearing hand, and where the hand grips it (world). */
    @Nullable
    HeadPlacement heldHead;
    @Nullable
    Vec3 headGrip;
    @Nullable
    Limb tearingHand;
    /** A split under way: how the held body is bent, and where the tear is (world, the front of the body at the hinge). */
    @Nullable
    SplitPose split;
    @Nullable
    Vec3 splitTear;
    /** A limb being torn off (or just gone), and where its joint opens (world). */
    @Nullable
    LimbTear limbTear;
    @Nullable
    Vec3 limbTearPoint;
    /** The limb as the pull held it when it went, which its severed twin goes on from. */
    @Nullable
    Quaternionf snappedTurn;
    @Nullable
    Vector3f snappedOffset;
    /** Where it hung; null: where a player's limb does. */
    @Nullable
    Vector3fc snappedPivot;
    /** A head being torn off, or off and still in the hand; null when there is none. */
    @Nullable
    HeadTear headTear;
    /** Just let go, how far from its own place the body is still drawn (world): where the hands had it. */
    @Nullable
    Vec3 letDown;
    /** How far the grabber turns with the throw of a head (degrees). */
    float grabberTurn;
    /** Climbing ({@link ClimbScene}): how the grabber is placed on the body, and where their feet are, whatever view it is seen from. */
    @Nullable
    HeldFrame climber;
    @Nullable
    Vec3 climberFeet;
    /** Each of the grabber's arms' own length; null: {@link #armScale} for both. */
    final float[] armLength = new float[LIMBS];
    /** Which way the grabber's knees point, their feet held (model space); null: as anyone's. */
    final Vector3f[] knees = new Vector3f[LIMBS];
    /** How much each limb of the held body follows its pose here, of what the body does ({@link #heldWeight}). */
    final float[] limbWeight = new float[LIMBS];
    /** How far the grabber braces, feet apart (0 to 1), the foot on their right in front or not. */
    float brace;
    boolean rightFootFirst;
    /** A spider's legs and head, in place of the limbs above; null for any other body. */
    @Nullable
    SpiderPose spider;
    /** The held model's size where its tilt is applied: {@link HeldFrame}'s pivots are for a player's. */
    float tiltScale = 1.0F;

    GrabScene(boolean holdsBody, HeldFrame heldFrame, float heldWeight, float cameraRoll, float armScale) {
        this.holdsBody = holdsBody;
        this.heldFrame = heldFrame;
        this.heldWeight = heldWeight;
        this.cameraRoll = cameraRoll;
        this.armScale = armScale;
        Arrays.fill(armLength, armScale);
        Arrays.fill(limbWeight, 1.0F);
    }

    /** How long the grabber's {@code arm} is drawn (multiplier of each segment). */
    public float armScale(Limb arm) {
        return armLength[arm.ordinal()];
    }

    /** How the grabber is placed, hanging on to a body they climbed on; null: on their own feet. */
    @Nullable
    public HeldFrame climber() {
        return climber;
    }

    /** Where their feet are, whatever view it is seen from (world). */
    @Nullable
    public Vec3 climberFeet() {
        return climberFeet;
    }

    /** Which way the grabber's {@code leg} bends; null: as anyone's. */
    @Nullable
    public Vector3fc knee(Limb leg) {
        return knees[leg.ordinal()];
    }

    /** How much {@code limb} of the held body follows its pose here (0 to 1, times {@link #heldWeight}). */
    public float limbWeight(Limb limb) {
        return limbWeight[limb.ordinal()];
    }

    /** The grabber's arms grown by {@code growth} (0 to 1), if the server lets them grow. */
    static float armScale(float growth) {
        return GrabGeometry.longArms() ? 1.0F + (GrabTuning.ARM_LENGTH_FACTOR - 1.0F) * growth : 1.0F;
    }

    public boolean holdsBody() {
        return holdsBody;
    }

    public HeldFrame heldFrame() {
        return heldFrame;
    }

    public float heldWeight() {
        return heldWeight;
    }

    /** {@code limb}'s rotation ({@code ModelPart} angles, radians) while it is posed by the grab, else null. */
    @Nullable
    public Vector3fc rotation(Limb limb) {
        return posed[limb.ordinal()] ? rotation[limb.ordinal()] : null;
    }

    /** How much {@code limb} is stretched along its length (1: not at all). */
    public float stretch(Limb limb) {
        return stretch[limb.ordinal()];
    }

    @Nullable
    public Vec3 handTarget(Limb arm) {
        return handTarget[arm.ordinal()];
    }

    public float handWeight(Limb arm) {
        return handWeight[arm.ordinal()];
    }

    public float cameraRoll() {
        return cameraRoll;
    }

    /** How far the held player's head, still on, is pulled from its place (model pixels), or null. */
    @Nullable
    public Vector3fc headOffset() {
        return headOffset;
    }

    public Quaternionf headTurn() {
        return headTurn;
    }

    /** How much the pull holds the head still on (0: its own motion). */
    public float headWeight() {
        return headWeight;
    }

    /** The head torn off the held player, in the grabber's hand this frame; null when it is not (yet, or any more). */
    @Nullable
    public HeadPlacement heldHead() {
        return heldHead;
    }

    /** Where the hand grips the torn-off head (world), null when it holds none. */
    @Nullable
    public Vec3 headGrip() {
        return headGrip;
    }

    /** How the held body is bent apart this frame, null when it is not being split. */
    @Nullable
    public SplitPose split() {
        return split;
    }

    /** Where the split is tearing the body this frame (world, at the hinge), null when it is not being split. */
    @Nullable
    public Vec3 splitTear() {
        return splitTear;
    }

    /** The limb being torn off this frame, or just gone (its shreds still springing back); null when there is none. */
    @Nullable
    public LimbTear limbTear() {
        return limbTear;
    }

    /** The head being torn off this frame, or off and in the hand; null when there is none. */
    @Nullable
    public HeadTear headTear() {
        return headTear;
    }

    /** Just let go, how far from its own place the body is still drawn (world); null when it is not. */
    @Nullable
    public Vec3 letDown() {
        return letDown;
    }

    /** How far the grabber turns with the throw of a head (degrees). */
    public float grabberTurn() {
        return grabberTurn;
    }

    /** How a spider's legs and head are held; null for any other body. */
    @Nullable
    public SpiderPose spider() {
        return spider;
    }

    public float tiltScale() {
        return tiltScale;
    }

    /** Where the point {@code at} of the neck (model pixels from it, y down towards the torso) of the body {@code held} is (world). */
    Vec3 atNeck(@Nullable LivingEntity held, Vector3fc at) {
        if (spider != null) return heldFrame.toWorld(SpiderBody.hanging(Limb.HEAD).transform(new Vector3f(at)).add(SpiderBody.NECK));
        return heldFrame.toWorld(new Vector3f(at).add(0.0F, NeckPlaces.of(held).y(), 0.0F));
    }

    /** Where the joint of {@link #limbTear} opens (world). */
    @Nullable
    public Vec3 limbTearPoint() {
        return limbTearPoint;
    }

    /**
     * Where the limb that has just gone was held by the pull, on the body as drawn now: {@code center} (its
     * own space, model pixels) in the world, its turn as {@code limb.SeveredLimb} is drawn; null if none has.
     */
    @Nullable
    HeadPlacement snappedLimb(Vector3fc center) {
        if (snappedTurn == null || snappedOffset == null || limbTear == null) return null;
        Vector3f at = snappedTurn.transform(new Vector3f(center)).add(snappedPivot != null ? snappedPivot : limbTear.limb().pivot()).add(snappedOffset);
        Quaternionf turn = heldFrame.rotation(new Quaternionf()).mul(FLIP).mul(snappedTurn).mul(FLIP);
        return new HeadPlacement(heldFrame.toWorld(at), turn, heldFrame.scale());
    }

    /** How far the grabber braces against a limb's or the head's pull, feet apart (0: standing as they do). */
    public float brace() {
        return brace;
    }

    /** {@code leg}'s turn when the grabber is fully braced ({@code ModelPart} angles, radians). */
    public Vector3f bracedLeg(Limb leg) {
        float forward = leg.isRight() == rightFootFirst ? -1.0F : 1.0F;
        return new Vector3f(forward * GrabAnimationTuning.BRACE_STEP, 0.0F, (leg.isRight() ? 1.0F : -1.0F) * GrabAnimationTuning.BRACE_SPREAD);
    }

    /** How much lower the grabber stands, braced (model pixels). */
    public float braceDrop() {
        return GrabAnimationTuning.BRACE_DROP * brace;
    }

    /** Where the tearing hand is aimed (world), null when nothing is being torn. */
    @Nullable
    public Vec3 tearingHandTarget() {
        return tearingHand == null ? null : handTarget[tearingHand.ordinal()];
    }

    /** The grab of {@code hold} at {@code partialTick}; {@code held} may be null once let go (or not seen yet). */
    static GrabScene compute(GrabClient.Hold hold, Player grabber, @Nullable LivingEntity held, float partialTick) {
        if (hold.climb != null) return ClimbScene.compute(hold, hold.climb, grabber, held, partialTick);
        if (held != null && hold.plan == BodyPlan.SPIDER) return SpiderScene.compute(hold, grabber, held, partialTick);
        float now = GrabClient.time(partialTick);
        Vec3 grabberFeet = drawnFeet(grabber, partialTick);
        float grabberYaw = viewYaw(grabber, partialTick);
        float grabberScale = grabber.getScale();
        // The grabber's shoulders where their model is drawn: in first person, back under the camera.
        BodyKind kind = held != null ? TearEffects.kindOf(held) : BodyKind.FLESH;
        NeckPlaces.Neck neck = NeckPlaces.of(held);
        Tear tear = Tear.at(hold, kind, neck, now, held);
        float brace = tear.brace
                * (1.0F - smooth(grabber.walkAnimation.speed(partialTick) / GrabAnimationTuning.BRACE_WALK_SPEED));
        // The grabber's shoulders, as low as they brace.
        double braceDrop = brace * GrabAnimationTuning.BRACE_DROP * Limb.PIXEL * grabberScale;
        BodyFrame grabberFrame = new BodyFrame(grabberFeet.add(viewShift(grabber)).subtract(0.0, braceDrop, 0.0), grabberYaw + tear.grabberTurn, grabberScale);
        float heldScale = held != null ? LimbBodies.frameScale(held) : 1.0F;
        float ageInTicks = held != null ? held.tickCount + partialTick : now;
        float struggleTime = now + hold.phaseSeed;
        CreeperHold creeper = CreeperHold.of(held, partialTick);

        if (hold.isReleased()) {
            float letGo = 1.0F - smooth((now - hold.releasedAt) / GrabAnimationTuning.RELEASE_TICKS);
            Vec3 letDown = held == null || isOwnEyes(held) ? Vec3.ZERO : hold.releasedOffset.scale(letGo);
            HeldFrame frame = new HeldFrame(held != null ? drawnFeet(held, partialTick).add(letDown) : grabberFeet, hold.releasedYaw, heldScale,
                    GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], 0.0F, new float[2]);
            GrabScene scene = new GrabScene(false, frame, letGo, 0.0F, armScale(letGo));
            float limp = headless(held) ? 1.0F : 0.0F;
            for (Limb limb : Limb.LIMBS) scene.idle(limb, struggleTime, 1.0F, 0.0F, 0.0F, limp);
            if (creeper != null) creeper.paddle(scene.rotation, struggleTime, 1.0F, new float[2], limp);
            scene.letDown = letDown;
            if (hold.releasedTear == Limb.HEAD) scene.headBack(hold, kind, neck, letGo, now);
            else if (hold.releasedTear != null) scene.limbBack(hold, kind, letGo);
            for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
                Vector3f model = hold.releasedHands[arm.ordinal()];
                if (model == null) continue;
                scene.handTarget[arm.ordinal()] = grabberFrame.toWorld(model);
                scene.handWeight[arm.ordinal()] = letGo;
            }
            return scene;
        }

        // Lifted from where they stood, turned to face the grabber.
        float lift = hold.fresh ? smooth((now - hold.start) / GrabAnimationTuning.LIFT_TICKS) : 1.0F;
        Vec3 liftOffset = hold.liftFrom.scale(1.0F - lift);
        Vec3 feet = GrabGeometry.heldFeet(grabberFeet, grabberYaw, grabberScale, held);
        float yaw = Mth.rotLerp(lift, hold.liftFromYaw, GrabGeometry.heldYaw(grabberYaw));

        if (hold.splitting) {
            return split(hold, held, now, grabberFeet, grabberYaw, grabberScale, grabberFrame, heldScale, struggleTime, yaw,
                    feet.add(liftOffset), new float[] {hold.swingRoll(partialTick), hold.swingPitch(partialTick)});
        }

        boolean head = tear.limb == Limb.HEAD;
        if (creeper != null) tear.bodyDrop = CreeperHold.drop(tear.bodyDrop);
        Vector3fc pull = tear.limb != null ? GrabGeometry.pullDirection(tear.limb) : DOWN;
        float shake = tear.tension * GrabAnimationTuning.SHAKE_PIXELS;
        Vector3f bodyShift = new Vector3f(pull).mul(tear.bodyDrag).add(0.0F, tear.bodyDrop, 0.0F)
                .add(wave(now, 1.0F) * shake, wave(now, 1.7F) * shake * 0.6F, wave(now, 2.3F) * shake);

        float[] tilt = {hold.swingRoll(partialTick), hold.swingPitch(partialTick)};
        if (tear.limb != null && !head) {
            float lean = Math.signum(pull.x()) * (tear.limb.isArm() ? 1.0F : -1.0F) * GrabAnimationTuning.TENSION_LEAN * tear.twist;
            tilt[0] += lean + wave(now, 2.9F) * GrabAnimationTuning.SHAKE_DEGREES * tear.tension;
            yaw += twistSign(tear.limb, feet, yaw, heldScale) * GrabAnimationTuning.TENSION_TWIST * tear.twist;
        }
        if (head) tilt[0] += wave(now, 2.9F) * GrabAnimationTuning.SHAKE_DEGREES * tear.tension;
        if (creeper != null) creeper.tremble(bodyShift, tilt, now);
        float[] jolt = new float[2];
        if (held != null) TearEffects.jolt(held.getId(), ageInTicks, jolt);
        float tiltPivot = HeldFrame.heightOf(creeper != null ? CreeperHold.GRIP_Y : GrabAnimationTuning.TORSO_GRIP_Y);
        feet = feet.add(GrabGeometry.toWorldDirection(new BodyFrame(feet, yaw, heldScale), bodyShift));

        GrabScene draft = new GrabScene(true, new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, jolt, tiltPivot, tilt), 1.0F, 0.0F, 1.0F);
        Vector3f joint = null;
        float struggle = 1.0F + (GrabAnimationTuning.STRUGGLE_IN_TENSION - 1.0F) * tear.tension;
        // Headless, the body hangs limp: from the tear on, and for as long as it is held.
        float limp = head ? tear.limp : headless(held) ? 1.0F : 0.0F;
        for (Limb limb : Limb.LIMBS) draft.idle(limb, struggleTime, struggle, tilt[1], tilt[0], limp);
        if (creeper != null) creeper.paddle(draft.rotation, struggleTime, struggle, tilt, limp);
        Vector3f tornGrip = null;
        if (head) {
            tornGrip = tear.headGrip();
            if (creeper == null) {
                draft.clutch(tear.headTear, struggleTime);
                draft.kneel(tear.bodyDrop);
            } else {
                CreeperHold.kick(draft.rotation, tear.headTear);
                creeper.swollen(tornGrip);
            }
        } else if (tear.limb != null && !tear.snapped) {
            Quaternionf stump = draft.idleTurn(tear.limb).slerp(pulled(tear, now), tear.grip);
            Quaternionf piece = draft.pose(tear.limbTear, stump);
            tornGrip = grip(held, tear.limb, piece, tear.limbTear.stretch()).add(tear.limbTear.offset());
            joint = joint(held, tear.limb, stump).add(new Vector3f(tear.limbTear.offset()).mul(0.5F));
        } else if (tear.limb != null) {
            // Gone: what is left of it springs back from the pull. A stump turns by a share of the limb's own turn.
            int i = tear.limb.ordinal();
            Vector3f rest = new Vector3f(draft.rotation[i]).mul(GoreTuning.STUMP_SWING);
            Quaternionf stump = tear.limbTear.stumpAfterSnap(tear.snapStump, new Quaternionf().rotationZYX(rest.z, rest.y, rest.x));
            draft.rotation[i] = stump.getEulerAnglesZYX(new Vector3f()).div(GoreTuning.STUMP_SWING);
            joint = joint(held, tear.limb, stump);
        }
        // The hands, in the held player's model pixels.
        Vector3f[] handHeld = new Vector3f[LIMBS];
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            // The grabber's right hand holds the held player's left side, facing them.
            float side = arm.isRight() ? 1.0F : -1.0F;
            Vector3f ribs = creeper != null ? creeper.side(arm) : ribs(arm, held);
            if (tear.limb != null && arm == tear.hand) ribs = tear.hand(ribs, tornGrip);
            else if (tear.limb != null) {
                Vector3f bracing = bracingHand(tear.limb, side).add(0.0F, head ? neck.y() : 0.0F, 0.0F);
                if (LimbBodies.build(held) == LimbBuild.WARDEN) bracing.set(side * 6, head ? -9 : tear.limb.isArm() ? -4 : 9, -4);
                ribs.lerp(creeper != null ? creeper.swollen(bracing) : bracing, tear.brace);
            }
            handHeld[arm.ordinal()] = ribs;
        }

        // The arms grow as they reach out for the body, the body coming out with them.
        float armScale = armScale(lift);
        // Never further than the grabber's arms reach: the body comes closer instead (once lifted: on the
        // way up, the hands are still reaching).
        HeldFrame frame = new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, jolt, tiltPivot, tilt);
        Vec3 pulledIn = pullIn(frame, grabberFrame, handHeld, armScale, grabberScale);
        frame = new HeldFrame(feet.add(pulledIn).add(liftOffset), yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, jolt, tiltPivot, tilt);

        GrabScene scene = new GrabScene(true, frame, hold.fresh ? lift : 1.0F, cameraRoll(tear, now) + (creeper != null ? creeper.viewRoll(now) : 0.0F), armScale);
        System.arraycopy(draft.posed, 0, scene.posed, 0, LIMBS);
        System.arraycopy(draft.rotation, 0, scene.rotation, 0, LIMBS);
        System.arraycopy(draft.stretch, 0, scene.stretch, 0, LIMBS);
        float grip = hold.fresh ? smooth((now - hold.start) / GrabAnimationTuning.LIFT_TICKS) : 1.0F;
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            Vec3 target = frame.toWorld(handHeld[arm.ordinal()]);
            // Nor closer than the elbow can fold (the hand coming back past the shoulder).
            Vec3 shoulder = grabberFrame.toWorld(arm.pivot());
            double closest = TwoBoneIk.minReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale * GrabAnimationTuning.FOLD_MARGIN;
            double distance = target.distanceTo(shoulder);
            if (distance < closest && distance > 1.0E-4) target = shoulder.add(target.subtract(shoulder).scale(closest / distance));
            // Nor further than the arm reaches, should pulling the body in have fallen short.
            double farthest = TwoBoneIk.maxReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale;
            if (distance > farthest) target = shoulder.add(target.subtract(shoulder).scale(farthest / distance));
            scene.handTarget[arm.ordinal()] = target;
            scene.handWeight[arm.ordinal()] = grip;
            scene.handModel[arm.ordinal()] = grabberFrame.toModel(target);
        }
        if (tear.limb != null) scene.tearingHand = tear.hand;
        scene.brace = brace;
        if (tear.hand != null) scene.rightFootFirst = !tear.hand.isRight();
        if (head) {
            placeHead(scene, tear, frame, handHeld, now, LimbBodies.build(held).headMiddle());
            scene.headTear = tear.headTear;
            scene.grabberTurn = tear.grabberTurn;
        }
        if (tear.limbTear != null) {
            scene.limbTear = tear.limbTear;
            scene.limbTearPoint = frame.toWorld(joint);
            if (tear.snapped) {
                if (LimbBodies.build(held) == LimbBuild.WARDEN || fr.nolimbsleft.limb.HostileRig.of(held) != null) scene.snappedPivot = LimbBodies.pivot(held, tear.limb);
                scene.snappedTurn = tear.snapRotation;
                scene.snappedOffset = tear.snapOffset;
            }
            scene.agony(tear.limbTear, now);
        }
        return scene;
    }

    /** {@code limb}'s turn as it is posed so far. */
    private Quaternionf idleTurn(Limb limb) {
        Vector3f angles = rotation[limb.ordinal()];
        return new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
    }

    /** Poses the limb of {@code tear}, what holds it to the body turned by {@code stump}; returns the limb's own turn. */
    Quaternionf pose(LimbTear tear, Quaternionf stump) {
        int i = tear.limb().ordinal();
        Quaternionf piece = tear.pieceTurn(stump);
        rotation[i] = piece.getEulerAnglesZYX(new Vector3f());
        stretch[i] = tear.stretch();
        posed[i] = true;
        return piece;
    }

    /** Let go in the middle of a limb's tear, the limb goes back into its joint as the arms do ({@code letGo}, 1 down to 0). */
    private void limbBack(GrabClient.Hold hold, BodyKind kind, float letGo) {
        limbTear = new LimbTear(hold.releasedTear, kind, hold.releasedTearFor * letGo, -1.0F);
        Quaternionf pulled = new Quaternionf().rotationTo(DOWN, GrabGeometry.pullDirection(hold.releasedTear));
        pose(limbTear, idleTurn(hold.releasedTear).slerp(pulled, limbTear.grip));
    }

    /** Let go in the middle of a head's tear, the head goes back onto its neck as the arms do ({@code letGo}, 1 down to 0). */
    private void headBack(GrabClient.Hold hold, BodyKind kind, NeckPlaces.Neck neck, float letGo, float now) {
        Tear tear = Tear.headOn(new HeadTear(kind, hold.releasedTearFor * letGo, -1.0F), neck, now);
        headTear = tear.headTear;
        headOffset = tear.headPivot.sub(0.0F, neck.y(), 0.0F);
        headTurn = tear.headTurn;
        headWeight = tear.grip;
    }

    /**
     * The arms of a body whose head is being pulled off reach up beside it for the hand, one then the other
     * losing hold; once it is off, they and the legs jerk with each heave of the spine.
     */
    private void clutch(HeadTear tear, float time) {
        float jerk = GrabAnimationTuning.HEAVE_JERK * tear.limp * HeadTear.dampedSwing(tear.sinceGive(), GrabAnimationTuning.GIVE_RECOIL_PERIOD);
        for (Limb limb : Limb.LIMBS) {
            float side = limb.isRight() ? 1.0F : -1.0F;
            Vector3f angles = rotation[limb.ordinal()];
            if (limb.isArm()) {
                float phase = limb.isRight() ? 0.0F : 0.45F;
                float weight = tear.clutch * (0.78F + 0.22F * Mth.sin(Mth.TWO_PI * (time / 15.0F + phase)));
                float tremble = GrabAnimationTuning.CLUTCH_TREMBLE * wave(time, limb.isRight() ? 0.9F : 1.1F);
                angles.lerp(new Vector3f((GrabAnimationTuning.CLUTCH_PITCH + tremble) * Mth.DEG_TO_RAD, 0.0F,
                        side * (GrabAnimationTuning.CLUTCH_SPREAD + 0.4F * tremble) * Mth.DEG_TO_RAD), weight);
                angles.z += side * jerk * Mth.DEG_TO_RAD;
            } else {
                angles.x += 0.6F * side * jerk * Mth.DEG_TO_RAD;
            }
        }
    }

    /** Let down by {@code drop} (model pixels) further than its feet are off the ground, the body sinks on its knees, its legs folding under it. */
    private void kneel(float drop) {
        double lifted = (GrabGeometry.longArms() ? GrabTuning.LONG_ARMS_HOLD_HEIGHT : GrabTuning.HOLD_HEIGHT) / Limb.PIXEL;
        float under = (float) Math.max(0.0, drop - lifted);
        if (under <= 0.0F) return;
        float fold = (float) Math.acos(Math.max(0.0F, 1.0F - under / GrabAnimationTuning.LEG_LENGTH));
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) {
            Vector3f angles = rotation[leg.ordinal()];
            angles.x = Math.max(angles.x, fold);
        }
    }

    /** The pain of a limb's tear throws the held body's head back, away from the wound, tossing. */
    private void agony(LimbTear tear, float now) {
        float side = tear.limb().isRight() ? 1.0F : -1.0F;
        headOffset = new Vector3f();
        headTurn = new Quaternionf().rotationX(-GrabAnimationTuning.AGONY_BACK + 0.5F * GrabAnimationTuning.AGONY_TOSS * wave(now, 0.31F))
                .rotateZ(side * GrabAnimationTuning.AGONY_ROLL + GrabAnimationTuning.AGONY_TOSS * wave(now, 0.23F));
        headWeight = tear.agony;
    }

    /** Where the grabber's {@code arm} holds the body hanging, on its ribs (held player's model pixels). */
    private static Vector3f ribs(Limb arm, @Nullable LivingEntity held) {
        // The grabber's right hand holds the held player's left side, facing them.
        float side = arm.isRight() ? 1.0F : -1.0F;
        if (LimbBodies.build(held) == LimbBuild.WARDEN) return new Vector3f(side * 8, 3, -4);
        return new Vector3f(side * GrabAnimationTuning.TORSO_GRIP_SIDE, GrabAnimationTuning.TORSO_GRIP_Y, GrabAnimationTuning.TORSO_GRIP_DEPTH);
    }

    /** Where the hand that does not pull pushes on the body (held player's model pixels), on its {@code side}. */
    private static Vector3f bracingHand(Limb torn, float side) {
        if (torn.isHead()) {
            return new Vector3f(side * GrabAnimationTuning.BRACE_SHOULDER_X, GrabAnimationTuning.BRACE_SHOULDER_Y, GrabAnimationTuning.BRACE_FRONT);
        }
        return torn.isArm()
                ? new Vector3f(side * GrabAnimationTuning.BRACE_CHEST_X, GrabAnimationTuning.BRACE_CHEST_Y, GrabAnimationTuning.BRACE_FRONT)
                : new Vector3f(side * GrabAnimationTuning.BRACE_HIP_X, GrabAnimationTuning.BRACE_HIP_Y, GrabAnimationTuning.BRACE_FRONT);
    }

    /** The middle of where {@code limb} is torn, what is left of it turned by {@code stump} (held player's model pixels). */
    private static Vector3f joint(@Nullable LivingEntity held, Limb limb, Quaternionf stump) {
        if (LimbBodies.build(held) == LimbBuild.WARDEN) {
            return stump.transform(new Vector3f(WardenBody.axis(limb), LimbBuild.WARDEN.tearY(limb), 0)).add(WardenBody.pivot(limb));
        }
        return stump.transform(new Vector3f(limb.axisX(false), limb.tearY(), 0.0F)).add(LimbBodies.pivot(held, limb));
    }

    /**
     * The head of a head tear, in the scene: still on, its pull (for the model to pose); torn off, in the
     * tearing hand: placed from where the hand grips it, moved as far as the hand had to be (out of reach,
     * or folded too close), so that the hand is always on it.
     */
    private static void placeHead(GrabScene scene, Tear tear, HeldFrame frame, Vector3f[] handHeld, float now, float middle) {
        if (!tear.snapped) {
            scene.headOffset = new Vector3f(tear.headPivot).sub(0.0F, tear.neck.y(), 0.0F);
            scene.headTurn = new Quaternionf(tear.headTurn);
            scene.headWeight = tear.grip;
            return;
        }
        if (tear.thrown && tear.sinceThrow > GrabAnimationTuning.HEAD_HOLD_WAIT) return;
        Vector3f hand = handHeld[tear.hand.ordinal()];
        Vector3f pivot = new Vector3f(hand).sub(tear.headTurn.transform(tear.gripPoint()));
        Vec3 correction = scene.handTarget[tear.hand.ordinal()].subtract(frame.toWorld(hand));
        Vec3 center = frame.toWorld(tear.headTurn.transform(new Vector3f(0, middle, 0)).add(pivot)).add(correction);
        Quaternionf turn = frame.rotation(new Quaternionf()).mul(FLIP).mul(tear.headTurn).mul(FLIP);
        scene.heldHead = new HeadPlacement(center, turn, frame.scale(), middle);
        scene.headGrip = scene.heldHead.toWorld(tear.gripPoint());
    }

    /**
     * A split, {@code now}: the body set down under where it is held ({@code liftedFeet}), standing,
     * its head facing the grabber; both hands go from its ribs to either side of its skull and
     * pull the halves apart as {@link SplitPose} bends them, letting go as they come apart.
     */
    private static GrabScene split(GrabClient.Hold hold, @Nullable LivingEntity held, float now, Vec3 grabberFeet, float grabberYaw, float grabberScale,
                                   BodyFrame grabberFrame, float heldScale, float struggleTime, float yaw, Vec3 liftedFeet, float[] tilt) {
        float t = now - hold.splitStart;
        float lower = smooth(t / GrabTuning.SPLIT_LOWER_TICKS);
        float grip = smooth((t - GrabTuning.SPLIT_LOWER_TICKS) / GrabTuning.SPLIT_REACH_TICKS);
        float windupStart = GrabTuning.SPLIT_LOWER_TICKS + GrabTuning.SPLIT_REACH_TICKS;
        float sinceTear = t - GrabTuning.SPLIT_TEAR_TICK;
        SplitTear tear = SplitTear.at(sinceTear);
        boolean tearing = sinceTear > 0.0F && t < GrabTuning.SPLIT_APART_TICK;
        float squeeze = Mth.sin(Mth.HALF_PI * smooth((t - windupStart) / GrabTuning.SPLIT_WINDUP_TICKS))
                * (1.0F - smooth(Math.max(0.0F, sinceTear) / GrabAnimationTuning.SPLIT_SQUEEZE_TICKS));
        float shift = held == null ? 0.0F : LimbBodies.torsoTop(held);
        boolean warden = LimbBodies.build(held) == LimbBuild.WARDEN;
        SplitPose split = SplitMotion.pose(t, hold.heldId, shift, Math.min(SplitPose.TOP, NeckPlaces.of(held).crown()),
                warden ? WardenBody.TORSO_HEIGHT : fr.nolimbsleft.limb.HostileRig.of(held) != null
                        ? LimbBodies.pivot(held, Limb.LEFT_LEG).y() - shift : SplitPose.CROTCH);

        // From where it was drawn hanging, within the grabber's reach, to the ground under where it is held.
        float tiltPivot = HeldFrame.heightOf(GrabAnimationTuning.TORSO_GRIP_Y);
        Vector3f[] hanging = new Vector3f[LIMBS];
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) hanging[arm.ordinal()] = ribs(arm, held);
        Vec3 pulledIn = pullIn(new HeldFrame(liftedFeet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], tiltPivot, tilt),
                grabberFrame, hanging, armScale(1.0F), grabberScale);
        Vec3 ground = new Vec3(liftedFeet.x, grabberFeet.y, liftedFeet.z);
        Vec3 feet = liftedFeet.add(pulledIn).lerp(ground, lower);
        float yawToGrabber = GrabGeometry.heldYaw(grabberYaw);
        yaw = Mth.rotLerp(lower, yaw, yawToGrabber);
        float[] settled = {tilt[0] * (1.0F - lower), tilt[1] * (1.0F - lower)};

        GrabScene draft = new GrabScene(true, new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], tiltPivot, settled),
                1.0F, 0.0F, 1.0F);
        float tension = tearing ? 0.4F + 0.6F * tear.strain() : 0.0F;
        float limp = SplitMotion.limp(t);
        for (Limb limb : Limb.LIMBS) {
            draft.idle(limb, struggleTime, 1.0F + (GrabAnimationTuning.STRUGGLE_IN_TENSION - 1.0F) * tension * (1.0F - limp), settled[1], settled[0], limp);
            SplitMotion.limb(limb, split, shift, draft.rotation[limb.ordinal()]);
        }
        split.restOnGround(draft.rotation, limb -> held == null || LimbPresence.isPresent(held, limb));

        Vector3f[] handHeld = new Vector3f[LIMBS];
        float letGo = 1.0F - smooth((t - GrabTuning.SPLIT_APART_TICK) / GrabAnimationTuning.SPLIT_LET_GO_TICKS);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            // The grabber's right hand on the held body's left half.
            float side = arm.isRight() ? 1.0F : -1.0F;
            float x = side * ((warden ? 8 : GrabAnimationTuning.SPLIT_GRIP_SIDE) - GrabAnimationTuning.SPLIT_SQUEEZE * squeeze);
            float slip = GrabAnimationTuning.SPLIT_SLIP * SplitMotion.slip(arm, t);
            Vector3f skull = split.place(side, x, GrabAnimationTuning.SPLIT_GRIP_Y + shift - slip, -0.4F * slip, new Vector3f());
            Vector3f hand = ribs(arm, held).lerp(skull, grip);
            float arc = GrabAnimationTuning.REACH_ARC * Mth.sin(Mth.PI * grip);
            handHeld[arm.ordinal()] = hand.add(side * arc, -0.5F * arc, -0.5F * arc);
        }

        // Shrinking back as they let go: at their own length once they hang free.
        float armScale = armScale(letGo);
        HeldFrame frame = new HeldFrame(feet, yaw, heldScale, GoreTuning.JOLT_PIVOT_HEIGHT, new float[2], tiltPivot, settled);

        float kick = GrabAnimationTuning.SPLIT_CAMERA_GIVE * kick(tear.sinceGive())
                + GrabAnimationTuning.SPLIT_CAMERA_LAND * (kick(t - SplitMotion.impact(1.0F, hold.heldId)) - kick(t - SplitMotion.impact(-1.0F, hold.heldId)));
        GrabScene scene = new GrabScene(true, frame, 1.0F, tension * GrabAnimationTuning.CAMERA_TENSION_ROLL * wave(now, 1.3F) + kick, armScale);
        System.arraycopy(draft.posed, 0, scene.posed, 0, LIMBS);
        System.arraycopy(draft.rotation, 0, scene.rotation, 0, LIMBS);
        System.arraycopy(draft.stretch, 0, scene.stretch, 0, LIMBS);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
            Vec3 target = frame.toWorld(handHeld[arm.ordinal()]);
            Vec3 shoulder = grabberFrame.toWorld(arm.pivot());
            double closest = TwoBoneIk.minReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale * GrabAnimationTuning.FOLD_MARGIN;
            double farthest = TwoBoneIk.maxReach(arm, arm.axisX(false), armScale) * Limb.PIXEL * grabberScale;
            double distance = target.distanceTo(shoulder);
            if (distance < closest && distance > 1.0E-4) target = shoulder.add(target.subtract(shoulder).scale(closest / distance));
            if (distance > farthest) target = shoulder.add(target.subtract(shoulder).scale(farthest / distance));
            scene.handTarget[arm.ordinal()] = target;
            scene.handWeight[arm.ordinal()] = letGo;
            scene.handModel[arm.ordinal()] = grabberFrame.toModel(target);
        }
        // The head faces the grabber, straight: the cut runs down its middle.
        scene.headOffset = new Vector3f();
        scene.headTurn = new Quaternionf();
        scene.headWeight = lower;
        scene.split = split;
        scene.splitTear = frame.toWorld(new Vector3f(0.0F, Math.min(split.hinge(), split.crotch() - 0.5F), -GrabAnimationTuning.SPLIT_TEAR_FRONT));
        return scene;
    }

    /** The view's kick {@code since} ticks after a shock (0 before): a damped swing. */
    static float kick(float since) {
        if (since < 0.0F || since > GrabAnimationTuning.CAMERA_SNAP_TICKS) return 0.0F;
        return smooth(2.0F * since) * (float) Math.exp(-3.0F * since / GrabAnimationTuning.CAMERA_SNAP_TICKS) * Mth.sin(Mth.PI * since / 2.5F + 0.6F);
    }

    /**
     * How far to bring the held body towards the grabber (world) for both hands to be within reach:
     * straight towards the grabber's shoulders, by the least distance that does it for both. A continuous
     * function of the hold, unlike correcting arm by arm: once the arms grow long and the body hangs far
     * out, the corrections are large and a step-by-step fix jumped from one frame to the next.
     */
    static Vec3 pullIn(HeldFrame frame, BodyFrame grabberFrame, Vector3f[] handHeld, float armScale, float grabberScale) {
        Limb[] arms = {Limb.RIGHT_ARM, Limb.LEFT_ARM};
        Vec3[] shoulders = new Vec3[arms.length];
        Vec3[] targets = new Vec3[arms.length];
        for (int a = 0; a < arms.length; a++) {
            shoulders[a] = grabberFrame.toWorld(arms[a].pivot());
            targets[a] = frame.toWorld(handHeld[arms[a].ordinal()]);
        }
        Vec3 towards = shoulders[0].add(shoulders[1]).subtract(targets[0].add(targets[1])).scale(0.5);
        if (towards.lengthSqr() < 1.0E-8) return Vec3.ZERO;
        Vec3 direction = towards.normalize();
        double pull = 0.0;
        for (int a = 0; a < arms.length; a++) {
            double reach = TwoBoneIk.maxReach(arms[a], arms[a].axisX(false), armScale) * Limb.PIXEL * grabberScale * GrabAnimationTuning.ARM_REACH_SHARE;
            Vec3 fromShoulder = targets[a].subtract(shoulders[a]);
            if (fromShoulder.lengthSqr() <= reach * reach) continue;
            // |fromShoulder + s * direction| = reach, the nearer root; never nearer than the closest it gets on that line.
            double along = fromShoulder.dot(direction);
            double discriminant = along * along - fromShoulder.lengthSqr() + reach * reach;
            pull = Math.max(pull, -along - Math.sqrt(Math.max(0.0, discriminant)));
        }
        return direction.scale(pull);
    }

    /** The torn limb pulled out along its pull, shaking with the tension at {@code time}. */
    private static Quaternionf pulled(Tear tear, float time) {
        float shake = GrabAnimationTuning.SHAKE_DEGREES * tear.tension * Mth.DEG_TO_RAD;
        return new Quaternionf().rotationTo(DOWN, GrabGeometry.pullDirection(tear.limb))
                .rotateLocalX(wave(time, 3.1F) * shake)
                .rotateLocalZ(wave(time, 3.7F) * shake);
    }

    /** Where the tearing hand's end holds {@code limb} turned by {@code rotation} and stretched (model pixels): on its grabber side. */
    private static Vector3f grip(@Nullable LivingEntity held, Limb limb, Quaternionf rotation, float stretch) {
        if (LimbBodies.build(held) == LimbBuild.WARDEN) {
            return rotation.transform(new Vector3f(WardenBody.axis(limb), GrabGeometry.gripLength(limb) * stretch, 0))
                    .add(WardenBody.pivot(limb)).add(0, 0, limb.isArm() ? -4 : -3);
        }
        return rotation.transform(new Vector3f(limb.axisX(false), GrabGeometry.gripLength(limb) * stretch, 0.0F))
                .add(LimbBodies.pivot(held, limb)).add(0.0F, 0.0F, -GrabAnimationTuning.LIMB_GRIP_FRONT);
    }

    /**
     * {@code limb} dangling (legs) or thrashing (arms), {@code struggle} times as hard, the legs hanging
     * straight down whatever the body's tilt ({@code pitch} and {@code roll}, degrees); {@code limp} (0 to
     * 1) of the way to a headless body's.
     */
    private void idle(Limb limb, float time, float struggle, float pitch, float roll, float limp) {
        int i = limb.ordinal();
        float side = limb.isRight() ? 1.0F : -1.0F;
        float phase = limb.ordinal() * 0.37F + (limb.isRight() ? 0.0F : 0.5F);
        float x;
        float z;
        // Headless, the arms drop and the legs hang, only twitching.
        float alive = Mth.lerp(limp, 1.0F, GrabAnimationTuning.LIMP_TWITCH);
        if (limb.isArm()) {
            float thrash = GrabAnimationTuning.ARM_THRASH * struggle * alive * Mth.sin(Mth.TWO_PI * (time / GrabAnimationTuning.ARM_THRASH_PERIOD + phase));
            x = Mth.lerp(limp, GrabAnimationTuning.ARM_RAISE, GrabAnimationTuning.ARM_LIMP_RAISE) + thrash;
            z = side * (Mth.lerp(limp, GrabAnimationTuning.ARM_SPREAD, GrabAnimationTuning.ARM_LIMP_SPREAD) + 0.4F * thrash);
        } else {
            float kick = GrabAnimationTuning.LEG_KICK * struggle * alive * Mth.sin(Mth.TWO_PI * (time / GrabAnimationTuning.LEG_KICK_PERIOD + phase));
            x = GrabAnimationTuning.LEG_HANG_PITCH + kick + pitch * GrabAnimationTuning.LEG_SWING_SHARE;
            z = side * GrabAnimationTuning.LEG_SPREAD - roll * GrabAnimationTuning.LEG_SWING_SHARE;
        }
        rotation[i] = new Vector3f(x * Mth.DEG_TO_RAD, 0.0F, z * Mth.DEG_TO_RAD);
        stretch[i] = 1.0F;
        posed[i] = true;
    }

    static boolean headless(@Nullable LivingEntity held) {
        return held != null && !LimbPresence.isPresent(held, Limb.HEAD);
    }

    /** Which way to turn the held body so that the torn limb's shoulder or hip goes with the pull. */
    private static float twistSign(Limb limb, Vec3 feet, float yaw, float scale) {
        Vec3 pull = GrabGeometry.toWorldDirection(new BodyFrame(feet, yaw, scale), GrabGeometry.pullDirection(limb));
        Vec3 left = new BodyFrame(feet, yaw - 1.0F, scale).toWorld(limb.pivot());
        Vec3 right = new BodyFrame(feet, yaw + 1.0F, scale).toWorld(limb.pivot());
        return right.subtract(left).dot(pull) >= 0 ? 1.0F : -1.0F;
    }

    private static float cameraRoll(Tear tear, float now) {
        float roll = tear.tension * GrabAnimationTuning.CAMERA_TENSION_ROLL * wave(now, 1.3F);
        if (tear.snapped && tear.sinceSnap < GrabAnimationTuning.CAMERA_SNAP_TICKS) {
            float t = tear.sinceSnap;
            roll += GrabAnimationTuning.CAMERA_SNAP_ROLL * (float) Math.exp(-3.0F * t / GrabAnimationTuning.CAMERA_SNAP_TICKS)
                    * Mth.sin(Mth.PI * t / 2.5F + 0.6F);
        }
        float t = tear.limbTear != null && !tear.snapped ? tear.limbTear.sinceGive() : tear.headTear != null ? tear.headTear.sinceGive() : Float.MAX_VALUE;
        if (t < GrabAnimationTuning.CAMERA_SNAP_TICKS && !(tear.snapped && t >= tear.sinceSnap)) {
            roll += GrabAnimationTuning.CAMERA_GIVE_ROLL * (float) Math.exp(-3.0F * t / GrabAnimationTuning.CAMERA_SNAP_TICKS)
                    * Mth.sin(Mth.PI * t / 2.5F);
        }
        return roll;
    }

    /**
     * Where {@code player} faces this frame. Vanilla's {@code getViewYRot} blends the last two ticks'
     * yaws straight, not the short way round: when another player's yaw is set across the wrap (a
     * teleport, a turn past 180), one frame faces the opposite way, and the held body with it.
     */
    public static float viewYaw(Player player, float partialTick) {
        return player == Minecraft.getInstance().player ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yRotO, player.getYRot());
    }

    /** How far the first-person body of {@code player} is drawn from their place (zero for anyone else, or in third person). */
    static Vec3 viewShift(Player player) {
        return player == Minecraft.getInstance().player ? BodyView.shift() : Vec3.ZERO;
    }

    /** Whether the frame is seen through {@code body}'s own eyes. */
    static boolean isOwnEyes(LivingEntity body) {
        Minecraft mc = Minecraft.getInstance();
        return body == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    /** Where the renderer puts {@code player}'s feet this frame (from {@code xOld}, which is not always {@code xo}). */
    static Vec3 drawnFeet(Entity player, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, player.xOld, player.getX()), Mth.lerp(partialTick, player.yOld, player.getY()),
                Mth.lerp(partialTick, player.zOld, player.getZ()));
    }

    /** A smooth wobble between -1 and 1, at {@code rate} times the shake's frequency. */
    static float wave(float time, float rate) {
        float t = Mth.TWO_PI * GrabAnimationTuning.SHAKE_FREQUENCY * rate * time;
        return 0.6F * Mth.sin(t) + 0.4F * Mth.sin(1.93F * t + 1.1F);
    }

    /** 0 to 1 with no jump in speed at either end. */
    static float smooth(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    static float easeOut(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - x) * (1.0F - x);
    }

    /** Where a tear is at one moment. */
    private static final class Tear {
        @Nullable
        Limb limb;
        @Nullable
        Limb hand;
        /** How much the limb is gripped and pulled to the tearing pose (0 to 1). */
        float grip;
        float bodyDrag;
        /** A limb's (not the head's): how it holds and gives. */
        @Nullable
        LimbTear limbTear;
        /** The head's: how it holds and gives. */
        @Nullable
        HeadTear headTear;
        /** How far the held body is let down (pixels), how far the grabber braces (0 to 1) and turns with a throw (degrees). */
        float bodyDrop;
        float brace;
        float grabberTurn;
        /** How hard it is pulling (0 to 1), and the body's twist (0 to 1). */
        float tension;
        float twist;
        boolean snapped;
        float sinceSnap;
        /** After the snap: where the hand held the limb when it gave way (model pixels). */
        @Nullable
        Vector3f snapGrip;
        Quaternionf snapRotation = new Quaternionf();
        Quaternionf snapStump = new Quaternionf();
        @Nullable
        Vector3f snapOffset;
        /** Headless, how limp the body has gone (0 to 1). */
        float limp;
        /** A head: its pivot's move along its pull (model pixels), its turn, and after the throw, since when and where the hand gripped it then. */
        NeckPlaces.Neck neck = NeckPlaces.PLAYER;
        final Vector3f headPivot = new Vector3f();
        final Quaternionf headTurn = new Quaternionf();
        boolean thrown;
        float sinceThrow;
        @Nullable
        Vector3f throwGrip;

        static Tear at(GrabClient.Hold hold, BodyKind kind, NeckPlaces.Neck neck, float now, @Nullable LivingEntity held) {
            if (hold.tearing == null) return new Tear();
            if (hold.tearing == Limb.HEAD) return head(hold, kind, neck, now, true);
            if (Float.isNaN(hold.snapAt)) return limb(hold, new LimbTear(hold.tearing, kind, now - hold.tearStart, -1.0F));
            // From the moment it gave way, everything eases back from where it was then: no jump.
            float pulledFor = hold.snapAt - hold.tearStart;
            Tear tear = limb(hold, new LimbTear(hold.tearing, kind, pulledFor, Math.max(0.0F, now - hold.snapAt)));
            LimbTear before = new LimbTear(hold.tearing, kind, pulledFor, -1.0F);
            tear.snapped = true;
            tear.sinceSnap = now - hold.snapAt;
            tear.snapStump = pulled(limb(hold, before), hold.snapAt);
            tear.snapRotation = before.pieceTurn(tear.snapStump);
            tear.snapOffset = new Vector3f(before.offset());
            tear.snapGrip = grip(held, tear.limb, tear.snapRotation, before.stretch()).add(tear.snapOffset);
            return tear;
        }

        /** An arm's or a leg's tear, as {@code limbTear} has it. */
        private static Tear limb(GrabClient.Hold hold, LimbTear limbTear) {
            Tear tear = new Tear();
            tear.limb = hold.tearing;
            tear.hand = hold.hand;
            tear.limbTear = limbTear;
            tear.grip = limbTear.grip;
            tear.bodyDrag = limbTear.bodyDrag;
            tear.tension = limbTear.tension;
            tear.twist = limbTear.twist;
            tear.brace = limbTear.brace;
            return tear;
        }

        /**
         * The head's tear at {@code now} (on this client's clock: the snap is when it heard of it, the throw
         * as long after as on the server), the throw counted only if {@code withThrow}.
         */
        private static Tear head(GrabClient.Hold hold, BodyKind kind, NeckPlaces.Neck neck, float now, boolean withThrow) {
            boolean snapped = !Float.isNaN(hold.snapAt);
            // Held at its height should the snap be late.
            float pulledFor = snapped ? hold.snapAt - hold.tearStart : Math.min(now - hold.tearStart, GrabTuning.HEAD_SNAP_TICK);
            float sinceSnap = snapped ? Math.max(0.0F, now - hold.snapAt) : -1.0F;
            Tear tear = headOn(new HeadTear(kind, pulledFor, sinceSnap), neck, now);
            tear.limb = Limb.HEAD;
            tear.hand = hold.hand;
            if (!snapped) return tear;
            tear.snapped = true;
            tear.sinceSnap = sinceSnap;
            if (!GrabGeometry.longArms()) {
                // At arm's length the head is right before the grabber's eyes: held off to the hand's side.
                float aside = smooth(sinceSnap / GrabAnimationTuning.HEAD_ASIDE_TICKS) * GrabAnimationTuning.HEAD_ASIDE
                        + GrabAnimationTuning.HEAD_SWING_BACK * tear.headTear.swingBack;
                tear.headPivot.add(hold.hand.isRight() ? aside : -aside, 0.0F, 0.0F);
            }
            tear.grabberTurn = -GrabAnimationTuning.THROW_WIND_TURN * tear.headTear.swingBack;
            float throwAt = hold.snapAt + (GrabTuning.HEAD_THROW_TICK - GrabTuning.HEAD_SNAP_TICK);
            if (withThrow && now > throwAt) {
                tear.thrown = true;
                tear.sinceThrow = now - throwAt;
                tear.throwGrip = head(hold, kind, neck, throwAt, false).headGrip();
                float turned = Mth.lerp(easeOut(tear.sinceThrow / GrabTuning.HEAD_FOLLOW_TICKS), tear.grabberTurn, GrabAnimationTuning.THROW_TURN);
                tear.grabberTurn = turned * (1.0F - smooth((tear.sinceThrow - GrabTuning.HEAD_FOLLOW_TICKS) / GrabTuning.HEAD_RETURN_TICKS));
            }
            return tear;
        }

        /** The head, on a body whose neck is at {@code neck}, and the held body as {@code headTear} has them at {@code now}. */
        private static Tear headOn(HeadTear headTear, NeckPlaces.Neck neck, float now) {
            Tear tear = new Tear();
            tear.neck = neck;
            tear.headTear = headTear;
            tear.grip = headTear.grip;
            tear.bodyDrag = headTear.bodyDrag;
            tear.bodyDrop = headTear.bodyDrop;
            tear.brace = headTear.brace;
            tear.tension = headTear.tension;
            tear.limp = headTear.limp;
            float shake = GrabAnimationTuning.SHAKE_DEGREES * tear.tension * Mth.DEG_TO_RAD;
            float wobbleX = wave(now, 3.1F) * shake;
            float wobbleZ = wave(now, 3.7F) * shake;
            if (headTear.isSnapped()) {
                float since = headTear.sinceSnap();
                float swing = GrabAnimationTuning.HEAD_WOBBLE * smooth(since) * (float) Math.exp(-since / GrabAnimationTuning.HEAD_WOBBLE_DAMPING_TICKS);
                wobbleX += swing * Mth.sin(Mth.TWO_PI * since / GrabAnimationTuning.HEAD_WOBBLE_PERIOD);
                wobbleZ += 0.6F * swing * Mth.sin(Mth.TWO_PI * since / GrabAnimationTuning.HEAD_WOBBLE_PERIOD * 0.7F + 1.3F);
            }
            // Swung back away from the throw, which goes to the held body's left.
            tear.headPivot.set(GrabGeometry.pullDirection(Limb.HEAD)).mul(headTear.lift).add(0.0F, neck.y(), 0.0F)
                    .add(-GrabAnimationTuning.HEAD_SWING_BACK * headTear.swingBack,
                            headTear.sag + GrabAnimationTuning.HEAD_SWING_BACK_DOWN * headTear.swingBack, 0.0F);
            tear.headTurn.rotationY(headTear.wrench).rotateX(headTear.nod + wobbleX)
                    .rotateZ(wobbleZ - GrabAnimationTuning.HEAD_SWING_BACK_ROLL * headTear.swingBack);
            return tear;
        }

        /** The hand on its way from the ribs to its grip, rising off the body (outwards) on the way. */
        private Vector3f reaching(Vector3f ribs, @Nullable Vector3f limbGrip) {
            if (limbGrip == null) return ribs;
            Vector3f hand = new Vector3f(ribs).lerp(limbGrip, grip);
            float arc = GrabAnimationTuning.REACH_ARC * Mth.sin(Mth.PI * grip);
            return hand.add(Math.signum(limbGrip.x) * arc, -0.5F * arc, -0.5F * arc);
        }

        /**
         * Where the hand grips the head (its own pixels): on top of it; or, that being out of its reach (arms
         * of normal length, a tall body), by the jaw.
         */
        Vector3f gripPoint() {
            boolean low = !GrabGeometry.longArms() || neck.y() < GrabAnimationTuning.HIGH_NECK;
            return low ? new Vector3f(0.0F, GrabAnimationTuning.JAW_GRIP_Y, GrabAnimationTuning.JAW_GRIP_Z)
                    : new Vector3f(0.0F, neck.top() - GrabAnimationTuning.HEAD_GRIP_OVER, GrabAnimationTuning.HEAD_GRIP_Z);
        }

        /** Where the hand grips the head (held player's model pixels). */
        Vector3f headGrip() {
            return headTurn.transform(gripPoint()).add(headPivot);
        }

        /** The tearing hand (held player's model pixels): from the ribs to the limb, then on with the pull and back. */
        Vector3f hand(Vector3f ribs, @Nullable Vector3f limbGrip) {
            if (limb == Limb.HEAD) {
                if (!thrown) return reaching(ribs, limbGrip);
                float follow = GrabAnimationTuning.HEAD_FOLLOW_THROUGH * easeOut(sinceThrow / GrabTuning.HEAD_FOLLOW_TICKS);
                Vector3f out = new Vector3f(GrabGeometry.headThrowDirection()).mul(follow).add(throwGrip);
                return out.lerp(ribs, smooth((sinceThrow - GrabTuning.HEAD_FOLLOW_TICKS) / GrabTuning.HEAD_RETURN_TICKS));
            }
            if (!snapped) return reaching(ribs, limbGrip);
            float reach = GrabGeometry.longArms() ? GrabAnimationTuning.FOLLOW_THROUGH : GrabAnimationTuning.SHORT_FOLLOW_THROUGH;
            float follow = reach * easeOut(sinceSnap / GrabTuning.TEAR_FOLLOW_TICKS);
            Vector3f out = new Vector3f(GrabGeometry.pullDirection(limb)).mul(follow).add(snapGrip);
            return out.lerp(ribs, smooth((sinceSnap - GrabTuning.TEAR_FOLLOW_TICKS) / GrabTuning.TEAR_RETURN_TICKS));
        }
    }
}
