package fr.nolimbsleft.limb;

import java.util.function.Predicate;

/**
 * What a player's missing limbs change in its own movement, on both sides and whoever moves the player
 * ({@code client.handicap} for vanilla's movement; a mod with a movement of its own reads the same
 * rules). Only what depends on the legs, and on having no limb at all; what arms change on walls belongs
 * to the mod that climbs them. The rules stack:
 * <ul>
 *   <li>one leg: hopping on the foot left, at {@link HandicapTuning#ONE_LEG_SPEED_FACTOR half} the ground
 *       speed, with a weaker jump, never chained;</li>
 *   <li>no legs: crawling on the arms ({@link Crawling} lays the player down), slower with one, no jump;</li>
 *   <li>no limbs at all: no movement of one's own, the body only turns with the camera.</li>
 * </ul>
 * A value, no state: built from the limbs present each time it is needed.
 *
 * @param arms the arms present, 0 to 2
 * @param legs the legs present, 0 to 2
 */
public record Handicaps(int arms, int legs) {

    /** Counts the limbs {@code present} says a player still has. */
    public static Handicaps of(Predicate<Limb> present) {
        int arms = 0;
        int legs = 0;
        for (Limb limb : Limb.LIMBS) {
            if (!present.test(limb)) continue;
            if (limb.isArm()) arms++;
            else legs++;
        }
        return new Handicaps(arms, legs);
    }

    /** Whether anything differs from a whole body's movement. */
    public boolean changesMovement() {
        return legs < 2;
    }

    public boolean isHopping() {
        return legs == 1;
    }

    public boolean isCrawling() {
        return legs == 0;
    }

    /** Whether the movement keys do anything (they only give a direction while crawling). */
    public boolean canMove() {
        return legs > 0 || arms > 0;
    }

    public boolean canJump() {
        return legs > 0;
    }

    /** Whether jumps may follow one another as usual: held jump key, sprint jump's boost. */
    public boolean canChainJumps() {
        return legs == 2;
    }

    /** Part of the usual ground speed left on one's feet (crawling has its own {@link #crawlSpeed}). */
    public double groundSpeedFactor() {
        return legs == 1 ? HandicapTuning.ONE_LEG_SPEED_FACTOR : 1;
    }

    /** Part of the usual jump's vertical speed. */
    public double jumpFactor() {
        return legs == 1 ? HandicapTuning.ONE_LEG_JUMP_FACTOR : 1;
    }

    /**
     * Part of its usual speed a mob keeps ({@code server.MobHandicaps}, which has no movement keys to
     * scale): half on one leg, a crawl's share of a walk without legs.
     */
    public double mobSpeedFactor() {
        return legs > 0 ? groundSpeedFactor() : crawlSpeed() / HandicapTuning.WALK_SPEED;
    }

    /** Top speed of a crawl, in blocks per tick: on both arms, on one, or none. */
    public double crawlSpeed() {
        return switch (arms) {
            case 2 -> HandicapTuning.CRAWL_SPEED;
            case 1 -> HandicapTuning.ONE_ARM_CRAWL_SPEED;
            default -> 0;
        };
    }
}
