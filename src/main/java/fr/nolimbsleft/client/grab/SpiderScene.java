package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.gore.GoreTuning;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.pose.TwoBoneIk;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * {@link GrabScene} for a spider: held up by the thorax in front of the grabber, belly and face to them, bucking, its legs thrashing
 * each in its own time. A pair of legs is torn off one after the other: the hand takes the first, pulls it out as any limb
 * ({@link LimbTear}), and goes straight on to the second, quicker. The head is pulled off the front of the thorax, held up and thrown; it
 * has no spine, and the legs curl in. All that, its model apart, is told by the same fields as for any body; the legs and head by its
 * {@link SpiderPose}. As there, everything is a smooth function of time, the same on every client.
 */
final class SpiderScene {

    private static final Limb[] ARMS = {Limb.RIGHT_ARM, Limb.LEFT_ARM};
    private static final Vector3f DOWN = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final float TILT_PIVOT = HeldFrame.heightOf(SpiderBody.THORAX.y());
    /** The jolt's pivot, as {@link HeldFrame} has it: a mob's model is drawn without the player's own scale. */
    private static final float JOLT_PIVOT = GoreTuning.JOLT_PIVOT_HEIGHT * Limb.PIXEL * 16.0F;

    private final GrabClient.Hold hold;
    private final LivingEntity spider;
    private final BodyKind kind;
    private final float now;
    private final SpiderPose pose = new SpiderPose();
    /** What is being torn off, and how hard: pulling and trembling, the grabber braced (0 to 1). */
    private float tension;
    private float brace;
    /** Headless, how far the legs have curled in (0 to 1), and how much alive it still is. */
    private float curl;
    private float alive = 1.0F;
    private float grabberTurn;
    private float cameraKick;
    /** How far the body is dragged by the pull (model pixels, its own space) and let down (world pixels). */
    private final Vector3f drag = new Vector3f();
    private float drop;
    private float twist;
    /** The tearing hand, in the spider's model pixels, from where the other holds it ({@code ribs}); null: nothing is torn. */
    @Nullable
    private Vector3f tearingHand;
    @Nullable
    private Vector3f joint;

    private SpiderScene(GrabClient.Hold hold, LivingEntity spider, float now) {
        this.hold = hold;
        this.spider = spider;
        this.now = now;
        kind = TearEffects.kindOf(spider);
    }

    static GrabScene compute(GrabClient.Hold hold, Player grabber, LivingEntity spider, float partialTick) {
        return new SpiderScene(hold, spider, GrabClient.time(partialTick)).compute(grabber, partialTick);
    }

