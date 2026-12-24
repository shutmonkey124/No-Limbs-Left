package fr.nolimbsleft.client.gore;

/**
 * Every setting of the spine a torn-off head pulls out ({@link Spine}, {@link Decapitations}): its
 * physics, how it hands over from the grabber's hand to the thrown head, its blood and sounds. Distances
 * in blocks, accelerations in blocks per tick per tick, angles in radians, times in ticks unless named
 * otherwise; its size is common ({@code limb.LimbTuning}).
 */
final class SpineTuning {

    private SpineTuning() {}

    // --- Physics (each vertebra a link of a chain, held at the skull) ---

    /** A little lighter than the falling limbs: it swings rather than drops. */
    static final double GRAVITY = 0.03;
    /** Speed kept per tick in the air. */
    static final double DAMPING = 0.95;
    /** Passes over the links each tick: more, the stiffer and truer the chain. */
    static final int ITERATIONS = 10;
    /** Furthest one vertebra turns from the next (radians): it bends, but never folds onto itself. */
    static final float MAX_BEND = 0.25F;
    /** Share of the way back to straight each vertebra goes per tick: a spine, not a rope, yet it sags under its weight. */
    static final float STIFFNESS = 0.25F;
    /** Furthest a link turns in a tick (radians): thrown about, a spine never flips over at once. */
    static final double MAX_TURN = 0.8;
    /** Fastest a vertebra moves (blocks per tick). */
    static final double MAX_SPEED = 0.6;
    /** While it comes out, the spine out of the body is this share of the way from the skull to the hole: never pulled taut. */
    static final float SLACK = 0.92F;
    /** On the ground, the share of a vertebra's sliding kept per tick. */
    static final double GROUND_FRICTION = 0.5;
    /** A vertebra on the ground pushed less than this in a tick (blocks) does not slide at all. */
    static final double STATIC_SLIP = 0.015;
    /** A vertebra this close above its rest height (model pixels) still touches what it lies on. */
    static final float CONTACT_MARGIN = 0.25F;
    /** A vertebra rests this far above what it lies on (model pixels: half its thickness). */
    static final float REST_HEIGHT = 0.75F;
    /** The first vertebrae follow the skull exactly between ticks, the next less and less: this many. */
    static final int ROOT_FOLLOW = 3;

    /** As its last vertebra tears free of the body, its tail whips up and aside this fast (blocks per tick). */
    static final double WHIP_UP = 0.1;
    static final double WHIP_ASIDE = 0.2;

    // --- From the hand to the thrown head ---

    /** The head the server threw starts where the hand held it, and goes its own way over this long. */
    static final float HANDOFF_TICKS = 5.0F;
    /** A head torn off whose thrown entity never shows up is forgotten after this long. */
    static final int LOST_TICKS = 60;

    // --- Blood and sounds ---

    /** Chance per tick of a drop from the spine's torn end, for this long after the tear. */
    static final float DRIP_CHANCE = 0.35F;
    static final int DRIP_TICKS = 160;
    /** Each vertebra coming out of the body cracks. */
    static final float POP_VOLUME = 0.7F;
}
