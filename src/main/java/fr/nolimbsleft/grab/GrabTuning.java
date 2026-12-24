package fr.nolimbsleft.grab;

import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;

/**
 * The settings of grabbing a player and tearing a limb off, shared by the server (which decides) and
 * the clients (which animate it from the same numbers). Distances in blocks at scale 1, times in ticks.
 */
public final class GrabTuning {

    /** How far a player can be grabbed: from the grabber's eyes to the nearest point of the target's box (about an arm's length). */
    public static final double REACH = 1.4;
    /** The held player's feet, ahead of the grabber's (blocks, along the grabber's facing). */
    public static final double HOLD_FORWARD = 0.5;
    /** The held player's feet, above the grabber's: lifted off the ground, their ribs at the grabber's hands. */
    public static final double HOLD_HEIGHT = 0.42;
    /**
     * With long arms ({@link GrabGeometry#longArms}): the held player's feet this far ahead, so that their
     * body is about this far in front of the grabber's eyes and seen whole, and this much higher.
     */
    public static final double LONG_ARMS_HOLD_FORWARD = 1.5;
    public static final double LONG_ARMS_HOLD_HEIGHT = 0.7;
    /** The same for a creeper, whose body is shorter: with long arms its face is before the grabber's eyes, else its chin just above them. */
    public static final double CREEPER_HOLD_FORWARD = 0.7;
    public static final double CREEPER_HOLD_HEIGHT = 0.75;
    public static final double CREEPER_LONG_ARMS_HOLD_HEIGHT = 0.42;
    /** With long arms, how long the grabber's arms grow while holding someone (multiplier of each segment). */
    public static final float ARM_LENGTH_FACTOR = 3.1F;
    /** A held spider's thorax: this far ahead, and this high. Its face is turned up by this much (degrees), its belly to the grabber. */
    public static final double LONG_ARMS_SPIDER_FORWARD = 1.55;
    public static final double LONG_ARMS_SPIDER_HEIGHT = 1.15;
    public static final float LONG_ARMS_SPIDER_PITCH = 50.0F;
    /** With arms of normal length, close to them, lower and steeper: they look over it. */
    public static final double SPIDER_FORWARD = 0.92;
    public static final double SPIDER_HEIGHT = 0.72;
    public static final float SPIDER_PITCH = 62.0F;
    /** The grabber's movement speed while holding someone (multiplier). */
    public static final double HOLDING_SPEED = 0.55;
    /** The grabber's jump strength while holding someone (multiplier). */
    public static final double HOLDING_JUMP = 0.65;

    // --- A creeper's fuse in a grabber's hands ({@link HeldFuse}; vanilla's: 30 ticks) ---

    /** From the grab to the explosion, its fuse not lit yet; and at the very least, about to explode already: time to open the wheel. */
    public static final float FUSE_TICKS = 140.0F;
    public static final float LIT_FUSE_TICKS = 60.0F;
    /** Put out, how fast it goes back down (vanilla: 1 per tick). */
    public static final float FUSE_OUT_SPEED = 1.5F;

    // --- Tearing a limb off, ticks from the request ---

    /** The tearing hand lets go of the body and grips the limb. */
    public static final int TEAR_REACH_TICKS = 5;
    /** Anticipation: the hand pushes the limb in a little before pulling. */
    public static final int TEAR_WINDUP_TICKS = 3;
    /**
     * Tension: the hand pulls, the limb holds, then gives little by little ({@code client.grab.LimbTear});
     * a hip holds longer than a shoulder.
     */
    public static final int ARM_TENSION_TICKS = 18;
    public static final int LEG_TENSION_TICKS = 23;
    /** After the snap, the hand carries on with the pull, then comes back to the body. */
    public static final int TEAR_FOLLOW_TICKS = 4;
    public static final int TEAR_RETURN_TICKS = 8;
    /** How far out of its joint the limb is when the last of it gives way (model pixels along the pull): thrown from there. */
    public static final float TEAR_SNAP_PULL = 7.5F;

    /**
     * A spider's legs go two at a time, one after the other in one tear: the first gives way then, the hand going straight on to the
     * second, quicker (ticks from the request).
     */
    public static final int SPIDER_FIRST_SNAP_TICK = 23;
    public static final int SPIDER_SECOND_SNAP_TICK = SPIDER_FIRST_SNAP_TICK + 14;

    // --- Tearing the head off, ticks from the request: the spine comes out with it ---