    private GrabScene compute(Player grabber, float partialTick) {
        Vec3 grabberFeet = GrabScene.drawnFeet(grabber, partialTick);
        float grabberYaw = GrabScene.viewYaw(grabber, partialTick);
        float grabberScale = grabber.getScale();
        float scale = LimbBodies.frameScale(spider);
        if (hold.isReleased()) return released(grabber, grabberFeet, grabberYaw, grabberScale, scale, partialTick);

        float lift = hold.fresh ? GrabScene.smooth((now - hold.start) / GrabAnimationTuning.LIFT_TICKS) : 1.0F;
        if (GrabScene.headless(spider) && hold.tearing != Limb.HEAD) {
            curl = 1.0F;
            alive = 0.0F;
        }
        if (hold.tearing == Limb.HEAD) head();
        else if (hold.tearing != null) legs();
        else for (int leg = 0; leg < SpiderBody.LEGS; leg++) idle(leg);
        if (hold.tearing != Limb.HEAD) toss();

        float shake = tension * GrabAnimationTuning.SHAKE_PIXELS;
        float buck = alive * (1.0F + 0.5F * tension);
        float time = now + hold.phaseSeed;
        float side = hold.tearing == null || hold.tearing.isHead() ? 0.0F : hold.tearing.isRight() ? 1.0F : -1.0F;
        float[] tilt = {
                hold.swingRoll(partialTick) + buck * SpiderAnimationTuning.BUCK_ROLL * wave(time, SpiderAnimationTuning.BUCK_ROLL_PERIOD, 0.3F)
                        + side * SpiderAnimationTuning.LEG_LEAN * twist + GrabScene.wave(now, 2.9F) * GrabAnimationTuning.SHAKE_DEGREES * tension,
                GrabGeometry.spiderPitch() + hold.swingPitch(partialTick) + buck * SpiderAnimationTuning.BUCK_PITCH * wave(time, SpiderAnimationTuning.BUCK_PITCH_PERIOD, 0.0F)};
        tilt[0] *= lift;
        tilt[1] *= lift;
        float yaw = Mth.rotLerp(lift, hold.liftFromYaw, GrabGeometry.heldYaw(grabberYaw)) + side * SpiderAnimationTuning.LEG_TWIST * twist;
        float[] jolt = new float[2];
        TearEffects.jolt(spider.getId(), spider.tickCount + partialTick, jolt);

        double pixel = Limb.PIXEL * scale;
        Vec3 feet = GrabGeometry.heldFeet(grabberFeet, grabberYaw, grabberScale, spider)
                .add(0.0, pixel * (buck * SpiderAnimationTuning.BUCK_LIFT * wave(time, SpiderAnimationTuning.BUCK_PITCH_PERIOD / 2.0F, 0.6F) - drop), 0.0);
        HeldFrame still = new HeldFrame(feet, yaw, scale, JOLT_PIVOT, jolt, TILT_PIVOT, tilt);
        drag.add(GrabScene.wave(now, 1.0F) * shake, GrabScene.wave(now, 1.7F) * shake * 0.6F, GrabScene.wave(now, 2.3F) * shake);
        feet = feet.add(still.toWorld(drag).subtract(still.toWorld(new Vector3f())));

        // The hands, in the spider's model pixels.
        Vector3f[] hands = new Vector3f[Limb.values().length];
        for (Limb arm : ARMS) {
            boolean tearing = tearingHand != null && arm == hold.hand;
            hands[arm.ordinal()] = tearing ? tearingHand : grip(arm).lerp(bracing(arm), brace);
        }
        float armScale = GrabScene.armScale(lift);
        BodyFrame grabberFrame = grabberFrame(grabber, grabberFeet, grabberYaw, grabberScale, brace(grabber, partialTick));
        HeldFrame frame = new HeldFrame(feet, yaw, scale, JOLT_PIVOT, jolt, TILT_PIVOT, tilt);
        Vec3 pulledIn = GrabScene.pullIn(frame, grabberFrame, hands, armScale, grabberScale);
        double nearest = SpiderAnimationTuning.SHORT_PULL_IN * grabberScale;
        if (!GrabGeometry.longArms() && pulledIn.length() > nearest) pulledIn = pulledIn.normalize().scale(nearest);
        frame = new HeldFrame(feet.add(pulledIn).add(hold.liftFrom.scale(1.0F - lift)), yaw, scale, JOLT_PIVOT, jolt, TILT_PIVOT, tilt);

        GrabScene scene = new GrabScene(true, frame, lift, tension * GrabAnimationTuning.CAMERA_TENSION_ROLL * GrabScene.wave(now, 1.3F) + cameraKick, armScale);
        for (Limb arm : ARMS) {
            Vec3 target = withinReach(grabberFrame, arm, frame.toWorld(hands[arm.ordinal()]), armScale, grabberScale);
            scene.handTarget[arm.ordinal()] = target;
            scene.handWeight[arm.ordinal()] = lift;
            scene.handModel[arm.ordinal()] = grabberFrame.toModel(target);
        }
        if (tearingHand != null) {
            scene.tearingHand = hold.hand;
            scene.rightFootFirst = !hold.hand.isRight();
        }
        scene.brace = brace(grabber, partialTick);
        scene.grabberTurn = grabberTurn;
        if (hold.tearing != null && !hold.tearing.isHead()) {
            LimbTear second = pose.tears[1];
            scene.limbTear = second != null ? second : pose.tears[0];
            if (joint != null) scene.limbTearPoint = frame.toWorld(joint);
        }
        scene.headTear = pose.headTear;
        if (pose.headInHand) scene.heldHead = pose.head(frame, SeveredLimb.HEAD_CENTER);
        return with(scene, scale);
    }

