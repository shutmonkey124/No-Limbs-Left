package fr.nolimbsleft.grab;

import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;

/**
 * How long each part of a tear lasts (ticks), the same for the server, which decides, and the clients, which animate it: of a body
 * held up ({@link GrabTuning}), or of an iron golem climbed on, whose iron holds longer ({@link ClimbTuning}).
 *
 * @param second   when the second of a spider's two legs gives way, the first having gone at {@code first} (0: limbs go one at a time)
 * @param reach    the hand (or both) goes for an arm or the head, and {@code legReach} for a leg
 * @param windup   it pushes the part in before pulling
 * @param lift     once off, the head goes up (its spine coming out, if it has one), then it is held up for {@code show}
 */
public record TearTimes(int reach, int legReach, int windup, int armTension, int legTension, int headTension, int lift, int show, int first, int second) {

    private static final TearTimes HELD = new TearTimes(GrabTuning.TEAR_REACH_TICKS, GrabTuning.TEAR_REACH_TICKS, GrabTuning.TEAR_WINDUP_TICKS,
            GrabTuning.ARM_TENSION_TICKS, GrabTuning.LEG_TENSION_TICKS, GrabTuning.HEAD_TENSION_TICKS, GrabTuning.SPINE_PULL_TICKS, GrabTuning.HEAD_SHOW_TICKS, 0, 0);
    private static final TearTimes LEGS_BY_TWO = new TearTimes(HELD.reach, HELD.legReach, HELD.windup, HELD.armTension, HELD.legTension, HELD.headTension,
            HELD.lift, HELD.show, GrabTuning.SPIDER_FIRST_SNAP_TICK, GrabTuning.SPIDER_SECOND_SNAP_TICK);
    private static final TearTimes CLIMBED = new TearTimes(ClimbTuning.REACH_TICKS, ClimbTuning.LEG_REACH_TICKS, ClimbTuning.WINDUP_TICKS,
            ClimbTuning.ARM_TENSION_TICKS, ClimbTuning.LEG_TENSION_TICKS, ClimbTuning.HEAD_TENSION_TICKS, ClimbTuning.HEAD_LIFT_TICKS, ClimbTuning.HEAD_SHOW_TICKS, 0, 0);

    public static TearTimes of(BodyKind kind) {
        return switch (kind) {
            case IRON -> CLIMBED;
            case CHITIN -> LEGS_BY_TWO;
            default -> HELD;
        };
    }

    public int reach(Limb limb) {
        return limb.isHead() || limb.isArm() ? reach : legReach;
    }

    /** How long {@code limb} is pulled before it gives way. */
    public int tension(Limb limb) {
        return limb.isHead() ? headTension : limb.isArm() ? armTension : legTension;
    }

    /** When the hand begins to pull, from the request. */
    public int pullStart(Limb limb) {
        return reach(limb) + windup;
    }

    /** When {@code limb} (or the head) gives way, from the request: the server takes it off then. */
    public int snap(Limb limb) {
        return second > 0 && !limb.isHead() ? first : pullStart(limb) + tension(limb);
    }

    /** When the head is thrown, from the request. */
    public int headThrow() {
        return snap(Limb.HEAD) + lift + show;
    }

    /** From the request to tear {@code limb} (or the head) off to the hand back on the body. */
    public int total(Limb limb) {
        return limb.isHead() ? headThrow() + GrabTuning.HEAD_FOLLOW_TICKS + GrabTuning.HEAD_RETURN_TICKS
                : Math.max(second, snap(limb)) + GrabTuning.TEAR_FOLLOW_TICKS + GrabTuning.TEAR_RETURN_TICKS;
    }
}
