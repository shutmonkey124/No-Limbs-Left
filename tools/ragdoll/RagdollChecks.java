import fr.nolimbsleft.ragdoll.BodyJoints;
import fr.nolimbsleft.ragdoll.Joint;
import fr.nolimbsleft.ragdoll.Pusher;
import fr.nolimbsleft.ragdoll.Ragdoll;
import fr.nolimbsleft.ragdoll.RagdollTuning;
import fr.nolimbsleft.ragdoll.RagdollWorld;
import fr.nolimbsleft.ragdoll.RigidBox;
import fr.nolimbsleft.ragdoll.Solid;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checks the ragdolls without the game, in a few seconds: run {@code python tools/ragdoll_checks.py}. Bodies, halves, limbs and heads
 * are dropped, thrown and walked into in small worlds of boxes; for each, the deepest it went into a block, the widest
 * a joint opened, how long it took to sleep, what a tick costs, and what must hold there.
 */
public final class RagdollChecks {

    private static final double PIXEL = 0.9375 / 16.0;
    private static final double GAP = 0.5 * PIXEL;
    private static final double STONE = 0.36;

    /** A world of a few boxes. */
    static final class Blocks implements RagdollWorld {
        final List<Solid> solids = new ArrayList<>();
        double water = Double.NaN;

        Blocks add(double x0, double y0, double z0, double x1, double y1, double z1) {
            solids.add(new Solid(x0, y0, z0, x1, y1, z1, STONE));
            return this;
        }

        /** Whole blocks, one by one, as the game has them: from one corner to the other. */
        Blocks fill(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) add(x, y, z, x + 1, y + 1, z + 1);
            return this;
        }

