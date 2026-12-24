package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.gore.GoreTuning;
import fr.nolimbsleft.client.gore.HeadPlacement;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.mob.GolemStance;
import fr.nolimbsleft.client.pose.TwoBoneIk;
import fr.nolimbsleft.grab.Climb;
import fr.nolimbsleft.grab.ClimbGeometry;
import fr.nolimbsleft.grab.ClimbTuning;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.grab.TearTimes;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.GolemBody;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.LimbBuild;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * One frame of a player hanging on to an iron golem ({@link Climb}): the {@link GrabScene} of a body that is climbed on, read
 * by the renderers like any other. The climber clings to its back, hands on its shoulders either side of the neck, feet braced under its
 * chest, while it bucks and swats over its shoulders. An arm: the hand on that side takes it and pulls it out and back. A leg: down
 * its back first, the other hand on its waist. The head: both hands, on either side of it, pull it up and off, hold it up and throw it
 * behind. The hands are worked out on the golem as drawn, so they stay on it. A smooth function of time: no frame jumps.
 */
final class ClimbScene {

    private static final Limb[] ARMS = {Limb.RIGHT_ARM, Limb.LEFT_ARM};
    private static final Limb[] LEGS = {Limb.RIGHT_LEG, Limb.LEFT_LEG};
    private static final Vector3fc DOWN = new Vector3f(0.0F, 1.0F, 0.0F);

    private ClimbScene() {}

    static GrabScene compute(GrabClient.Hold hold, Climb climb, Player climber, @Nullable LivingEntity golem, float partialTick) {
        float now = GrabClient.time(partialTick);
        float letGo = hold.isReleased() ? 1.0F - GrabScene.smooth((now - hold.releasedAt) / GrabAnimationTuning.RELEASE_TICKS) : 1.0F;
        if (golem == null) return nobody(GrabScene.drawnFeet(climber, partialTick));
        float mounted = climb.mounted(partialTick);
        float hanging = mounted * letGo;
        State tear = new State(hold, now, letGo);

        // The golem as drawn.
        Vec3 ground = GrabScene.drawnFeet(golem, partialTick);
        float yaw = Mth.rotLerp(partialTick, golem.yRotO, golem.getYRot());
        float scale = LimbBodies.frameScale(golem);
        GolemStance.Stance stance = GolemStance.of(golem, partialTick);
        float[] lean = climb.lean(partialTick);
        lean[0] = Mth.lerp(hanging, stance.roll(), lean[0]);
        lean[1] = Mth.lerp(hanging, stance.pitch(), lean[1]);
        if (tear.limb != null) {
            float side = tear.limb.isHead() ? 0.0F : tear.limb.isRight() ? -1.0F : 1.0F;
            float tremble = ClimbAnimationTuning.TREMBLE * tear.tension;
            lean[0] += side * ClimbAnimationTuning.ROLL_TO_PULL * tear.pull + GrabScene.wave(now, 1.0F) * tremble;
            lean[1] += ClimbAnimationTuning.PITCH_TO_PULL * tear.pull + GrabScene.wave(now, 1.4F) * tremble;
        }
        Vec3 feet = ground.subtract(0.0, stance.sink() * GolemBody.PIXEL * golem.getScale(), 0.0);
        HeldFrame frame = new HeldFrame(feet, yaw, scale, 0.0F, new float[2], 0.0F, lean);

        // The climber on its back.
        boolean ownEyes = GrabScene.isOwnEyes(climber);
        Vector3f place = climb.place(partialTick);
        Vec3 onBack = climb.onTheWay(new BodyFrame(ground, yaw, scale), frame.toWorld(place), partialTick);
        float leanBack = tear.brace * (tear.limb == Limb.HEAD ? ClimbAnimationTuning.LEAN_BACK_HEAD : ClimbAnimationTuning.LEAN_BACK);
        float[] climberLean = ownEyes ? new float[2] : new float[] {lean[0] * mounted, (lean[1] + leanBack) * mounted};
        float climberYaw = Mth.rotLerp(mounted, GrabScene.viewYaw(climber, partialTick), yaw);
        HeldFrame climberFrame = new HeldFrame(onBack.add(GrabScene.viewShift(climber)), climberYaw, climber.getScale(), 0.0F, new float[2], 0.0F, climberLean);

        float roll = lean[0] * ClimbAnimationTuning.CAMERA_ROLL_SHARE * hanging + ClimbAnimationTuning.CAMERA_TREMBLE * tear.tension * GrabScene.wave(now, 1.3F);
        GrabScene scene = new GrabScene(true, frame, hanging, roll + tear.kick(), 1.0F);
        if (!hold.isReleased()) {
            scene.climber = climberFrame;
            scene.climberFeet = onBack;
        }

        float limp = tear.limp;
        if (!LimbPresence.isPresent(golem, Limb.HEAD) && tear.limb == null) limp = 1.0F;
        for (Limb arm : ARMS) swat(scene, arm, now + hold.phaseSeed, limp);
        Vector3f grip = tear.apply(scene, frame);

        for (Limb arm : ARMS) {
            Vector3f hand = hand(arm, tear, grip, place);
            Vec3 target = frame.toWorld(hand);
            aimArm(scene, arm, climberFrame, target, climber.getScale(), hanging);
        }
        if (hold.isReleased()) {
            letGo(scene, hold, climber, letGo, partialTick);
            return scene;
        }
        for (Limb leg : LEGS) {
            int i = leg.ordinal();
            Vec3 hip = climberFrame.toWorld(leg.pivot());
            Vec3 foot = within(hip, frame.toWorld(foot(leg, place)), TwoBoneIk.maxReach(leg, 0.0F, ClimbAnimationTuning.REACH_SHARE) * Limb.PIXEL * climber.getScale());
            scene.handTarget[i] = upright(climberFrame, foot);
            scene.handWeight[i] = mounted;
            scene.handModel[i] = climberFrame.toModel(foot);
            scene.knees[i] = knee(leg);
        }
        return scene;
    }