    /** {@code scene}, of this spider drawn {@code scale} times a player's size. */
    private GrabScene with(GrabScene scene, float scale) {
        scene.spider = pose;
        scene.tiltScale = scale / spider.getScale();
        return scene;
    }

    // --- Let go ---

    /** Let go: it drops out of the hands, righting itself, the arms coming back; a leg or a head half torn off goes back into its joint. */
    private GrabScene released(Player grabber, Vec3 grabberFeet, float grabberYaw, float grabberScale, float scale, float partialTick) {
        float letGo = 1.0F - GrabScene.smooth((now - hold.releasedAt) / GrabAnimationTuning.RELEASE_TICKS);
        Vec3 letDown = hold.releasedOffset.scale(letGo);
        float[] tilt = {hold.releasedTilt[0] * letGo, hold.releasedTilt[1] * letGo};
        HeldFrame frame = new HeldFrame(GrabScene.drawnFeet(spider, partialTick).add(letDown), hold.releasedYaw, scale, JOLT_PIVOT, new float[2], TILT_PIVOT, tilt);
        GrabScene scene = new GrabScene(false, frame, letGo, 0.0F, GrabScene.armScale(letGo));
        if (GrabScene.headless(spider)) {
            curl = 1.0F;
            alive = 0.0F;
        }
        for (int leg = 0; leg < SpiderBody.LEGS; leg++) idle(leg);
        if (hold.releasedTear == Limb.HEAD) {
            headOn(new HeadTear(kind, hold.releasedTearFor * letGo, -1.0F));
            scene.headTear = pose.headTear;
        } else if (hold.releasedTear != null) {
            pose.tornPair = hold.releasedTear;
            int leg = SpiderBody.leg(hold.releasedTear, false);
            pull(leg, firstTear(hold.releasedTear, hold.releasedTearFor * letGo, -1.0F), now);
        }
        scene.letDown = letDown;
        BodyFrame grabberFrame = grabberFrame(grabber, grabberFeet, grabberYaw, grabberScale, 0.0F);
        for (Limb arm : ARMS) {
            Vector3f model = hold.releasedHands[arm.ordinal()];
            if (model == null) continue;
            scene.handTarget[arm.ordinal()] = grabberFrame.toWorld(model);
            scene.handWeight[arm.ordinal()] = letGo;
        }
        return with(scene, scale);
    }

    // --- The grabber ---

    private float brace(Player grabber, float partialTick) {
        return brace * (1.0F - GrabScene.smooth(grabber.walkAnimation.speed(partialTick) / GrabAnimationTuning.BRACE_WALK_SPEED));
    }

    /** Their shoulders where their model is drawn: in first person, back under the camera; as low as they brace. */
    private BodyFrame grabberFrame(Player grabber, Vec3 feet, float yaw, float scale, float braced) {
        double lower = braced * GrabAnimationTuning.BRACE_DROP * Limb.PIXEL * scale;
        return new BodyFrame(feet.add(GrabScene.viewShift(grabber)).subtract(0.0, lower, 0.0), yaw + grabberTurn, scale);
    }

    /** {@code target}, or the nearest to it {@code arm} reaches: no further than it is long, nor closer than its elbow folds. */
    private static Vec3 withinReach(BodyFrame grabber, Limb arm, Vec3 target, float armScale, float grabberScale) {
        Vec3 shoulder = grabber.toWorld(arm.pivot());
        double pixel = Limb.PIXEL * grabberScale;
        double closest = TwoBoneIk.minReach(arm, arm.axisX(false), armScale) * pixel * GrabAnimationTuning.FOLD_MARGIN;
        double farthest = TwoBoneIk.maxReach(arm, arm.axisX(false), armScale) * pixel;
        double distance = target.distanceTo(shoulder);
        if (distance < 1.0E-4) return target;
        return shoulder.add(target.subtract(shoulder).scale(Mth.clamp(distance, closest, farthest) / distance));
    }

