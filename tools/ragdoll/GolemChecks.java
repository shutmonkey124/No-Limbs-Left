package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.GolemBody;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBuild;
import fr.nolimbsleft.ragdoll.RagdollWorld;
import fr.nolimbsleft.ragdoll.RigidBox;
import fr.nolimbsleft.ragdoll.Solid;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/** A headless iron golem, stiff and heavy, topples over without hopping off the ground, and lies still on its front. */
public final class GolemChecks {

    private static final double PIXEL = Limb.PIXEL * 1.0667;
    private static final int RUNS = 40;
    /** The highest its lowest corner may get off the ground (blocks). */
    private static final double HIGHEST_HOP = 0.12;
    private static final int MOST_TICKS = 160;

    private static final RagdollWorld FLOOR = new RagdollWorld() {
        @Override
        public boolean collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<Solid> into) {
            if (minY <= 0.0) into.add(new Solid(-60, -1, -60, 60, 0, 60, 0.36));
            return true;
        }

        @Override
        public double fluidTop(double x, double y, double z) {
            return Double.NaN;
        }
    };

    private GolemChecks() {}

    private static BodyMeasures golem() {
        float[] arm = {-3, -2.5F, -3, 1, 27.5F, 3};
        float[] leg = {-3.5F, -3, -3, 2.5F, 13, 2};
        float[][] pivots = new float[4][];
        for (Limb limb : Limb.LIMBS) pivots[limb.ordinal()] = new float[] {GolemBody.pivot(limb).x(), GolemBody.pivot(limb).y(), GolemBody.pivot(limb).z()};
        return new BodyMeasures(new float[] {-9, -9, -6, 9, 3, 5}, new float[] {0, -7, 0}, -2, new float[][] {arm, {-1, -2.5F, -3, 3, 27.5F, 3}, leg, leg}, pivots, new float[] {5, 5, 5, 5});
    }

    public static void main(String[] arguments) {
        boolean trace = arguments.length > 0;
        Random random = new Random(5);
        double worst = 0.0;
        int slowest = 0;
        boolean fine = true;
        for (int run = 0; run < (trace ? 1 : RUNS); run++) {
            BodyMeasures measures = golem();
            float[][] turns = new float[5][3];
            float[][] pivots = new float[5][];
            System.arraycopy(measures.pivots(), 0, pivots, 0, 4);
            pivots[4] = measures.torsoPivot();
            Quaterniond lean = new Quaterniond().rotationY(random.nextDouble() * 6.0).rotateZ((random.nextDouble() - 0.5) * 0.15).rotateX((random.nextDouble() - 0.5) * 0.15);
            CorpseRagdoll body = new CorpseRagdoll(measures, PIXEL, new CorpseRagdoll.Stance(new Vector3d(0.5, 0.0, 0.5), lean, turns, pivots), null, 0.0, limb -> true,
                    new double[] {0.55, 0.55, 0.55, 0.55, 0.55}, true, true, LimbBuild.GOLEM.density(), run);
            double highest = 0.0;
            int tick = 0;
            while (tick < MOST_TICKS && !body.ragdoll.isAsleep()) {
                body.giveWay();
                body.ragdoll.advance(FLOOR, List.of(), 1.0);
                double low = lowest(body, measures);
                highest = Math.max(highest, low);
                if (trace) System.out.printf(Locale.ROOT, "%d low %.3f back up %.2f%n", tick, low, back(body));
                tick++;
            }
            worst = Math.max(worst, highest);
            slowest = Math.max(slowest, tick);
            if (highest > HIGHEST_HOP || tick >= MOST_TICKS || back(body) < 0.9) {
                fine = false;
                System.out.printf(Locale.ROOT, "golem %d: hops %.3f, still after %d ticks, its back %.2f up%n", run, highest, tick, back(body));
            }
        }
        System.out.printf(Locale.ROOT, "golems hop at most %.3f blocks, and lie still within %d ticks: %s%n", worst, slowest, fine ? "all fine" : "FAILED");
        if (!fine) System.exit(1);
    }

    private static double back(CorpseRagdoll body) {
        return body.chest.turn(1.0, new Quaternionf()).transform(new Vector3d(0.0, 0.0, 1.0)).y;
    }

    /** The height of the lowest corner of its boxes. */
    private static double lowest(CorpseRagdoll body, BodyMeasures measures) {
        float[] torso = measures.torso();
        double low = corner(body.chest, torso, torso[1], 8.0);
        for (int i = 0; i < 4; i++) low = Math.min(low, corner(body.upper[i], measures.limbs()[i], measures.limbs()[i][1], measures.limbs()[i][4]));
        return low;
    }

    private static double corner(RigidBox box, float[] size, double top, double bottom) {
        Quaternionf turn = box.turn(1.0, new Quaternionf());
        double low = 0.0;
        low -= Math.abs(turn.transform(new Vector3d((size[3] - size[0]) / 2.0 * PIXEL, 0, 0)).y);
        low -= Math.abs(turn.transform(new Vector3d(0, (bottom - top) / 2.0 * PIXEL, 0)).y);
        low -= Math.abs(turn.transform(new Vector3d(0, 0, (size[5] - size[2]) / 2.0 * PIXEL)).y);
        return low + box.position(1.0, new Vector3d()).y;
    }
}
