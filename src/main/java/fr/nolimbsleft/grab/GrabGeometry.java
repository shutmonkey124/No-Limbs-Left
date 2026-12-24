package fr.nolimbsleft.grab;

import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where a held player is and which way a limb is torn, the same on the server (which places the held
 * player, picks the hand and throws the torn limb) and on the clients (which draw it): the held player
 * faces the grabber, lifted in front of them at their hands' height. Model directions are in the held
 * player's model space ({@link Limb}: x to their left, y down, z to their back), so towards the grabber
 * is -z.
 */
public final class GrabGeometry {

    private static final Vector3fc RIGHT_ARM_PULL = new Vector3f(-1.0F, -0.1F, -0.55F).normalize();
    private static final Vector3fc LEFT_ARM_PULL = new Vector3f(1.0F, -0.1F, -0.55F).normalize();
    private static final Vector3fc RIGHT_LEG_PULL = new Vector3f(-0.6F, 0.75F, -0.45F).normalize();
    private static final Vector3fc LEFT_LEG_PULL = new Vector3f(0.6F, 0.75F, -0.45F).normalize();
    /** The head goes up out of the neck, hardly towards the grabber (it would come into their face). */
    private static final Vector3fc HEAD_PULL = new Vector3f(0.0F, -1.0F, -0.12F).normalize();
    // An iron golem, climbed on: the climber is at its back (+z), and pulls towards themself.
    private static final Vector3fc CLIMBED_RIGHT_ARM_PULL = new Vector3f(-0.85F, 0.1F, 0.55F).normalize();
    private static final Vector3fc CLIMBED_LEFT_ARM_PULL = new Vector3f(0.85F, 0.1F, 0.55F).normalize();
    private static final Vector3fc CLIMBED_RIGHT_LEG_PULL = new Vector3f(-0.5F, 0.45F, 0.75F).normalize();
    private static final Vector3fc CLIMBED_LEFT_LEG_PULL = new Vector3f(0.5F, 0.45F, 0.75F).normalize();
    private static final Vector3fc CLIMBED_HEAD_PULL = new Vector3f(0.0F, -1.0F, 0.18F).normalize();
    /** The thrown head goes off to the grabber's right (the held player's left), up and a little towards the grabber. */
    private static final Vector3fc HEAD_THROW = new Vector3f(0.85F, -0.38F, -0.3F).normalize();

    private static volatile boolean longArms = true;

    private GrabGeometry() {}

    /**
     * Whether grabbers' arms grow long and hold the player further away (the server's setting
     * {@code grab_long_arms}, which the server sets here and sends its clients with each grab).
     */
    public static boolean longArms() {
        return longArms;
    }

    public static void setLongArms(boolean on) {
        longArms = on;
    }

    /** The feet of {@code held} (null: a body like a player's) for a grabber whose feet are at {@code grabberFeet}, facing {@code grabberYaw}. */
    public static Vec3 heldFeet(Vec3 grabberFeet, float grabberYaw, float scale, @Nullable Entity held) {
        BodyPlan plan = held == null ? BodyPlan.HUMANOID : LimbBodies.plan(held);
        double yaw = Math.toRadians(grabberYaw);
        double forward = holdForward(plan) * scale;
        double height = holdHeight(plan) * scale;
        // A spider, wide and flat, is held up by its thorax.
        if (plan == BodyPlan.SPIDER && held instanceof LivingEntity living) height -= new BodyFrame(Vec3.ZERO, 0.0F, LimbBodies.frameScale(living)).toWorld(SpiderBody.THORAX).y;
        return grabberFeet.add(-Math.sin(yaw) * forward, height, Math.cos(yaw) * forward);
    }

    /** How far ahead of the grabber a body built as {@code plan} is held (blocks, at scale 1). */
    private static double holdForward(BodyPlan plan) {
        return switch (plan) {
            case SPIDER -> longArms ? GrabTuning.LONG_ARMS_SPIDER_FORWARD : GrabTuning.SPIDER_FORWARD;
            case CREEPER -> longArms ? GrabTuning.LONG_ARMS_HOLD_FORWARD : GrabTuning.CREEPER_HOLD_FORWARD;
            default -> longArms ? GrabTuning.LONG_ARMS_HOLD_FORWARD : GrabTuning.HOLD_FORWARD;
        };
    }

    /** How far off the ground, its feet or, of a spider, its thorax (blocks, at scale 1). */
    public static double holdHeight(BodyPlan plan) {
        return switch (plan) {
            case SPIDER -> longArms ? GrabTuning.LONG_ARMS_SPIDER_HEIGHT : GrabTuning.SPIDER_HEIGHT;
            case CREEPER -> longArms ? GrabTuning.CREEPER_LONG_ARMS_HOLD_HEIGHT : GrabTuning.CREEPER_HOLD_HEIGHT;
            default -> longArms ? GrabTuning.LONG_ARMS_HOLD_HEIGHT : GrabTuning.HOLD_HEIGHT;
        };
    }