    /** The hand lets go of the body and grips the top of the head. */
    public static final int HEAD_REACH_TICKS = 5;
    /** Anticipation: the head pushed down into the neck. */
    public static final int HEAD_WINDUP_TICKS = 3;
    /** Tension: the head pulled up, the neck holds, then gives little by little ({@code client.grab.HeadTear}). */
    public static final int HEAD_TENSION_TICKS = 22;
    /** The neck gives way: the server takes the head off then (the head stays in the hand). */
    public static final int HEAD_SNAP_TICK = HEAD_REACH_TICKS + HEAD_WINDUP_TICKS + HEAD_TENSION_TICKS;
    /** The spine is pulled out of the body, in heaves. */
    public static final int SPINE_PULL_TICKS = 15;
    /** The head held up, the spine dangling under it, then thrown away: the server throws it then. */
    public static final int HEAD_SHOW_TICKS = 7;
    public static final int HEAD_THROW_TICK = HEAD_SNAP_TICK + SPINE_PULL_TICKS + HEAD_SHOW_TICKS;
    /** After the throw, the hand carries on, then comes back to the body. */
    public static final int HEAD_FOLLOW_TICKS = 3;
    public static final int HEAD_RETURN_TICKS = 5;
    /** From the request to the hand back on the body. */
    public static final int HEAD_TOTAL_TICKS = HEAD_THROW_TICK + HEAD_FOLLOW_TICKS + HEAD_RETURN_TICKS;

    /** How far the head is pushed down before the pull, and up when it comes off, its neck torn through (model pixels along the pull). */
    public static final float HEAD_WINDUP_PUSH = 0.5F;
    public static final float HEAD_SNAP_LIFT = 6.5F;
    /** How far up it is held once the spine is all out: a little further than the spine is long. */
    public static final float HEAD_HELD_LIFT = 15.5F;
    /**
     * Meanwhile the grabber lets the body down, by this much as the head comes off and once the spine is out
     * (model pixels): the head stays within their reach and sight.
     */
    public static final float HEAD_SNAP_DROP = 2.5F;
    public static final float HEAD_HELD_DROP = 9.5F;
    /** With arms of normal length, much further, to stay within their reach: the body sinks on its knees. */
    public static final float SHORT_HEAD_SNAP_DROP = 8.5F;
    public static final float SHORT_HEAD_HELD_DROP = 17.4F;
    /** How fast the thrown head flies off (blocks per tick) and up. */
    public static final double HEAD_THROW_SPEED = 0.42;
    public static final double HEAD_THROW_UP = 0.16;

    // --- Splitting the body in half, ticks from the request ---

    /** The body is set down on its feet in front of the grabber. */
    public static final int SPLIT_LOWER_TICKS = 7;
    /** Both hands leave the ribs and take the skull, one on each side. */
    public static final int SPLIT_REACH_TICKS = 5;
    /** Anticipation: the hands squeeze the skull. */
    public static final int SPLIT_WINDUP_TICKS = 4;
    /**
     * The tear runs down the middle, from the top of the head to the crotch, both halves bending away; in
     * fits and starts, as the body holds and gives ({@code client.grab.SplitTear}).
     */
    public static final int SPLIT_TEAR_TICKS = 45;
    /** The halves come apart, fall to either side, bounce and come to rest. */
    public static final int SPLIT_FALL_TICKS = 14;
    public static final int SPLIT_TEAR_TICK = SPLIT_LOWER_TICKS + SPLIT_REACH_TICKS + SPLIT_WINDUP_TICKS;
    public static final int SPLIT_APART_TICK = SPLIT_TEAR_TICK + SPLIT_TEAR_TICKS;
    public static final int SPLIT_LAID_TICK = SPLIT_APART_TICK + SPLIT_FALL_TICKS;
    /**
     * The server lets go of the halves and the body dies this long after they lie on the ground, so that
     * every client has played the fall to its end first (each plays it from when it heard of the split).
     */
    public static final int SPLIT_KILL_TICK = SPLIT_LAID_TICK + 10;

    /** How fast the torn-off limb flies off in the pull's direction (blocks per tick). */
    public static final double TEAR_THROW_SPEED = 0.42;
    /** And up, so that it arcs before landing. */
    public static final double TEAR_THROW_UP = 0.12;

    private GrabTuning() {}

    /** How long {@code limb} is pulled before it gives way. */
    public static int tensionTicks(Limb limb) {
        return limb.isHead() ? HEAD_TENSION_TICKS : limb.isArm() ? ARM_TENSION_TICKS : LEG_TENSION_TICKS;
    }

    /** When {@code limb} (or the head) gives way, in ticks from the request: the server takes it off then. */
    public static int snapTick(Limb limb) {
        return limb.isHead() ? HEAD_SNAP_TICK : TEAR_REACH_TICKS + TEAR_WINDUP_TICKS + tensionTicks(limb);
    }

    /** Whether tearing {@code limb} off a body built as {@code plan} takes a pair of legs, one after the other. */
    public static boolean tearsLegs(BodyPlan plan, Limb limb) {
        return plan == BodyPlan.SPIDER && !limb.isHead();
    }

    /** From the request to tear {@code limb} (or the head) off to the hand back on the body. */
    public static int totalTicks(Limb limb) {
        return limb.isHead() ? HEAD_TOTAL_TICKS : snapTick(limb) + TEAR_FOLLOW_TICKS + TEAR_RETURN_TICKS;
    }
}