    /** Where {@code arm} of the grabber holds the thorax: their right hand on its left, facing it. */
    private static Vector3f grip(Limb arm) {
        return new Vector3f((arm.isRight() ? 1.0F : -1.0F) * SpiderAnimationTuning.GRIP_X, SpiderAnimationTuning.GRIP_Y,
                GrabGeometry.longArms() ? SpiderAnimationTuning.GRIP_Z : SpiderAnimationTuning.SHORT_GRIP_Z);
    }

    private static Vector3f bracing(Limb arm) {
        return new Vector3f((arm.isRight() ? 1.0F : -1.0F) * SpiderAnimationTuning.BRACE_X, SpiderAnimationTuning.BRACE_Y,
                GrabGeometry.longArms() ? SpiderAnimationTuning.BRACE_Z : SpiderAnimationTuning.SHORT_GRIP_Z);
    }

    // --- The body, struggling ---

    /** A swing between -1 and 1, one in {@code period} ticks. */
    private static float wave(float time, float period, float phase) {
        return Mth.sin(Mth.TWO_PI * (time / period + phase));
    }

    /** {@code leg} thrashing; dead, curled in. */
    private void idle(int leg) {
        pose.legs[leg] = idleAngles(leg);
        pose.pulled[leg] = new Vector3f();
        pose.stretch[leg] = 1.0F;
    }

    private Vector3f idleAngles(int leg) {
        // No two of them in time: periods and phases far apart, whichever legs are next to each other.
        float own = leg * 5 % SpiderBody.LEGS / (float) SpiderBody.LEGS;
        float period = SpiderAnimationTuning.THRASH_PERIOD + SpiderAnimationTuning.THRASH_PERIOD_MORE * own;
        float time = now + hold.phaseSeed;
        float strength = Mth.lerp(curl, 1.0F + 0.35F * tension, SpiderAnimationTuning.DEAD_TWITCH);
        float beat = strength * wave(time, period, own * 3.7F);
        float sweep = strength * wave(time, period * 1.37F, own * 2.3F);
        float back = SpiderAnimationTuning.LEG_BACK[(SpiderBody.pair(leg).isArm() ? 0 : 2) + (SpiderBody.isSecond(leg) ? 1 : 0)];
        back = back * Mth.lerp(curl, 1.0F, SpiderAnimationTuning.CURL_BACK_SHARE) + SpiderAnimationTuning.SWEEP * sweep;
        float down = Mth.lerp(curl, SpiderAnimationTuning.LEG_DOWN, SpiderAnimationTuning.CURL_DOWN) + SpiderAnimationTuning.THRASH * beat;
        return SpiderBody.angles(leg, back * Mth.DEG_TO_RAD, down * Mth.DEG_TO_RAD);
    }

    /** Its head thrown about, more under the pain. */
    private void toss() {
        float toss = SpiderAnimationTuning.HEAD_TOSS * (1.0F + tension);
        pose.headTurn = new Quaternionf().rotationX(toss * GrabScene.wave(now, 0.29F)).rotateY(toss * GrabScene.wave(now, 0.23F));
        pose.headWeight = 0.7F * alive;
    }

    // --- Its legs, one then the other ---

    /** The first leg's tear, {@code since} ticks into it: a limb's, fitted to its own time. */
    private LimbTear firstTear(Limb pair, float since, float sinceSnap) {
        return new LimbTear(pair, kind, since * GrabTuning.snapTick(pair) / GrabTuning.SPIDER_FIRST_SNAP_TICK, sinceSnap, GrabGeometry.spiderPull(SpiderBody.leg(pair, false)));
    }

    /** The second's, from the moment the first went. */
    private LimbTear secondTear(Limb pair, float since, float sinceSnap) {
        float lasts = GrabTuning.SPIDER_SECOND_SNAP_TICK - GrabTuning.SPIDER_FIRST_SNAP_TICK;
        return new LimbTear(pair, kind, since * GrabTuning.snapTick(pair) / lasts, sinceSnap, GrabGeometry.spiderPull(SpiderBody.leg(pair, true)));
    }

