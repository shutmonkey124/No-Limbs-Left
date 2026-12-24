package fr.nolimbsleft.limb;

/**
 * Settings of what missing legs (and, without legs, arms) change in a player's own movement
 * ({@link Handicaps}). Speeds in blocks per tick.
 */
public final class HandicapTuning {

    private HandicapTuning() {}

    /** With one leg, the player hops: this part of the usual ground speed (walking or sprinting)... */
    public static final double ONE_LEG_SPEED_FACTOR = 0.5;
    /** ...with this vertical speed for each hop, relaunched on every landing with a key held (about 0.4 block high, 7 ticks long)... */
    public static final double HOP_VELOCITY = 0.22;
    /** ...and a jump of this part of the usual vertical speed (about 0.8 block high instead of 1.25), never chained. */
    public static final double ONE_LEG_JUMP_FACTOR = 0.8;
    /**
     * Share of the ground speed vanilla's movement keeps while hopping (mostly in the air, where it
     * accelerates less), measured the same walking and sprinting: the keys are scaled by
     * {@link #ONE_LEG_SPEED_FACTOR} over it, so that the hops do go at that part of the speed.
     */
    public static final double VANILLA_HOP_SPEED_SHARE = 0.876;
    /** Without legs, the player crawls on its arms: top speed with both (1 m/s)... */
    public static final double CRAWL_SPEED = 0.05;
    /** ...or with one. */
    public static final double ONE_ARM_CRAWL_SPEED = 0.025;
    /**
     * A player's walking speed: a mob without legs crawls at its speed times the crawl's share of this
     * (about a quarter on both arms), the way a player crawls at a quarter of their walk.
     */
    public static final double WALK_SPEED = 0.2159;
    /** Part of its speed a spider keeps on so many pairs of legs, none to all four; and how many it takes to leap. */
    static final double[] SPIDER_SPEED = {0.0, 0.18, 0.42, 0.7, 1.0};
    static final int SPIDER_LEAP_PAIRS = 3;
}
