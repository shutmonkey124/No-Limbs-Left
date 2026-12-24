import fr.nolimbsleft.ragdoll.Blow;
import fr.nolimbsleft.ragdoll.RigidBox;
import org.joml.Vector3d;

import java.util.List;
import java.util.Locale;

/**
 * Checks the blows struck on what lies on the ground, without the game ({@code python tools/ragdoll_checks.py blows}): an arm, a head,
 * half a body and a whole one, struck from two blocks away, in the middle, then on either side: how far each goes and which
 * way, that it stays above the ground, and comes to rest.
 */
public final class BlowChecks {

    private static final double EYES = 1.62;
    private static final double AWAY = 2.0;
    private static int failures;

    private BlowChecks() {}

    private static void expect(boolean holds, String what) {
        if (holds) return;
        failures++;
        System.out.println("  FAILED " + what);
    }

    private static RagdollChecks.Thing thing(int which) {
        return switch (which) {
            case 0 -> RagdollChecks.head(0.0, 0.4, 0.0, RagdollChecks.standing(0.3));
            case 1 -> RagdollChecks.arm(0.0, 0.4, 0.0, RagdollChecks.onBack(0.5));
            case 2 -> RagdollChecks.body(0.0, 0.3, 0.0, RagdollChecks.onBack(1.2), 1.0, 1);
            default -> RagdollChecks.body(0.0, 0.3, 0.0, RagdollChecks.onBack(1.2), 1.0, 0);
        };
    }

    private static final String[] NAMES = {"head", "arm", "half a body", "body"};
    /** How far each must go struck in its middle, at least and at most (blocks): further than it is pushed at a walk. */
    private static final double[][] FAR = {{3.0, 8.0}, {3.0, 8.0}, {1.0, 3.5}, {0.6, 2.5}};

    public static void main(String[] arguments) {
        for (int which = 0; which < NAMES.length; which++) {
            double[] aside = new double[3];
            for (int side = -1; side <= 1; side++) {
                for (double strength : side == 0 ? new double[] {0.2, 1.0, 1.4} : new double[] {1.0}) {
                    RagdollChecks.Blocks floor = new RagdollChecks.Blocks().add(-60.0, -1.0, -60.0, 60.0, 0.0, 60.0);
                    RagdollChecks.Thing thing = thing(which);
                    for (int i = 0; i < 200 && !thing.ragdoll.isAsleep(); i++) thing.ragdoll.tick(floor, List.of());
                    // The box struck: the head, the forearm, the chest.
                    Vector3d from = RagdollChecks.middle(thing);
                    Vector3d target = nearest(thing, from);
                    Vector3d eyes = new Vector3d(target.x, EYES, target.z - AWAY);
                    Vector3d aim = new Vector3d(target).add(side * (which < 2 ? 0.12 : 0.45), 0.0, 0.0);
                    Vector3d way = aim.sub(eyes, new Vector3d()).normalize();
                    Blow.Aim met = thing.ragdoll.aim(eyes.x, eyes.y, eyes.z, way.x, way.y, way.z, 3.0, 0.06);
                    expect(met != null, NAMES[which] + ": the blow misses");
                    if (met == null) continue;
                    thing.ragdoll.strike(met.strike(way.x, way.y, way.z, strength));
                    double highest = 0.0;
                    double deepest = 0.0;
                    int ticks = 0;
                    while (ticks < 300 && !thing.ragdoll.isAsleep()) {
                        thing.ragdoll.tick(floor, List.of());
                        highest = Math.max(highest, RagdollChecks.middle(thing).y);
                        deepest = Math.max(deepest, RagdollChecks.depth(thing, floor));
                        ticks++;
                    }
                    Vector3d gone = RagdollChecks.middle(thing).sub(from);
                    System.out.println(String.format(Locale.ROOT, "%-12s strength %.1f, side %2d: goes %5.2f away, %5.2f aside, up to %.2f high, %d ticks, %.3f deep",
                            NAMES[which], strength, side, gone.z, gone.x, highest, ticks, deepest));
                    expect(gone.isFinite() && thing.ragdoll.isAsleep(), NAMES[which] + ": it does not come to rest");
                    expect(deepest < 0.12, NAMES[which] + ": it goes into the ground");
                    if (side == 0 && strength == 1.0) expect(gone.z > FAR[which][0] && gone.z < FAR[which][1], NAMES[which] + ": it goes " + gone.z);
                    if (strength == 1.0) aside[side + 1] = gone.x;
                }
            }
            expect(aside[0] > aside[2] + 0.2, NAMES[which] + ": struck on one side it does not go to the other");
        }
        System.out.println(failures == 0 ? "blows: all fine" : "blows: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static Vector3d nearest(RagdollChecks.Thing thing, Vector3d to) {
        Vector3d best = null;
        for (RigidBox box : thing.ragdoll.boxes()) {
            Vector3d at = box.position(1.0, new Vector3d());
            if (best == null || at.distanceSquared(to) < best.distanceSquared(to)) best = at;
        }
        return best;
    }
}
