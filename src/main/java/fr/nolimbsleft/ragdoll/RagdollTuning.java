package fr.nolimbsleft.ragdoll;

/** Settings of the ragdolls, the same on both sides. Lengths in blocks, times in ticks, angles in radians, masses in player's bodies. */
public final class RagdollTuning {

    private RagdollTuning() {}

    // --- Motion ---

    public static final double GRAVITY = 0.045;
    /** Speed lost to the air, per tick. */
    public static final double AIR_DRAG = 0.015;
    static final double SPIN_DRAG = 0.04;
    public static final double MAX_SPEED = 3.0;
    static final double MAX_SPIN = 2.0;
    /** Share of the speed it hits something at that it bounces off with, and the slowest speed it bounces at. */
    static final double BOUNCE = 0.12;
    static final double MIN_BOUNCE_SPEED = 0.12;

    // --- Solving ---

    /** Steps in a tick, and at most, when it goes fast: none moves further than this share of its half thickness in a step. */
    static final int SUBSTEPS = 10;
    static final int MAX_SUBSTEPS = 36;
    /**
     * A box that rolls about its length this many times more easily than it swings (a player's limb: 1.6, a skeleton's: 5, an
     * enderman's: 28) is slender: it rolls no more easily than that, and takes more steps, or its joints and the ground
     * never agree and it trembles.
     */
    static final double SLENDER = 6.0;
    static final int SLENDER_SUBSTEPS = 20;
    static final double STEP_SHARE = 0.7;
    /** What is found inside a wall comes out this fast (blocks per tick). */
    static final double RECOVERY = 0.12;
    /** How much of what is beyond a joint's limit is taken back, each step. */
    static final double LIMIT_SHARE = 0.35;
    /** At most this much of it (radians per tick): a joint forced by a heavy body on the ground gives, it does not wedge it there. */
    static final double LIMIT_FORCE = 0.1;
    /** The same for an elbow or a knee bent sideways. */
    static final double HINGE_FORCE = 0.3;
    /** Two parts of a body are kept apart as if they were this much thinner: they may touch and rub at the joints. */
    static final double SELF_SHARE = 0.72;
    static final double SELF_FIRMNESS = 0.25;

    // --- Rest ---

    /** Moving less than this in a tick (its fastest point), it is calm; calm for so long, it settles over as many ticks, and sleeps. */
    static final double CALM_SPEED = 0.014;
    static final int CALM_TICKS = 10;
    static final int SETTLE_TICKS = 12;
    /**
     * Held up, and no point of it further than this from where it was so many ticks ago, it only trembles: calm too, however
     * fast. A little further every tick it has been awake, neither pushed nor in the air, up to the most; going steadily, it would
     * still be slower than {@code CALM_SPEED}.
     */
    static final double TREMBLE_REACH = 0.1;
    static final double TREMBLE_GROWTH = 0.001;
    static final double TREMBLE_MOST = 0.3;
    static final int TREMBLE_TICKS = 30;
    /** Asleep, it looks this often whether the blocks around it are still the same. */
    static final int WATCH_TICKS = 2;

    // --- Players ---

    static final double PUSH_MIN_SPEED = 0.03;
    /**
     * How fast something weighing nothing leaves: this times the cube of the walker's speed, a knock at a walk (0.216:
     * 0.2 blocks per tick), a kick at a run (0.28: 0.44), at most so fast; half of it at this weight (body masses).
     */
    static final double PUSH_KICK = 20.0;
    static final double PUSH_MOST = 0.75;
    static final double PUSH_WEIGHT = 0.3;
    /** Some of it upwards, for something light; and how much to the side the thing already is on. */
    static final double PUSH_UP = 0.4;
    static final double PUSH_ASIDE = 0.6;
    /** The most a walker gives in a tick (body masses times blocks per tick): a heavy body starts slowly. */
    static final double PUSH_STRENGTH = 0.08;
    /**
     * Something heavy is shoved along instead: not at all up to the first weight (a leg torn off weighs less), wholly from the
     * second on (half a body). It goes at this share of the walker's speed, times that speed, over its weight and
     * {@code HAUL_WEIGHT} more; at most at that share of it.
     */
    static final double HAUL_FROM = 0.25;
    static final double HAUL_WHOLE = 0.45;
    static final double HAUL_SHARE = 5.9;
    static final double HAUL_WEIGHT = 0.9;
    static final double HAUL_MOST = 0.97;
    /** The most a walker gives it in a tick (body masses times blocks per tick). */
    static final double HAUL_STRENGTH = 0.35;
    /** No longer shoved, what lies on the ground stops: this share of its speed lost per tick, for so long. */
    static final double HAUL_BRAKE = 0.3;
    static final int HAUL_TICKS = 8;

    // --- Blows ---

    /** How fast something weighing nothing leaves a full blow (blocks per tick), and the weight (body masses) that halves it. */
    static final double BLOW_SPEED = 0.49;
    static final double BLOW_WEIGHT = 2.6;
    /** The share of it the whole thing takes at once; the rest goes to the box struck, which drags the others along. */
    static final double BLOW_SPREAD = 0.5;
    /** The most the box struck gains over the rest (blocks per tick). */
    static final double BLOW_JOLT = 0.8;
    /** Struck off its middle, it goes off to the other side: how much of that, against the way of the blow. */
    static final double BLOW_GLANCE = 0.9;
    /** Upwards, for something light; and how much of the blow's lever turns it. */
    static final double BLOW_UP = 0.5;
    static final double BLOW_SPIN = 0.45;

    // --- Fluids ---

    /** Weight carried by the fluid, whole under water: a little more than its own, it floats. */
    static final double BUOYANCY = 1.3;
    static final double FLUID_DRAG = 0.14;

    // --- Shares of a body's mass ---

    public static final double PELVIS_MASS = 0.22;
    public static final double CHEST_MASS = 0.28;
    public static final double HEAD_MASS = 0.08;
    public static final double UPPER_ARM_MASS = 0.028;
    public static final double FOREARM_MASS = 0.022;
    public static final double THIGH_MASS = 0.105;
    public static final double SHIN_MASS = 0.065;

    // --- Joints: how far they go, how much the flesh around them slows them (share of the turning lost per tick) ---

    static final double ELBOW_MAX = 2.2;
    static final double KNEE_MAX = 2.2;
    static final double SHOULDER_CONE = 1.75;
    static final double SHOULDER_TWIST = 1.2;
    static final double HIP_CONE = 1.12;
    static final double HIP_TWIST = 0.6;
    static final double WAIST_CONE = 0.95;
    static final double WAIST_TWIST = 0.6;
    static final double NECK_CONE = 0.8;
    static final double NECK_TWIST = 1.0;
    static final double RIVET_CONE = 0.5;
    static final double RIVET_TWIST = 0.12;
    static final double RIVET_DAMPING = 0.75;
    /** Limp flesh still unfolds, weakly (radians per tick, per tick; the weight of a limb turns it by about 0.13): knees and elbows to this bend. */
    static final double REST_PULL = 0.12;
    static final double REST_SHARE = 0.1;
    static final double ELBOW_REST = 0.45;
    static final double KNEE_REST = 0.3;
    static final double LIMB_DAMPING = 0.35;
    static final double TRUNK_DAMPING = 0.5;
    /** The same at a limit, but in one step: it stops there, without springing back. */
    static final double TAUT_DAMPING = 0.5;
}
