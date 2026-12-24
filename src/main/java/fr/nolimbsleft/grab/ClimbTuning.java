package fr.nolimbsleft.grab;

/**
 * The settings of climbing on an iron golem, shared by the server (which walks it about and throws the climber off) and the
 * clients (which place and animate both from the same numbers). Times in ticks, places in the golem's model pixels (y down), angles in degrees.
 */
public final class ClimbTuning {

    // --- Tearing, longer than flesh ---

    static final int REACH_TICKS = 8;
    /** Sliding down its back first. */
    static final int LEG_REACH_TICKS = 12;
    static final int WINDUP_TICKS = 4;
    static final int ARM_TENSION_TICKS = 34;
    static final int LEG_TENSION_TICKS = 40;
    static final int HEAD_TENSION_TICKS = 44;
    static final int HEAD_LIFT_TICKS = 8;
    static final int HEAD_SHOW_TICKS = 7;
    /** What is torn off is thrown this fast (blocks per tick), and up: heavy. */
    public static final double THROW_SPEED = 0.24;
    public static final double THROW_UP = 0.1;

    // --- On its back ---

    /** Getting on to it, round its side if need be. */
    static final int LEAP_TICKS = 11;
    /** Going round, this much wider half way (blocks), and higher. */
    static final double LEAP_WIDE = 0.45;
    static final double LEAP_HIGH = 0.3;
    /** The climber's soles: clinging to its shoulders; pulling the head up; towards an arm; down at a hip. */
    public static final float FEET_Y = 5.0F;
    static final float FEET_Z = 7.5F;
    static final float HEAD_FEET_Y = 3.5F;
    static final float ARM_FEET_X = 4.5F;
    static final float ARM_FEET_Y = 5.0F;
    static final float LEG_FEET_X = 6.5F;
    public static final float LEG_FEET_Y = 20.0F;
    static final float LEG_FEET_Z = 13.0F;
    /** How fast the climber gets from one to another (share of the way per tick). */
    static final float SHIFT = 0.24F;

    // --- How it fights back ---

    /** It throws the climber off after this long, once no tear is under way. */
    static final int HOLD_TICKS = 130;
    /** A part torn off, it does within this long, whatever was left. */
    static final int ENRAGED_TICKS = 26;
    /** Its last bucks, the hardest, begin this long before. */
    static final int WARNING_TICKS = 34;
    /** How far it bucks and rolls at its calmest and its wildest, and how much of that is left while something is torn off it. */
    static final float CALM_BUCK = 3.0F;
    static final float WILD_BUCK = 9.0F;
    static final float TORN_SHARE = 0.55F;
    static final float BUCK_PERIOD = 25.0F;
    static final float FURY_FOLLOW = 0.1F;

    /** Its walk under a climber: a share of its speed; and while something is torn off it. */
    public static final double STAGGER_SPEED = 0.75;
    public static final double TORN_SPEED = 0.25;
    /** It turns this fast at most (degrees per tick), another way every so often. */
    public static final float TURN_SPEED = 4.5F;
    public static final float TURN_FOLLOW = 0.12F;
    public static final int TURN_MIN_TICKS = 14;
    public static final int TURN_MORE_TICKS = 20;
    /** It looks for the climber over its shoulders: how far, how often. */
    public static final float LOOK_BACK = 60.0F;
    public static final float LOOK_PERIOD = 34.0F;

    /** The climber thrown off: backwards and up (blocks per tick), and how much further than anyone they fall unhurt (blocks). */
    public static final double FLING_SPEED = 0.62;
    public static final double FLING_UP = 0.46;
    public static final float FLING_GRACE = 5.0F;
    /** Letting go, they come down this far behind its middle (blocks). */
    public static final double DROP_BEHIND = 1.15;

    /** The climber's view may turn this far from the way the golem faces (degrees). */
    public static final float VIEW_TURN = 110.0F;

    // --- Without legs ---

    /** The torso comes down on the ground in this long, from standing on the stumps of its hips. */
    public static final int SINK_TICKS = 9;

    private ClimbTuning() {}
}