    private void legs() {
        Limb pair = hold.tearing;
        pose.tornPair = pair;
        boolean firstGone = !Float.isNaN(hold.snapAt);
        boolean secondGone = !Float.isNaN(hold.secondSnapAt);
        float firstFor = (firstGone ? hold.snapAt : now) - hold.tearStart;
        LimbTear first = firstTear(pair, firstFor, firstGone ? Math.max(0.0F, now - hold.snapAt) : -1.0F);
        LimbTear second = null;
        float secondFor = 0.0F;
        if (firstGone) {
            secondFor = Math.max(0.0F, (secondGone ? hold.secondSnapAt : now) - hold.snapAt);
            second = secondTear(pair, secondFor, secondGone ? Math.max(0.0F, now - hold.secondSnapAt) : -1.0F);
        }
        tension = second == null ? first.tension : Math.max(first.tension, second.tension);
        brace = second == null ? first.brace : Math.max(first.brace, second.brace);
        twist = first.twist + (second == null ? 0.0F : second.twist);
        drag.add(new Vector3f(first.pull()).mul(first.bodyDrag));
        if (second != null) drag.add(new Vector3f(second.pull()).mul(second.bodyDrag));
        cameraKick = kick(first, hold.snapAt) + (second == null ? 0.0F : kick(second, hold.secondSnapAt));

        for (int leg = 0; leg < SpiderBody.LEGS; leg++) idle(leg);
        Vector3f ribs = grip(hold.hand);
        int firstLeg = SpiderBody.leg(pair, false);
        int secondLeg = SpiderBody.leg(pair, true);
        Vector3f grip = pull(firstLeg, firstGone ? firstTear(pair, firstFor, -1.0F) : first, firstGone ? hold.snapAt : now);
        if (!firstGone) {
            tearingHand = reaching(ribs, grip, first.grip);
            return;
        }
        springBack(firstLeg, first);
        Vector3f onwards = carryOn(grip, first, now - hold.snapAt, SpiderAnimationTuning.NEXT_LEG_FOLLOW);
        grip = pull(secondLeg, secondGone ? secondTear(pair, secondFor, -1.0F) : second, secondGone ? hold.secondSnapAt : now);
        if (!secondGone) {
            tearingHand = reaching(onwards, grip, second.grip);
            return;
        }
        springBack(secondLeg, second);
        float since = now - hold.secondSnapAt;
        tearingHand = carryOn(grip, second, since, SpiderAnimationTuning.LEG_FOLLOW)
                .lerp(ribs, GrabScene.smooth((since - GrabTuning.TEAR_FOLLOW_TICKS) / GrabTuning.TEAR_RETURN_TICKS));
    }

    /** The view's kick at each give of {@code tear} and as it goes ({@code snapAt}; not a number: not yet). */
    private float kick(LimbTear tear, float snapAt) {
        return tear.isSnapped() ? GrabAnimationTuning.CAMERA_SNAP_ROLL * GrabScene.kick(now - snapAt) : GrabAnimationTuning.CAMERA_GIVE_ROLL * GrabScene.kick(tear.sinceGive());
    }

    /** Has the pull of {@code tear}, still holding at {@code time}, on {@code leg}; returns where the hand has it (model pixels). */
    private Vector3f pull(int leg, LimbTear tear, float time) {
        Quaternionf idle = SpiderBody.turn(leg, pose.legs[leg]);
        Quaternionf pulled = new Quaternionf().rotationTo(idle.transform(new Vector3f(DOWN)), tear.pull()).mul(idle);
        float shake = GrabAnimationTuning.SHAKE_DEGREES * tear.tension * Mth.DEG_TO_RAD;
        pulled.rotateLocalX(GrabScene.wave(time, 3.1F) * shake).rotateLocalZ(GrabScene.wave(time, 3.7F) * shake);
        Quaternionf stump = idle.slerp(pulled, tear.grip);
        Quaternionf piece = tear.pieceTurn(stump);
        Vector3f hip = SpiderBody.hip(leg);
        int i = SpiderBody.isSecond(leg) ? 1 : 0;
        pose.tears[i] = tear;
        pose.legs[leg] = SpiderBody.angles(leg, piece);
        pose.pulled[leg] = new Vector3f(tear.offset());
        pose.stretch[leg] = tear.stretch();
        pose.pieceTurn[i] = piece;
        pose.pieceHip[i] = new Vector3f(hip).add(tear.offset());
        joint = stump.transform(new Vector3f(0.0F, tear.limb().tearY() + 0.5F, 0.0F)).add(hip).add(new Vector3f(tear.offset()).mul(0.5F));
        float along = GrabGeometry.longArms() ? SpiderAnimationTuning.LEG_GRIP : SpiderAnimationTuning.SHORT_LEG_GRIP;
        return piece.transform(new Vector3f(0.0F, along * tear.stretch(), 0.0F)).add(pose.pieceHip[i]);
    }

