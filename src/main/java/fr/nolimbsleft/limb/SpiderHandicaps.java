package fr.nolimbsleft.limb;

import java.util.function.Predicate;

/**
 * What missing legs change for a spider ({@link SpiderBody}), as {@link Handicaps} does for bodies like a player's: slower with each pair
 * lost; no leap once two are; without any it lies on its belly, neither walks nor climbs, but still bites what comes to it.
 *
 * @param pairs the pairs of legs present, 0 to 4
 */
public record SpiderHandicaps(int pairs) {

    public static SpiderHandicaps of(Predicate<Limb> present) {
        return new SpiderHandicaps((int) Limb.LIMBS.stream().filter(present).count());
    }

    /** Part of its usual speed it keeps. */
    public double speedFactor() {
        return HandicapTuning.SPIDER_SPEED[pairs];
    }

    /** Whether it can jump, and leap at its prey. */
    public boolean canLeap() {
        return pairs >= HandicapTuning.SPIDER_LEAP_PAIRS;
    }

    public boolean canClimb() {
        return pairs > 0;
    }
}