        @Override
        public boolean collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<Solid> into) {
            for (Solid s : solids) {
                if (s.maxX() >= minX && s.minX() <= maxX && s.maxY() >= minY && s.minY() <= maxY && s.maxZ() >= minZ && s.minZ() <= maxZ) into.add(s);
            }
            return true;
        }

        @Override
        public double fluidTop(double x, double y, double z) {
            return y < water ? water : Double.NaN;
        }
    }

    /** A thing to drop: its ragdoll, and its boxes' sizes for the checks. */
    static final class Thing {
        final Ragdoll ragdoll;
        final List<double[]> halves = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        /** From the thing's own space to the world. */
        final Vector3d at;
        final Quaterniond turn;
        final double size;

        Thing(double x, double y, double z, Quaterniond turn, double size) {
            this.ragdoll = new Ragdoll(size);
            this.at = new Vector3d(x, y, z);
            this.turn = turn;
            this.size = size;
        }

        /** A box of a player's model: its middle (pixels from the soles, x to its right, y up, z back) and its size. */
        RigidBox box(String name, double x, double y, double z, double width, double height, double depth, double mass) {
            double p = PIXEL * size;
            RigidBox box = ragdoll.box(width * p / 2.0, height * p / 2.0, depth * p / 2.0, GAP * size, mass);
            halves.add(new double[] {width * p / 2.0, height * p / 2.0, depth * p / 2.0});
            names.add(name);
            Vector3d place = world(x, y, z);
            return box.place(place.x, place.y, place.z, turn);
        }

        Vector3d world(double x, double y, double z) {
            return turn.transform(new Vector3d(x, y, z).mul(PIXEL * size)).add(at);
        }
    }

    static Quaterniond standing(double yaw) {
        return new Quaterniond().rotationY(yaw);
    }

    static Quaterniond onBack(double yaw) {
        return new Quaterniond().rotationY(yaw).rotateX(Math.PI / 2.0);
    }

    /** How a body is built (model pixels): its limbs' thickness and length, how high its torso starts, how far aside its limbs are and hang from. */
    record Build(double thick, double arm, double leg, double torso, double armAside, double shoulder, double legAside) {}

    static final Build PLAYER = new Build(4.0, 12.0, 12.0, 12.0, 6.0, 5.0, 1.9);
    static final Build ENDERMAN = new Build(2.0, 30.0, 30.0, 27.0, 5.0, 5.0, 2.0);

    static Thing body(double x, double y, double z, Quaterniond turn, double size, int half) {
        return body(PLAYER, x, y, z, turn, size, half);
    }

    /** A headless body, its soles' middle at {@code x, y, z}; {@code half}: 1 its right half only, -1 its left, 0 whole. */
    static Thing body(Build build, double x, double y, double z, Quaterniond turn, double size, int half) {
        Thing t = new Thing(x, y, z, turn, size);
        double share = half == 0 ? 1.0 : 0.5;
        double width = 8.0 * share;
        double middle = 2.0 * half;
        RigidBox pelvis = t.box("pelvis", middle, build.torso + 3.0, 0.0, width, 6.0, 4.0, RagdollTuning.PELVIS_MASS * share);
        RigidBox chest = t.box("chest", middle, build.torso + 9.0, 0.0, width, 6.0, 4.0, RagdollTuning.CHEST_MASS * share);
        Vector3d waist = t.world(middle, build.torso + 6.0, 0.0);
        BodyJoints.waist(t.ragdoll, pelvis, chest, waist.x, waist.y, waist.z);
        RigidBox[] thighs = new RigidBox[2];
        RigidBox[] shins = new RigidBox[2];
        for (int side = 1; side >= -1; side -= 2) {
            if (half == -side) continue;
            double top = build.torso + 12.0;
            double thick = build.thick;
            RigidBox upper = t.box("upper arm", build.armAside * side, top - build.arm * 0.25, 0.0, thick, build.arm / 2.0, thick, RagdollTuning.UPPER_ARM_MASS);
            RigidBox fore = t.box("forearm", build.armAside * side, top - build.arm * 0.75, 0.0, thick, build.arm / 2.0, thick, RagdollTuning.FOREARM_MASS);
            RigidBox thigh = t.box("thigh", build.legAside * side, build.leg * 0.75, 0.0, thick, build.leg / 2.0, thick, RagdollTuning.THIGH_MASS);
            RigidBox shin = t.box("shin", build.legAside * side, build.leg * 0.25, 0.0, thick, build.leg / 2.0, thick, RagdollTuning.SHIN_MASS);
            Vector3d shoulder = t.world(build.shoulder * side, top - 2.0, 0.0);
            Vector3d elbow = t.world(build.armAside * side, top - build.arm / 2.0, 0.0);
            Vector3d hip = t.world(build.legAside * side, build.leg, 0.0);
            Vector3d knee = t.world(build.legAside * side, build.leg / 2.0, 0.0);
            BodyJoints.shoulder(t.ragdoll, chest, upper, side > 0, shoulder.x, shoulder.y, shoulder.z);
            BodyJoints.elbow(t.ragdoll, upper, fore, elbow.x, elbow.y, elbow.z);
            BodyJoints.hip(t.ragdoll, pelvis, thigh, side > 0, hip.x, hip.y, hip.z);
            BodyJoints.knee(t.ragdoll, thigh, shin, knee.x, knee.y, knee.z);
            t.ragdoll.keepApart(fore, chest);
            t.ragdoll.keepApart(fore, pelvis);
            t.ragdoll.keepApart(upper, pelvis);
            t.ragdoll.keepApart(fore, thigh);
            t.ragdoll.keepApart(shin, pelvis);
            t.ragdoll.keepApart(shin, chest);
            t.ragdoll.keepApart(thigh, chest);
            thighs[(side + 1) / 2] = thigh;
            shins[(side + 1) / 2] = shin;
        }
        if (half == 0) {
            t.ragdoll.keepApart(thighs[0], thighs[1]);
            t.ragdoll.keepApart(shins[0], shins[1]);
            t.ragdoll.keepApart(thighs[0], shins[1]);
            t.ragdoll.keepApart(thighs[1], shins[0]);
        }
        return t;
    }

    static Thing arm(double x, double y, double z, Quaterniond turn) {
        Thing t = new Thing(x, y, z, turn, 1.0);
        RigidBox upper = t.box("upper arm", 0.0, 3.0, 0.0, 4.0, 6.0, 4.0, RagdollTuning.UPPER_ARM_MASS);
        RigidBox fore = t.box("forearm", 0.0, -3.0, 0.0, 4.0, 6.0, 4.0, RagdollTuning.FOREARM_MASS);
        BodyJoints.elbow(t.ragdoll, upper, fore, x, y, z);
        return t;
    }

    static Thing head(double x, double y, double z, Quaterniond turn) {
        Thing t = new Thing(x, y, z, turn, 1.0);
        t.box("head", 0.0, 0.0, 0.0, 8.0, 8.0, 8.0, RagdollTuning.HEAD_MASS);
        return t;
    }

    // --- Measuring ---

    /** What a run gave. */
    static final class Run {
        double deepest;
        double lastDepth;
        double widest;
        double lastGap;
        int sleptAt = -1;
        double micros;
        double asleepMicros;
        Vector3d start = new Vector3d();
        Vector3d end = new Vector3d();
        boolean broken;
    }

    interface Each {
        List<Pusher> before(int tick);
    }

    static Vector3d middle(Thing thing) {
        Vector3d middle = new Vector3d();
        Vector3d at = new Vector3d();
        for (RigidBox box : thing.ragdoll.boxes()) middle.add(box.position(1.0, at));
        return middle.div(thing.ragdoll.boxes().size());
    }

    /** How far inside a block the sampled surface of the drawn boxes is, at the worst place. */
    static double depth(Thing thing, Blocks blocks) {
        double deepest = 0.0;
        for (int i = 0; i < thing.ragdoll.boxes().size(); i++) {
            RigidBox box = thing.ragdoll.boxes().get(i);
            double[] h = thing.halves.get(i);
            Quaterniond turn = new Quaterniond(box.turn(1.0, new org.joml.Quaternionf()));
            Vector3d at = box.position(1.0, new Vector3d());
            for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) for (int c = -4; c <= 4; c++) {
                if (Math.abs(a) != 4 && Math.abs(b) != 4 && Math.abs(c) != 4) continue;
                Vector3d p = turn.transform(new Vector3d(h[0] * a / 4.0, h[1] * b / 4.0, h[2] * c / 4.0)).add(at);
                for (Solid s : blocks.solids) {
                    double in = Math.min(Math.min(Math.min(p.x - s.minX(), s.maxX() - p.x), Math.min(p.y - s.minY(), s.maxY() - p.y)), Math.min(p.z - s.minZ(), s.maxZ() - p.z));
                    deepest = Math.max(deepest, in);
                }
            }
        }
        return deepest;
    }

    static Run run(Thing thing, Blocks blocks, int ticks, Each each) {
        Run run = new Run();
        run.start = middle(thing);
        long moving = 0L;
        int moved = 0;
        for (int tick = 0; tick < ticks; tick++) {
            List<Pusher> pushers = each == null ? List.of() : each.before(tick);
            boolean slept = thing.ragdoll.isAsleep();
            long from = System.nanoTime();
            thing.ragdoll.tick(blocks, pushers);
            long took = System.nanoTime() - from;
            if (!slept) {
                moving += took;
                moved++;
            }
            if (thing.ragdoll.isAsleep()) {
                if (run.sleptAt < 0) run.sleptAt = tick;
            } else {
                run.sleptAt = -1;
            }
            Vector3d middle = middle(thing);
            if (!middle.isFinite()) run.broken = true;
            run.lastDepth = depth(thing, blocks);
            run.deepest = Math.max(run.deepest, run.lastDepth);
            run.lastGap = 0.0;
            for (Joint joint : thing.ragdoll.joints()) run.lastGap = Math.max(run.lastGap, joint.gap());
            run.widest = Math.max(run.widest, run.lastGap);
            if (watcher != null) watcher.see(tick, thing, blocks, pushers);
        }
        run.micros = moving / 1000.0 / Math.max(1, moved);
        run.end = middle(thing);
        return run;
    }

    /** For looking at a run: told of each tick. */
    interface Watcher {
        void see(int tick, Thing thing, Blocks blocks, List<Pusher> pushers);
    }

    static Watcher watcher;
    static String only = "";
    private static int failures;
    private static int scenes;

    private static boolean wants(String scene) {
        current = scene;
        return only.isEmpty() || scene.contains(only);
    }

    static String current = "";

    private static void report(Run run, double depthAllowed, String more) {
        scenes++;
        System.out.printf(Locale.ROOT, "%-34s inside %5.3f (end %5.3f)  joints %5.3f (end %5.4f)  asleep at %4d  %5.0f us/tick  moved %5.2f %5.2f %5.2f  %s%n", current,
                run.deepest, run.lastDepth, run.widest, run.lastGap, run.sleptAt, run.micros,
                run.end.x - run.start.x, run.end.y - run.start.y, run.end.z - run.start.z, more);
        expect(!run.broken, "not a number");
        expect(run.sleptAt >= 0, "never came to rest");
        expect(run.deepest <= depthAllowed, "went too deep");
        expect(run.lastDepth <= 0.005, "rests inside a block");
        expect(run.lastGap <= 0.02, "rests with a joint open");
    }

    private static void expect(boolean holds, String otherwise) {
        if (holds) return;
        failures++;
        System.out.println("    FAILED " + current + ": " + otherwise);
    }

    /** Asleep with too little under it, it would start to fall if woken: it must not move. */
    private static void nothingFloats(Thing thing, Blocks blocks) {
        double drift = drift(thing, blocks);
        expect(drift < 0.06, String.format(Locale.ROOT, "moved %.3f once woken: it was not held up", drift));
    }

    private static double drift(Thing thing, Blocks blocks) {
        Vector3d before = middle(thing);
        thing.ragdoll.wake();
        for (int i = 0; i < 40; i++) thing.ragdoll.tick(blocks, List.of());
        return middle(thing).distance(before);
    }

    static Blocks floor() {
        return new Blocks().fill(-6, -1, -6, 6, 0, 6);
    }

    static Pusher walker(double x, double z, double speedX, double speedZ) {
        return new Pusher(x - 0.3, 0.0, z - 0.3, x + 0.3, 1.8, z + 0.3, speedX, 0.0, speedZ);
    }

    public static void main(String[] args) {
        if (args.length > 0) only = args[0];
        // Warm up, so that the times mean something.
        if (only.isEmpty()) for (int i = 0; i < 30; i++) run(body(0.1, 0.5, 0.0, standing(i), 1.0, 0), floor(), 60, null);
        System.gc();

        if (wants("flat, dropped lying")) {
            Thing t = body(0.0, 0.6, 0.3, onBack(0.3), 1.0, 0);
            Run run = run(t, floor(), 200, null);
            report(run, 0.01, "");
            nothingFloats(t, floor());
        }
        for (int i = 0; i < 4; i++) {
            if (!wants("standing, let go " + i)) continue;
            Thing t = body(0.0, 0.02, 0.0, standing(i * 0.8), 1.0, 0);
            giveWay(t, i);
            report(run(t, floor(), 240, null), 0.02, "");
            nothingFloats(t, floor());
        }
        for (int i = 0; i < 8; i++) {
            // Lying across the edge of a ledge one block high, more and more of it over the drop.
            double over = 0.25 + 0.2 * i;
            if (!wants(String.format(Locale.ROOT, "ledge, %.2f over", over))) continue;
            Blocks ledge = new Blocks().fill(-6, -2, -6, 6, -1, 6).fill(-6, -1, -6, 6, 0, 0);
            // On its back its head points to +z... its neck, 24 pixels from the soles.
            Thing t = body(0.0, 0.16, over - 24.0 * PIXEL, onBack(0.0), 1.0, 0);
            Run run = run(t, ledge, 400, null);
            report(run, 0.03, String.format(Locale.ROOT, "chest %.2f, pelvis %.2f high", y(t, "chest"), y(t, "pelvis")));
            nothingFloats(t, ledge);
        }
        for (int i = 0; i < 4; i++) {
            if (!wants("ledge, half a body, " + i)) continue;
            Blocks ledge = new Blocks().fill(-6, -2, -6, 6, -1, 6).fill(-6, -1, -6, 6, 0, 0);
            Thing t = body(0.0, 0.16, 0.4 + 0.25 * i - 24.0 * PIXEL, onBack(0.2 * i), 1.0, i % 2 == 0 ? 1 : -1);
            report(run(t, ledge, 400, null), 0.03, "");
            nothingFloats(t, ledge);
        }
        for (int i = 0; i < 4; i++) {
            if (!wants("stairs " + i)) continue;
            Blocks stairs = new Blocks();
            for (int step = -4; step < 5; step++) {
                for (int x = -3; x < 3; x++) stairs.add(x, -8.0, step, x + 1, -step - 0.5, step + 1).add(x, -step - 0.5, step, x + 1, -step, step + 0.5);
            }
            stairs.fill(-6, -7, 5, 6, -6, 14);
            Thing t = body(0.0, 1.0, -0.8 + 0.3 * i, standing(i * 1.3), 1.0, 0);
            giveWay(t, i);
            report(run(t, stairs, 500, null), 0.06, "");
            nothingFloats(t, stairs);
        }
        if (wants("slab")) {
            Blocks slab = floor().add(-1.0, 0.0, 0.0, 0.0, 0.5, 1.0).add(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
            Thing t = body(0.0, 1.0, -0.6, onBack(0.1), 1.0, 0);
            report(run(t, slab, 300, null), 0.03, "");
            nothingFloats(t, slab);
        }
        for (int i = 0; i < 3; i++) {
            if (!wants("corner of walls " + i)) continue;
            Blocks corner = floor().fill(-6, 0, 1, 6, 3, 2).fill(1, 0, -6, 2, 3, 1);
            Thing t = body(0.6, 0.02, 0.6, standing(Math.PI * 0.75 + 0.5 * i), 1.0, 0);
            for (RigidBox box : t.ragdoll.boxes()) box.push(0.15, 0.0, 0.2);
            report(run(t, corner, 300, null), 0.05, "");
        }
        if (wants("fence post across")) {
            Blocks post = floor().add(-0.125, 0.0, -0.125, 0.125, 1.5, 0.125);
            Thing t = body(0.05, 1.8, -0.75, onBack(0.0), 1.0, 0);
            report(run(t, post, 600, null), 0.05, "");
            nothingFloats(t, post);
        }
        for (int i = 0; i < 3; i++) {
            if (!wants("from 20 blocks " + i)) continue;
            Thing t = body(0.0, 20.0, 0.0, new Quaterniond().rotationXYZ(i, i * 2, i * 3), 1.0, 0);
            report(run(t, floor(), 300, null), 0.05, "");
        }
        for (int i = 0; i < 4; i++) {
            if (!wants("thrown at a pane " + i)) continue;
            Blocks pane = floor().add(-4.0, 0.0, 2.4375, 4.0, 4.0, 2.5625);
            Thing t = i == 0 ? head(0.0, 1.5, -2.0, standing(0.4)) : i == 1 ? arm(0.0, 1.5, -2.0, onBack(0.3)) : body(0.0, 1.0, -2.0, onBack(i), 1.0, i == 2 ? 0 : 1);
            for (RigidBox box : t.ragdoll.boxes()) box.push(0.0, 0.1, 3.0);
            Run run = run(t, pane, 300, null);
            report(run, 0.09, "");
            for (RigidBox box : t.ragdoll.boxes()) expect(box.position(1.0, new Vector3d()).z < 2.5, "went through the pane");
        }
        if (wants("ground removed")) {
            Blocks two = new Blocks().fill(-6, -4, -6, 6, -3, 6).fill(-6, -1, -6, 6, 0, 6);
            Thing t = body(0.0, 0.2, 0.0, onBack(0.0), 1.0, 0);
            run(t, two, 200, null);
            expect(t.ragdoll.isAsleep(), "not asleep before its ground goes");
            two.solids.removeIf(s -> s.minY() == -1.0);
            Run run = run(t, two, 200, null);
            report(run, 0.03, "");
            expect(run.end.y - run.start.y < -2.8, "did not fall");
        }
        String[] kinds = {"head", "arm", "half", "body"};
        double[][] travelled = new double[2][4];
        for (int k = 0; k < 8; k++) {
            int i = k % 4;
            double speed = k < 4 ? 0.216 : 0.28;
            if (!wants((k < 4 ? "walked" : "run") + " through: " + kinds[i])) continue;
            Thing t = i == 0 ? head(0.0, 0.3, 0.0, standing(0.0)) : i == 1 ? arm(0.0, 0.3, 0.0, onBack(1.2))
                    : body(-0.7, 0.2, 0.0, new Quaterniond().rotationY(Math.PI / 2.0).rotateX(Math.PI / 2.0), 1.0, i == 2 ? 1 : 0);
            Blocks wide = new Blocks().fill(-14, -1, -14, 14, 0, 14);
            run(t, wide, 200, null);
            expect(t.ragdoll.isAsleep(), "not asleep before it is walked into");
            double x = middle(t).x;
            Run run = run(t, wide, 250, tick -> tick > 40 ? List.of() : List.of(walker(x, -3.0 + speed * tick, 0.0, speed)));
            travelled[k / 4][i] = Math.hypot(run.end.x - run.start.x, run.end.z - run.start.z);
            report(run, 0.05, String.format(Locale.ROOT, "%.2f blocks away", travelled[k / 4][i]));
            expect(travelled[k / 4][i] > (i == 3 ? 0.5 : i == 2 ? 1.0 : 0.02), "hardly moved");
        }
        if (only.isEmpty()) {
            current = "walked and run through";
            for (double[] way : travelled) expect(way[1] > way[2] && way[2] > way[3], "the heavier goes further");
            expect(Math.min(travelled[1][0], travelled[1][1]) > travelled[1][2], "run into, half a body goes further than a head or an arm");
            expect(travelled[1][0] > 1.5 * travelled[0][0] && travelled[1][1] > 1.5 * travelled[0][1], "running does not kick further than walking");
        }
        if (wants("stood on, no push")) {
            Thing t = body(0.0, 0.2, 0.0, onBack(0.0), 1.0, 0);
            Run run = run(t, floor(), 300, tick -> List.of(walker(0.0, 0.7, 0.0, 0.0)));
            report(run, 0.03, "");
        }
        if (wants("water")) {
            Blocks pool = floor();
            pool.water = 3.0;
            Thing t = body(0.0, 0.5, 0.0, standing(0.0), 1.0, 0);
            Run run = run(t, pool, 900, null);
            report(run, 0.03, String.format(Locale.ROOT, "middle at %.2f under a surface at 3", run.end.y));
            expect(run.end.y > 2.3, "does not float up");
        }
        for (double size : new double[] {0.5, 1.6, 6.0}) {
            if (!wants("size " + size)) continue;
            Blocks wide = new Blocks().fill(-14, -1, -14, 14, 0, 14);
            Thing t = body(0.0, 0.05, 0.0, standing(0.5), size, 0);
            giveWay(t, 1);
            report(run(t, wide, 500, null), 0.03 * size, "");
        }
        if (wants("far out")) {
            Blocks far = new Blocks().add(29_999_000, 63, 29_999_000, 29_999_020, 64, 29_999_020);
            Thing t = body(29_999_010.0, 64.1, 29_999_010.0, standing(1.0), 1.0, 0);
            giveWay(t, 2);
            report(run(t, far, 300, null), 0.03, "");
        }
        if (wants("anything anywhere")) {
            java.util.Random random = new java.util.Random(5L);
            Run worst = new Run();
            int failed = failures;
            int balanced = 0;
            for (int i = 0; i < 80; i++) {
                // Rubble: whole blocks, slabs and posts, at random over a floor.
                Blocks rubble = new Blocks().fill(-8, -1, -8, 8, 0, 8);
                for (int x = -3; x < 3; x++) for (int z = -3; z < 3; z++) {
                    double kind = random.nextDouble();
                    if (kind < 0.35) rubble.add(x, 0, z, x + 1, 1, z + 1);
                    else if (kind < 0.5) rubble.add(x, 0, z, x + 1, 0.5, z + 1);
                    else if (kind < 0.6) rubble.add(x + 0.375, 0, z + 0.375, x + 0.625, 1.5, z + 0.625);
                }
                Quaterniond turn = new Quaterniond().rotationXYZ(random.nextDouble() * 6.0, random.nextDouble() * 6.0, random.nextDouble() * 6.0);
                double x = random.nextDouble() * 2.0 - 1.0;
                double z = random.nextDouble() * 2.0 - 1.0;
                Thing t = i % 4 == 3 ? arm(x, 3.0, z, turn) : body(x, 3.5, z, turn, 1.0, i % 4 == 0 ? 0 : i % 4 == 1 ? 1 : -1);
                for (RigidBox box : t.ragdoll.boxes()) box.push(random.nextDouble() * 0.6 - 0.3, 0.0, random.nextDouble() * 0.6 - 0.3);
                Run run = run(t, rubble, 500, null);
                worst.deepest = Math.max(worst.deepest, run.deepest);
                worst.lastDepth = Math.max(worst.lastDepth, run.lastDepth);
                worst.widest = Math.max(worst.widest, run.widest);
                worst.lastGap = Math.max(worst.lastGap, run.lastGap);
                worst.micros = Math.max(worst.micros, run.micros);
                worst.sleptAt = Math.max(worst.sleptAt, run.sleptAt);
                current = "anything anywhere, " + i;
                expect(!run.broken, "not a number");
                expect(run.sleptAt >= 0, "never came to rest");
                expect(run.lastDepth <= 0.01, String.format(Locale.ROOT, "rests %.3f inside a block", run.lastDepth));
                expect(run.lastGap <= 0.03, String.format(Locale.ROOT, "rests with a joint %.3f open", run.lastGap));
                // One now and then lies in balance on a post, and tips over once woken.
                if (drift(t, rubble) > 0.2) balanced++;
            }
            current = "anything anywhere, the worst of 80";
            expect(balanced <= 2, balanced + " were not held up");
            if (failures == failed) report(worst, 0.15, balanced + " in balance");
            else System.out.printf(Locale.ROOT, "%-34s inside %5.3f (end %5.3f)  joints %5.3f (end %5.4f)  asleep at %4d%n", current, worst.deepest, worst.lastDepth, worst.widest, worst.lastGap, worst.sleptAt);
        }
        if (wants("endermen")) endermen();
        if (wants("same twice")) {
            Vector3d[] ends = new Vector3d[2];
            for (int i = 0; i < 2; i++) {
                Thing t = body(0.0, 3.0, 0.0, new Quaterniond().rotationXYZ(1.0, 2.0, 0.5), 1.0, 0);
                ends[i] = run(t, floor(), 200, null).end;
            }
            scenes++;
            expect(ends[0].equals(ends[1]), "two runs differ");
        }
        if (wants("long rest")) {
            Thing t = body(0.0, 0.02, 0.0, standing(0.0), 1.0, 0);
            giveWay(t, 3);
            run(t, floor(), 300, null);
            Vector3d at = middle(t);
            // Woken again and again, it stays where it is.
            for (int i = 0; i < 60; i++) {
                t.ragdoll.wake();
                for (int tick = 0; tick < 100; tick++) t.ragdoll.tick(floor(), List.of());
            }
            scenes++;
            double drift = middle(t).distance(at);
            System.out.printf(Locale.ROOT, "%-34s drifted %.4f in 6000 ticks, woken 60 times%n", current, drift);
            expect(drift < 0.1 && t.ragdoll.isAsleep(), "drifts at rest");
            long from = System.nanoTime();
            Blocks floor = floor();
            for (int i = 0; i < 10_000; i++) t.ragdoll.tick(floor, List.of());
            System.out.printf(Locale.ROOT, "%-34s %.2f us/tick%n", "asleep", (System.nanoTime() - from) / 1.0E7);
        }
        System.out.println(failures == 0 ? "RAGDOLLS OK, " + scenes + " scenes" : failures + " FAILURES in " + scenes + " scenes");
        if (failures > 0 && watcher == null) System.exit(1);
    }

    /** Long thin limbs, which tremble easily: many let go standing, on the flat, across a ledge and down stairs. All must sleep, held up. */
    private static void endermen() {
        Blocks flat = new Blocks().add(-14, -1, -14, 14, 0, 14);
        Blocks ledge = new Blocks().add(-14, -3, -14, 14, -2, 14).add(-14, -2, -14, 14, 0, 0);
        Blocks stairs = new Blocks();
        for (int step = -8; step < 6; step++) stairs.add(-14, -12, step, 14, -0.5 * step, step + 1);
        stairs.add(-14, -12, 6, 14, -3, 20);
        String[] places = {"flat", "ledge", "stairs"};
        Blocks[] worlds = {flat, ledge, stairs};
        int[] many = {300, 60, 60};
        java.util.Random random = new java.util.Random(11L);
        for (int place = 0; place < places.length; place++) {
            int[] slept = new int[many[place]];
            int floated = 0;
            for (int i = 0; i < many[place]; i++) {
                Thing t = body(ENDERMAN, 0.0, place == 2 ? 0.52 : 0.02, place == 0 ? 0.0 : -0.4, standing(random.nextDouble() * 6.3), 1.0 / 0.9375, 0);
                giveWay(t, i);
                for (RigidBox box : t.ragdoll.boxes()) box.spin(random.nextGaussian() * 0.03, random.nextGaussian() * 0.03, random.nextGaussian() * 0.03);
                while (slept[i] < 600 && !t.ragdoll.isAsleep()) {
                    t.ragdoll.tick(worlds[place], List.of());
                    slept[i]++;
                }
                if (drift(t, worlds[place]) > 0.2) floated++;
            }
            java.util.Arrays.sort(slept);
            current = "endermen, " + places[place];
            scenes++;
            int last = slept[slept.length - 1];
            System.out.printf(Locale.ROOT, "%-34s %d asleep at %d (half of them), %d (95 %%), %d (all)  %d not held up%n", current, slept.length,
                    slept[slept.length / 2], slept[slept.length * 95 / 100], last, floated);
            expect(last <= (place == 0 ? 170 : 300), "one still trembles");
            expect(floated <= slept.length / 50, floated + " were not held up");
        }
    }

    /** As a body whose legs give way: its knees forward, its trunk one way. */
    static void giveWay(Thing thing, int way) {
        for (int i = 0; i < thing.names.size(); i++) {
            Vector3d side = thing.turn.transform(new Vector3d(1.0, 0.0, 0.0));
            double spin = switch (thing.names.get(i)) {
                case "thigh" -> 0.09;
                case "shin" -> -0.07;
                case "chest" -> way % 2 == 0 ? -0.05 : 0.04;
                default -> 0.0;
            };
            thing.ragdoll.boxes().get(i).spin(side.x * spin, side.y * spin, side.z * spin);
        }
    }

    private static double y(Thing thing, String name) {
        return thing.ragdoll.boxes().get(thing.names.indexOf(name)).position(1.0, new Vector3d()).y;
    }
}
