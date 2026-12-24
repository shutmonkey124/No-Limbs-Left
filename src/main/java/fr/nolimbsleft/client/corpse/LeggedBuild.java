package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.SpiderBody;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.Arrays;

/**
 * How a trunk on legs falls ({@link LeggedRagdoll}), by {@link BodyPlan}. Masses in player's bodies, angles in radians, directions in the
 * body's axes (+x its right, +y up, +z its back).
 *
 * @param trunk how heavy each box of the trunk is
 * @param legs  its legs, in the order of its model's ({@link LeggedParts})
 * @param apart the pairs of legs that could go through each other
 * @param flat  how hard it goes over (radians per tick, per tick) while it is on end, too long to stay so; 0: it may
 * @param lean  how much faster its trunk goes over every tick, its legs giving way (blocks per tick, for a player's size)
 */
record LeggedBuild(double[] trunk, Leg[] legs, int[][] apart, double flat, double lean) {

    /**
     * A leg on its hip.
     *
     * @param middle the middle of where it can point, {@code cone} how far from there, {@code twist} how far it turns
     * @param rest   where it goes back to point, limp, and how hard ({@code pull}: radians per tick, per tick)
     */
    record Leg(double mass, Vector3dc middle, double cone, double twist, Vector3dc rest, double pull) {}

    private static final Vector3dc DOWN = new Vector3d(0.0, -1.0, 0.0);

    /** Short stout feet, right front, left front, right hind, left hind. */
    private static final LeggedBuild CREEPER = new LeggedBuild(new double[] {0.5}, creeperFeet(), new int[][] {{0, 1}, {2, 3}, {0, 2}, {1, 3}}, 0.0, 0.042);

    private static Leg[] creeperFeet() {
        Leg[] feet = new Leg[4];
        Arrays.fill(feet, new Leg(0.06, DOWN, 0.75, 0.3, DOWN, 0.12));
        return feet;
    }

    /** How far down (radians) its legs point, curled in. */
    private static final double SPIDER_CURL = Math.toRadians(125.0);
    /**
     * Eight long legs, light, that curl in under it, as {@link SpiderBody} has them: a dead spider's do. Those next to each other start
     * out in each other, at the hip: they are let through.
     */
    private static final LeggedBuild SPIDER = new LeggedBuild(new double[] {0.16, 0.3}, spiderLegs(), new int[0][], 0.034, 0.05);

    private static Leg[] spiderLegs() {
        Leg[] legs = new Leg[SpiderBody.LEGS];
        for (int leg = 0; leg < legs.length; leg++) {
            legs[leg] = new Leg(0.018, pointing(leg, SpiderBody.restDown(leg)), 1.5, 0.5, pointing(leg, SPIDER_CURL), 0.2);
        }
        return legs;
    }

    /** Where {@code leg} points, so far {@code down} (radians). */
    private static Vector3dc pointing(int leg, double down) {
        double back = SpiderBody.restBack(leg);
        double out = Math.cos(back) * Math.cos(down);
        return new Vector3d(SpiderBody.isRight(leg) ? out : -out, -Math.cos(back) * Math.sin(down), Math.sin(back));
    }

    /** How a body of {@code plan} falls, null if it is not a trunk on legs. */
    static LeggedBuild of(BodyPlan plan) {
        return plan == BodyPlan.CREEPER ? CREEPER : plan == BodyPlan.SPIDER ? SPIDER : null;
    }
}
