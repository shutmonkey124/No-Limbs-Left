package fr.nolimbsleft.client.pose;

/**
 * Settings of the limbs the mod poses itself: the arms of a player crawling without legs
 * ({@link CrawlStroke}). Lengths in blocks for a player of scale 1 (they follow the player's scale), or
 * in model pixels where said.
 */
public final class PoseTuning {

    // --- Crawling without legs (CrawlStroke), in model pixels of the lying model ---

    /**
     * The lying model is drawn this far (blocks) below vanilla's, which floats in the middle of its
     * 0.6 block box (the chest 0.18 above the ground): the chest then lies on the ground.
     */
    static final double CRAWL_BODY_DROP = 0.15;
    /** Where a hand reaches to, ahead of its shoulder (towards the head)... */
    static final float CRAWL_REACH = 8.0F;
    /** ...and pulls back to, behind its shoulder: the stroke, 10 pixels (0.59 block) along the ground. */
    static final float CRAWL_PULL_BACK = 2.0F;
    /**
     * A hand ahead is this far out of its shoulder, and pulled back beside it, this far: the elbow
     * goes out and up (the arm cannot fold tighter, TwoBoneIk.MAX_BEND).
     */
    static final float CRAWL_HAND_OUT_AHEAD = 1.0F;
    static final float CRAWL_HAND_OUT_BEHIND = 4.5F;
    /** Height of a hand on the ground, from the shoulders' plane (2.6 pixels above the ground once dropped). */
    static final float CRAWL_HAND_GROUND = -0.6F;
    /** How high a hand lifts off the ground on its way forward. */
    static final float CRAWL_HAND_LIFT = 2.5F;
    /** With one arm, the part of each stroke the hand is on the ground (it then comes back quickly). */
    static final float ONE_ARM_CRAWL_PULL_SHARE = 0.7F;

    private PoseTuning() {}
}