    /** How far a held spider's face is turned up (degrees). */
    public static float spiderPitch() {
        return longArms ? GrabTuning.LONG_ARMS_SPIDER_PITCH : GrabTuning.SPIDER_PITCH;
    }

    /** The way {@code leg} of a held spider ({@link SpiderBody}) is pulled to be torn off (model space, unit). */
    public static Vector3f spiderPull(int leg) {
        return SpiderBody.pull(leg, !longArms);
    }

    //? if <1.20.5 {
    /*/^*
     * Part of its base jump {@code player} keeps: less while holding someone, who rides them (see
     * {@code mixin.EntityMixin}). Since 1.20.5 {@code server.Grabs} modifies the jump strength attribute instead.
     ^/
    public static float jumpFactor(net.minecraft.world.entity.player.Player player) {
        for (net.minecraft.world.entity.Entity passenger : player.getPassengers()) {
            if (fr.nolimbsleft.limb.LimbBodies.canLoseLimbs(passenger)) return (float) GrabTuning.HOLDING_JUMP;
        }
        return 1.0F;
    }
    *///?}

    /** The held player's body faces the grabber. */
    public static float heldYaw(float grabberYaw) {
        return grabberYaw + 180.0F;
    }

    /** The direction {@code limb} is pulled to be torn off: out from the body and towards the grabber (model space, unit). */
    public static Vector3fc pullDirection(Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> RIGHT_ARM_PULL;
            case LEFT_ARM -> LEFT_ARM_PULL;
            case RIGHT_LEG -> RIGHT_LEG_PULL;
            case LEFT_LEG -> LEFT_LEG_PULL;
            case HEAD -> HEAD_PULL;
        };
    }

    /** The same for a body made of {@code kind}: an iron golem's is pulled from behind. */
    public static Vector3fc pullDirection(BodyKind kind, Limb limb) {
        if (kind != BodyKind.IRON) return pullDirection(limb);
        return switch (limb) {
            case RIGHT_ARM -> CLIMBED_RIGHT_ARM_PULL;
            case LEFT_ARM -> CLIMBED_LEFT_ARM_PULL;
            case RIGHT_LEG -> CLIMBED_RIGHT_LEG_PULL;
            case LEFT_LEG -> CLIMBED_LEFT_LEG_PULL;
            case HEAD -> CLIMBED_HEAD_PULL;
        };
    }

    /** The direction the grabber throws a torn-off head (model space, unit). */
    public static Vector3fc headThrowDirection() {
        return HEAD_THROW;
    }

    /**
     * How far the torn-off head is from its place along its pull ({@link #pullDirection}), {@code ticks} into
     * the tear on the server's timeline (model pixels): up as the spine comes out. The server throws the
     * head from about there; the clients draw it going up in heaves ({@code client.grab.HeadTear}).
     */
    public static float headPull(float ticks) {
        return Mth.lerp(spineOut(ticks), GrabTuning.HEAD_SNAP_LIFT, GrabTuning.HEAD_HELD_LIFT);
    }

    /** How far the grabber has let the body down by then (model pixels). */
    public static float headDrop(float ticks) {
        return Mth.lerp(spineOut(ticks), headSnapDrop(), headHeldDrop());
    }

    /** How far the grabber lets the body down by the time its head comes off (model pixels), with these arms. */
    public static float headSnapDrop() {
        return longArms ? GrabTuning.HEAD_SNAP_DROP : GrabTuning.SHORT_HEAD_SNAP_DROP;
    }

    /** And once its spine is out. */
    public static float headHeldDrop() {
        return longArms ? GrabTuning.HEAD_HELD_DROP : GrabTuning.SHORT_HEAD_HELD_DROP;
    }

    private static float spineOut(float ticks) {
        return Mth.clamp((ticks - GrabTuning.HEAD_SNAP_TICK) / GrabTuning.SPINE_PULL_TICKS, 0.0F, 1.0F);
    }

    /** Where the tearing hand grips {@code limb}, down from its pivot (model pixels): the forearm, just above the knee, or (up) the head. */
    public static float gripLength(Limb limb) {
        return limb.isHead() ? 6.0F : limb.isArm() ? 8.0F : 5.0F;
    }

    /** The grabber's hand ({@link Limb#RIGHT_ARM} or {@link Limb#LEFT_ARM}) nearest to where {@code limb} of the held player is gripped. */
    public static Limb nearestHand(BodyFrame grabber, BodyFrame held, Limb limb) {
        Vec3 grip = held.toWorld(new Vector3f(pullDirection(limb)).mul(gripLength(limb)).add(limb.pivot()));
        double right = grabber.toWorld(Limb.RIGHT_ARM.pivot()).distanceToSqr(grip);
        double left = grabber.toWorld(Limb.LEFT_ARM.pivot()).distanceToSqr(grip);
        return right <= left ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
    }

    /** {@code direction} (model space) turned into the world by {@code frame}. */
    public static Vec3 toWorldDirection(BodyFrame frame, Vector3fc direction) {
        return frame.toWorld(direction).subtract(frame.toWorld(new Vector3f()));
    }
}