    private static Vector3f knee(Limb leg) {
        return new Vector3f(leg.isRight() ? -1.0F : 1.0F, 0.0F, ClimbAnimationTuning.KNEE_BACK).normalize();
    }

    /** {@code at}, or as far towards it from {@code root} as {@code reach} goes. */
    private static Vec3 within(Vec3 root, Vec3 at, double reach) {
        double distance = at.distanceTo(root);
        return distance <= reach ? at : root.add(at.subtract(root).scale(reach / distance));
    }

    /** Off its back, on their own again: the climber's hands and feet come back from where they had hold, on their own body. */
    private static void letGo(GrabScene scene, GrabClient.Hold hold, Player climber, float letGo, float partialTick) {
        Vec3 feet = GrabScene.drawnFeet(climber, partialTick);
        boolean ownEyes = GrabScene.isOwnEyes(climber);
        float[] lean = ownEyes ? new float[2] : new float[] {hold.releasedLean[0] * letGo, hold.releasedLean[1] * letGo};
        HeldFrame own = new HeldFrame(feet.add(GrabScene.viewShift(climber)), Mth.rotLerp(partialTick, climber.yBodyRotO, climber.yBodyRot), climber.getScale(),
                0.0F, new float[2], 0.0F, lean);
        scene.climber = own;
        scene.climberFeet = feet;
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            Vector3f held = hold.releasedHands[i];
            scene.handWeight[i] = held == null ? 0.0F : letGo;
            if (held == null) continue;
            scene.handTarget[i] = upright(own, own.toWorld(held));
            if (limb.isArm()) scene.armLength[i] = Mth.lerp(letGo, 1.0F, hold.releasedLengths[i]);
            else scene.knees[i] = knee(limb);
        }
    }

    /** The golem is not seen (yet, or any more): nothing to hold. */
    private static GrabScene nobody(Vec3 at) {
        return new GrabScene(false, new HeldFrame(at, 0.0F, 1.0F, 0.0F, new float[2], 0.0F, new float[2]), 0.0F, 0.0F, 1.0F);
    }

    /** How far down its back the climber is (0: at its shoulders, 1: at its hips). */
    private static float down(Vector3f place) {
        return GrabScene.smooth((place.y - ClimbTuning.FEET_Y) / (ClimbTuning.LEG_FEET_Y - ClimbTuning.FEET_Y));
    }

    /** Where {@code arm}'s hand is on the golem. */
    private static Vector3f hand(Limb arm, State tear, @Nullable Vector3f grip, Vector3f place) {
        float side = arm.isRight() ? -1.0F : 1.0F;
        float z = GrabGeometry.longArms() ? ClimbAnimationTuning.GRIP_Z : ClimbAnimationTuning.SHORT_GRIP_Z;
        Vector3f rest = new Vector3f(side * ClimbAnimationTuning.GRIP_X, ClimbAnimationTuning.GRIP_Y, z)
                .lerp(new Vector3f(side * ClimbAnimationTuning.WAIST_GRIP_X, ClimbAnimationTuning.WAIST_GRIP_Y, ClimbAnimationTuning.WAIST_GRIP_Z), down(place));
        if (tear.limb == null) return rest;
        if (tear.limb.isHead()) return tear.onHead(rest, side);
        return arm == tear.hand && grip != null ? tear.onLimb(rest, grip) : rest;
    }

    private static Vector3f foot(Limb leg, Vector3f place) {
        float side = leg.isRight() ? -1.0F : 1.0F;
        Vector3f low = new Vector3f(place).add(side * ClimbAnimationTuning.LOW_FOOT_X, -ClimbAnimationTuning.LOW_FOOT_UP, -ClimbAnimationTuning.LOW_FOOT_FRONT);
        return new Vector3f(side * ClimbAnimationTuning.FOOT_X, ClimbAnimationTuning.FOOT_Y, ClimbAnimationTuning.FOOT_Z).lerp(low, down(place));
    }

    /** {@code arm} of the climber, as long as it needs to be, reaches {@code target} (world). */
    private static void aimArm(GrabScene scene, Limb arm, HeldFrame climber, Vec3 target, float climberScale, float weight) {
        int i = arm.ordinal();
        double pixel = Limb.PIXEL * climberScale;
        Vec3 shoulder = climber.toWorld(arm.pivot());
        double distance = target.distanceTo(shoulder);
        double reach = TwoBoneIk.maxReach(arm, arm.axisX(false), 1.0F) * pixel;
        float most = GrabGeometry.longArms() ? GrabTuning.ARM_LENGTH_FACTOR : ClimbAnimationTuning.SHORT_ARMS_MOST;
        float length = Mth.clamp((float) (distance / (reach * ClimbAnimationTuning.REACH_SHARE)), 1.0F, most);
        target = within(shoulder, target, reach * length);
        scene.armLength[i] = Mth.lerp(weight, 1.0F, length);
        scene.handTarget[i] = upright(climber, target);
        scene.handWeight[i] = weight;
        scene.handModel[i] = climber.toModel(target);
    }

    /** {@code at} (world) on a climber leaning as {@code climber}, as if they stood upright there: their limbs are aimed before their model leans. */
    private static Vec3 upright(HeldFrame climber, Vec3 at) {
        return new BodyFrame(climber.feet(), climber.bodyYaw(), climber.scale()).toWorld(climber.toModel(at));
    }

    /** The golem's {@code arm}: swinging, then up and over its shoulder after the climber, in turn with the other. */
    private static void swat(GrabScene scene, Limb arm, float time, float limp) {
        int i = arm.ordinal();
        float side = arm.isRight() ? 1.0F : -1.0F;
        float turn = Mth.TWO_PI * time / ClimbAnimationTuning.SWAT_PERIOD + (arm.isRight() ? 0.0F : Mth.PI);
        float over = GrabScene.smooth(0.5F + 0.9F * Mth.sin(turn)) * (1.0F - limp);
        float swing = Mth.sin(Mth.TWO_PI * time / ClimbAnimationTuning.SWING_PERIOD + (arm.isRight() ? 0.0F : 1.9F)) * (1.0F - limp);
        float low = ClimbAnimationTuning.ARM_LOW * (1.0F - limp) + ClimbAnimationTuning.ARM_LOW_SWING * swing;
        float high = ClimbAnimationTuning.ARM_OVER + ClimbAnimationTuning.ARM_OVER_SWING * swing;
        scene.rotation[i] = new Vector3f(Mth.lerp(over, low, high) * Mth.DEG_TO_RAD, 0.0F, side * ClimbAnimationTuning.ARM_OUT * (1.0F - limp) * Mth.DEG_TO_RAD);
        scene.stretch[i] = 1.0F;
        scene.posed[i] = true;
    }

    /** What is being torn off, at one moment. */
    private static final class State {
        @Nullable
        final Limb limb;
        final Limb hand;
        @Nullable
        final LimbTear limbTear;
        /** The limb's tear just before it went, once it has. */
        @Nullable
        final LimbTear before;
        @Nullable
        final HeadTear headTear;
        final float tension;
        final float brace;
        /** How far the golem leans to the pull (0 to 1). */
        final float pull;
        /** Its head off, how limp it has gone (0 to 1). */
        final float limp;
        private final float now;
        private final float snapAt;
        private final float letGo;
        /** The head, in the golem's pixels: where its neck is, and its turn. */
        private final Vector3f neck = new Vector3f();
        private final Quaternionf headTurn = new Quaternionf();
        /** After the throw: how far the hands have gone on with it, and come back (0 to 1). */
        private float follow;
        private float sinceThrow;
        private float back;

        State(GrabClient.Hold hold, float now, float letGo) {
            this.now = now;
            this.letGo = letGo;
            boolean released = hold.isReleased();
            limb = released ? hold.releasedTear : hold.tearing;
            hand = hold.hand;
            snapAt = released ? Float.NaN : hold.snapAt;
            boolean snapped = !Float.isNaN(snapAt);
            float since = limb == null ? 0.0F : released ? hold.releasedTearFor * letGo
                    : snapped ? snapAt - hold.tearStart : Math.min(now - hold.tearStart, TearTimes.of(BodyKind.IRON).snap(limb));
            float sinceSnap = snapped ? Math.max(0.0F, now - snapAt) : -1.0F;
            limbTear = limb == null || limb.isHead() ? null : new LimbTear(limb, BodyKind.IRON, since, sinceSnap);
            before = limbTear == null || !snapped ? null : new LimbTear(limb, BodyKind.IRON, since, -1.0F);
            headTear = limb == null || !limb.isHead() ? null : new HeadTear(BodyKind.IRON, since, sinceSnap);
            tension = limbTear != null ? limbTear.tension : headTear != null ? headTear.tension : 0.0F;
            brace = limbTear != null ? limbTear.brace : headTear != null ? headTear.brace : 0.0F;
            pull = limbTear != null ? limbTear.twist : headTear != null ? headTear.brace * (0.5F + 0.5F * headTear.tension) : 0.0F;
            limp = headTear != null && headTear.isSnapped() ? GrabScene.smooth(sinceSnap / ClimbAnimationTuning.LIMP_TICKS) : 0.0F;
            if (headTear != null) placeHead(sinceSnap);
        }

        private void placeHead(float sinceSnap) {
            Vector3fc own = GolemBody.pivot(Limb.HEAD);
            Vector3fc along = GrabGeometry.pullDirection(BodyKind.IRON, Limb.HEAD);
            HeadTear off = headTear;
            headTurn.rotationY(off.wrench).rotateX(off.nod);
            neck.set(along).mul(off.lift);
            if (off.isSnapped()) {
                TearTimes times = TearTimes.of(BodyKind.IRON);
                float up = GrabScene.smooth(sinceSnap / times.lift());
                neck.set(along).mul(ClimbAnimationTuning.NECK_SNAP_LIFT).lerp(ClimbGeometry.HEAD_HELD, up);
                headTurn.slerp(new Quaternionf().rotationX(-0.25F * off.swingBack), up);
                sinceThrow = sinceSnap - times.lift() - times.show();
                if (sinceThrow > 0.0F) {
                    follow = 1.0F - (float) Math.exp(-sinceThrow / 1.5F);
                    back = GrabScene.smooth((sinceThrow - GrabTuning.HEAD_FOLLOW_TICKS) / GrabTuning.HEAD_RETURN_TICKS);
                }
            }
            neck.add(own);
        }

        /** Puts what is torn in {@code scene}, on the golem placed as {@code frame}; returns where the hand grips a limb. */
        @Nullable
        Vector3f apply(GrabScene scene, HeldFrame frame) {
            if (limb == null) return null;
            scene.tearingHand = hand;
            Vector3fc own = GolemBody.pivot(limb);
            if (headTear != null) {
                scene.headTear = headTear;
                if (!headTear.isSnapped()) {
                    scene.headOffset = new Vector3f(neck).sub(own);
                    scene.headTurn = headTurn;
                    scene.headWeight = headTear.grip;
                } else if (sinceThrow <= GrabAnimationTuning.HEAD_HOLD_WAIT) {
                    Vector3f middle = headTurn.transform(new Vector3f(0.0F, LimbBuild.GOLEM.headMiddle(), 0.0F)).add(neck);
                    scene.heldHead = new HeadPlacement(frame.toWorld(middle), frame.rotation(new Quaternionf()).mul(GrabScene.FLIP).mul(headTurn).mul(GrabScene.FLIP), frame.scale());
                }
                return null;
            }
            int i = limb.ordinal();
            scene.limbTear = limbTear;
            Quaternionf rest = scene.posed[i] ? turnOf(scene.rotation[i]) : new Quaternionf();
            if (before == null) {
                Quaternionf stump = limb.isArm() ? rest.slerp(pulled(now), limbTear.grip) : pulled(now);
                if (!limb.isArm()) scene.limbWeight[i] = limbTear.grip;
                Quaternionf piece = scene.pose(limbTear, stump);
                scene.limbTearPoint = frame.toWorld(joint(stump).add(new Vector3f(limbTear.offset()).mul(0.5F)));
                return grip(piece).add(limbTear.offset());
            }
            Quaternionf pulled = pulled(snapAt);
            Quaternionf piece = before.pieceTurn(pulled);
            Vector3f swung = new Vector3f(limb.isArm() ? scene.rotation[i] : new Vector3f()).mul(GoreTuning.STUMP_SWING);
            Quaternionf stump = limbTear.stumpAfterSnap(pulled, turnOf(swung));
            scene.rotation[i] = stump.getEulerAnglesZYX(new Vector3f()).div(GoreTuning.STUMP_SWING);
            scene.stretch[i] = 1.0F;
            scene.posed[i] = true;
            scene.limbTearPoint = frame.toWorld(joint(stump));
            scene.snappedPivot = own;
            scene.snappedTurn = piece;
            scene.snappedOffset = new Vector3f(before.offset());
            return grip(piece).add(before.offset());
        }

        private static Quaternionf turnOf(Vector3f angles) {
            return new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
        }

        /** The limb pulled out along its pull, trembling. */
        private Quaternionf pulled(float time) {
            float shake = GrabAnimationTuning.SHAKE_DEGREES * tensionAt(time) * Mth.DEG_TO_RAD;
            return new Quaternionf().rotationTo(DOWN, GrabGeometry.pullDirection(BodyKind.IRON, limb))
                    .rotateLocalX(GrabScene.wave(time, 3.1F) * shake).rotateLocalZ(GrabScene.wave(time, 3.7F) * shake);
        }

        /** After the snap, everything goes from how hard it was pulled then. */
        private float tensionAt(float time) {
            return before != null && time == snapAt ? before.tension : tension;
        }

        private Vector3f joint(Quaternionf stump) {
            float tearY = LimbBuild.GOLEM.tearY(limb);
            return stump.transform(new Vector3f(limb.axisX(false), tearY, 0.0F)).add(GolemBody.pivot(limb));
        }

        private Vector3f grip(Quaternionf piece) {
            float along = limb.isArm() ? ClimbAnimationTuning.ARM_GRIP : ClimbAnimationTuning.LEG_GRIP;
            return piece.transform(new Vector3f(limb.axisX(false), along, 0.0F)).add(GolemBody.pivot(limb)).add(0.0F, 0.0F, ClimbAnimationTuning.GRIP_BEHIND);
        }

        /** The hand from where it held on to its grip on the limb; once that is off, on with the pull and back. */
        Vector3f onLimb(Vector3f rest, Vector3f grip) {
            if (before == null) return arc(rest, grip, limbTear.grip);
            float sinceSnap = now - snapAt;
            float on = ClimbAnimationTuning.FOLLOW_THROUGH * (1.0F - (float) Math.exp(-sinceSnap / 1.5F));
            Vector3f out = new Vector3f(GrabGeometry.pullDirection(BodyKind.IRON, limb)).mul(on).add(grip);
            return out.lerp(rest, GrabScene.smooth((sinceSnap - GrabTuning.TEAR_FOLLOW_TICKS) / GrabTuning.TEAR_RETURN_TICKS));
        }

        /** The hand on its {@code side} of the head (-1: the golem's right), from where it held on. */
        Vector3f onHead(Vector3f rest, float side) {
            Vector3f grip = headTurn.transform(new Vector3f(side * ClimbAnimationTuning.HEAD_GRIP_X, ClimbAnimationTuning.HEAD_GRIP_Y, 0.0F)).add(neck);
            if (follow > 0.0F) grip.add(new Vector3f(ClimbGeometry.HEAD_THROW).mul(ClimbAnimationTuning.FOLLOW_THROUGH * follow)).lerp(rest, back);
            return headTear.isSnapped() ? grip : arc(rest, grip, headTear.grip);
        }

        /** From {@code rest} to {@code grip}, {@code share} of the way, off the iron on the way. */
        private static Vector3f arc(Vector3f rest, Vector3f grip, float share) {
            float off = GrabAnimationTuning.REACH_ARC * Mth.sin(Mth.PI * share);
            return new Vector3f(rest).lerp(grip, share).add(Math.signum(rest.x) * 0.4F * off, -0.4F * off, 0.5F * off);
        }

        /** The view's kick as something gives (degrees). */
        float kick() {
            float since = limbTear != null && before == null ? limbTear.sinceGive() : headTear != null ? headTear.sinceGive() : before != null ? now - snapAt : Float.MAX_VALUE;
            if (since > GrabAnimationTuning.CAMERA_SNAP_TICKS || since < 0.0F) return 0.0F;
            boolean off = before != null || headTear != null && headTear.isSnapped();
            return letGo * (off ? GrabAnimationTuning.CAMERA_SNAP_ROLL : GrabAnimationTuning.CAMERA_GIVE_ROLL)
                    * (float) Math.exp(-3.0F * since / GrabAnimationTuning.CAMERA_SNAP_TICKS) * Mth.sin(Mth.PI * since / 2.5F);
        }
    }
}