    /** {@code leg} gone, what is left of it springs back from where the pull had it: {@code tear}, since then. */
    private void springBack(int leg, LimbTear tear) {
        int i = SpiderBody.isSecond(leg) ? 1 : 0;
        Quaternionf held = SpiderBody.turn(leg, pose.legs[leg]);
        Quaternionf rest = SpiderBody.turn(leg, idleAngles(leg));
        pose.tears[i] = tear;
        pose.legs[leg] = SpiderBody.angles(leg, tear.stumpAfterSnap(held, rest));
        pose.pulled[leg] = new Vector3f();
        pose.stretch[leg] = 1.0F;
    }

    /** The hand, {@code since} ticks after what it pulled at {@code grip} gave way: on with the pull. */
    private static Vector3f carryOn(Vector3f grip, LimbTear tear, float since, float reach) {
        return new Vector3f(tear.pull()).mul(reach * GrabScene.easeOut(since / GrabTuning.TEAR_FOLLOW_TICKS)).add(grip);
    }

    /** The hand on its way {@code from} where it was to its {@code grip}, {@code way} (0 to 1) of it, rising off the belly. */
    private static Vector3f reaching(Vector3f from, Vector3f grip, float way) {
        float arc = GrabAnimationTuning.REACH_ARC * Mth.sin(Mth.PI * way);
        return new Vector3f(from).lerp(grip, way).add(0.0F, arc, -0.5F * arc);
    }

    // --- Its head ---

    private void head() {
        boolean off = !Float.isNaN(hold.snapAt);
        // Held at its height should the snap be late.
        float pulledFor = off ? hold.snapAt - hold.tearStart : Math.min(now - hold.tearStart, GrabTuning.HEAD_SNAP_TICK);
        float since = off ? Math.max(0.0F, now - hold.snapAt) : -1.0F;
        HeadTear tear = new HeadTear(kind, pulledFor, since);
        curl = off ? GrabScene.smooth(since / SpiderAnimationTuning.CURL_TICKS) : 0.0F;
        tension = tear.tension;
        brace = tear.brace;
        alive = 1.0F - tear.limp;
        drop = (GrabGeometry.longArms() ? SpiderAnimationTuning.HEAD_DROP_SHARE : SpiderAnimationTuning.SHORT_HEAD_DROP_SHARE) * tear.bodyDrop;
        for (int leg = 0; leg < SpiderBody.LEGS; leg++) idle(leg);
        Vector3f grip = headOn(tear);
        Quaternionf standing = new Quaternionf(SpiderBody.hanging(Limb.HEAD));
        drag.add(standing.transform(new Vector3f(SpiderBody.headPull())).mul(tear.bodyDrag));
        cameraKick = (off ? GrabAnimationTuning.CAMERA_SNAP_ROLL : GrabAnimationTuning.CAMERA_GIVE_ROLL) * GrabScene.kick(off ? since : tear.sinceGive());
        Vector3f ribs = grip(hold.hand);
        if (!off) {
            tearingHand = reaching(ribs, grip, tear.grip);
            return;
        }
        grabberTurn = -GrabAnimationTuning.THROW_WIND_TURN * tear.swingBack;
        float sinceThrow = since - (GrabTuning.HEAD_THROW_TICK - GrabTuning.HEAD_SNAP_TICK);
        pose.headInHand = sinceThrow <= GrabAnimationTuning.HEAD_HOLD_WAIT;
        if (sinceThrow <= 0.0F) {
            tearingHand = grip;
            return;
        }
        // Thrown: the hand carries on that way, then comes back.
        Vector3f onwards = SpiderBody.heldTurn(-GrabGeometry.spiderPitch()).transform(new Vector3f(GrabGeometry.headThrowDirection()))
                .mul(GrabAnimationTuning.HEAD_FOLLOW_THROUGH * GrabScene.easeOut(sinceThrow / GrabTuning.HEAD_FOLLOW_TICKS)).add(grip);
        float back = GrabScene.smooth((sinceThrow - GrabTuning.HEAD_FOLLOW_TICKS) / GrabTuning.HEAD_RETURN_TICKS);
        tearingHand = onwards.lerp(ribs, back);
        grabberTurn = Mth.lerp(GrabScene.easeOut(sinceThrow / GrabTuning.HEAD_FOLLOW_TICKS), grabberTurn, GrabAnimationTuning.THROW_TURN) * (1.0F - back);
    }

    /** Has the head where {@code tear} does; returns where the hand has it (model pixels). */
    private Vector3f headOn(HeadTear tear) {
        Quaternionf standing = new Quaternionf(SpiderBody.hanging(Limb.HEAD));
        // Along its neck until it is off, then straight up, whichever way the spider is tilted.
        Vector3f up = SpiderBody.heldTurn(-GrabGeometry.spiderPitch()).transform(new Vector3f(0.0F, -1.0F, 0.0F));
        new Quaternionf(standing).conjugate().transform(up);
        float over = Math.max(0.0F, tear.lift - GrabTuning.HEAD_SNAP_LIFT);
        if (!GrabGeometry.longArms()) over *= SpiderAnimationTuning.SHORT_HEAD_LIFT_SHARE;
        Vector3f offset = new Vector3f(SpiderBody.headPull()).mul(Math.min(tear.lift, GrabTuning.HEAD_SNAP_LIFT)).add(up.x * over, up.y * over, up.z * over);
        offset.sub(new Vector3f(up).mul(tear.sag + GrabAnimationTuning.HEAD_SWING_BACK_DOWN * tear.swingBack)).add(-GrabAnimationTuning.HEAD_SWING_BACK * tear.swingBack, 0.0F, 0.0F);
        // At arm's length, off to the hand's side, out of the grabber's sight.
        if (!GrabGeometry.longArms()) offset.x += (hold.hand.isRight() ? 1.0F : -1.0F) * SpiderAnimationTuning.SHORT_HEAD_ASIDE * GrabScene.smooth(tear.lift / GrabTuning.HEAD_SNAP_LIFT);
        float shake = GrabAnimationTuning.SHAKE_DEGREES * tear.tension * Mth.DEG_TO_RAD;
        Quaternionf turn = new Quaternionf().rotationY(tear.wrench).rotateX(tear.nod + GrabScene.wave(now, 3.1F) * shake)
                .rotateZ(GrabScene.wave(now, 3.7F) * shake - GrabAnimationTuning.HEAD_SWING_BACK_ROLL * tear.swingBack);
        pose.headTear = tear;
        pose.headOffset.set(standing.transform(offset));
        pose.headTurn = new Quaternionf(standing).mul(turn).mul(new Quaternionf(standing).conjugate());
        pose.headWeight = tear.grip;
        return new Quaternionf(standing).mul(turn).transform(GrabGeometry.longArms()
                ? new Vector3f(0.0F, SpiderAnimationTuning.HEAD_GRIP_Y, SpiderAnimationTuning.HEAD_GRIP_Z)
                : new Vector3f((hold.hand.isRight() ? 1.0F : -1.0F) * SpiderAnimationTuning.SHORT_HEAD_GRIP_X, SpiderAnimationTuning.HEAD_GRIP_Y, SpiderAnimationTuning.SHORT_HEAD_GRIP_Z))
                .add(pose.headOffset).add(SpiderBody.NECK);
    }
}
