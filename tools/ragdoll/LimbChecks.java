import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBuild;
import fr.nolimbsleft.limb.LimbPrediction;
import fr.nolimbsleft.limb.LimbRagdoll;
import fr.nolimbsleft.limb.LimbState;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.ragdoll.Pusher;
import fr.nolimbsleft.ragdoll.RagdollWorld;
import fr.nolimbsleft.ragdoll.Solid;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Checks the torn-off limbs without the game ({@code python tools/ragdoll_checks.py --limbs}): how they fall, lie and are kicked, and
 * how a client far from the server follows it and shows its own player's kicks.
 */
public final class LimbChecks {

    private static final double PIXEL = 0.9375 / 16.0;
    private static final double WALK = 0.216;
    private static final double SPRINT = 0.281;
    private static int failures;

    /** A world of a few boxes. */
    private record Blocks(List<Solid> solids) implements RagdollWorld {
        static Blocks floor() {
            return new Blocks(new ArrayList<>()).add(-60, -1, -60, 60, 0, 60);
        }

        Blocks add(double x0, double y0, double z0, double x1, double y1, double z1) {
            solids.add(new Solid(x0, y0, z0, x1, y1, z1, 0.64));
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
            return Double.NaN;
        }
    }

    private static void expect(boolean holds, String what) {
        if (holds) return;
        failures++;
        System.out.println("  FAILED " + what);
    }

    private static LimbRagdoll limb(Limb limb, LimbBuild build, double scale) {
        boolean limp = build != LimbBuild.ARMOR_STAND && build != LimbBuild.GOLEM;
        return new LimbRagdoll(limb, build, !limb.isHead() && limp, limb.isHead() && limp, false, scale);
    }

    private static LimbState thrown(double x, double y, double z, Vector3d speed, Random random) {
        Quaterniond turn = new Quaterniond().rotationXYZ(random.nextDouble() * 6.0, random.nextDouble() * 6.0, random.nextDouble() * 6.0);
        Vector3d spin = new Vector3d(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize(0.45);
        return new LimbState(new Vector3d(x, y, z), turn, 0.0, speed, spin, 0.0, false);
    }

    private static Pusher walker(double x, double z, double speed) {
        return new Pusher(x - 0.3, 0.0, z - 0.3, x + 0.3, 1.8, z + 0.3, 0.0, 0.0, speed);
    }

    public static void main(String[] arguments) {
        packing();
        lying();
        standingHeads();
        kicks();
        for (int delay : new int[] {0, 1, 3, 5}) {
            follow(delay, false);
            follow(delay, true);
        }
        System.out.println(failures == 0 ? "limbs: all fine" : "limbs: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void packing() {
        Random random = new Random(3L);
        double place = 0.0;
        double turn = 0.0;
        double rest = 0.0;
        for (int i = 0; i < 2000; i++) {
            LimbState in = new LimbState(new Vector3d(random.nextDouble() * 5.9E7 - 2.95E7, random.nextDouble() * 384 - 64, random.nextDouble() * 5.9E7 - 2.95E7),
                    new Quaterniond().rotationXYZ(random.nextDouble() * 6, random.nextDouble() * 6, random.nextDouble() * 6), random.nextDouble() * 4.4 - 2.2,
                    new Vector3d(random.nextDouble() * 6 - 3, random.nextDouble() * 6 - 3, random.nextDouble() * 6 - 3),
                    new Vector3d(random.nextDouble() * 4 - 2, random.nextDouble() * 4 - 2, random.nextDouble() * 4 - 2), random.nextDouble() * 6 - 3, false);
            LimbState out = LimbState.unpack(in.pack());
            place = Math.max(place, in.place().distance(out.place()));
            turn = Math.max(turn, 2.0 * Math.acos(Math.min(1.0, Math.abs(in.turn().dot(out.turn())))));
            rest = Math.max(rest, Math.max(in.speed().distance(out.speed()), Math.max(in.spin().distance(out.spin()), Math.max(Math.abs(in.bend() - out.bend()), Math.abs(in.bendSpeed() - out.bendSpeed())))));
        }
        System.out.printf(Locale.ROOT, "packed: place off by %.5f, turn by %.5f, speeds and bend by %.5f%n", place, turn, rest);
        expect(place < 0.001 && turn < 0.001 && rest < 0.004, "packing loses too much");
        expect(LimbState.unpack(new long[LimbState.LONGS]) == null, "nothing is taken for a state");
    }

    private static void lying() {
        Blocks steps = Blocks.floor();
        for (int i = 0; i < 5; i++) steps.add(-60, 0, 2.0 + i, 60, 0.5 * (i + 1), 60);
        Blocks ledge = new Blocks(new ArrayList<>()).add(-60, -1, -60, 60, 0, 1.5).add(-60, -3, -60, 60, -2, 60);
        Blocks wall = Blocks.floor().add(-60, 0, 2.0, 60, 4, 3.0);
        Blocks[] worlds = {Blocks.floor(), steps, ledge, wall};
        String[] names = {"flat", "steps", "ledge", "wall"};
        Limb[] limbs = {Limb.RIGHT_ARM, Limb.LEFT_LEG, Limb.HEAD};
        for (LimbBuild build : LimbBuild.values()) for (Limb limb : limbs) for (double scale : build == LimbBuild.PLAYER ? new double[] {1.0, 0.53, 6.4} : new double[] {1.07}) {
            int longest = 0;
            double inside = 0.0;
            double micros = 0.0;
            int runs = 0;
            for (int w = 0; w < worlds.length; w++) for (int seed = 0; seed < 12; seed++) {
                Random random = new Random(seed * 7L + w);
                LimbRagdoll body = limb(limb, build, scale);
                body.set(thrown(0.0, 1.4 * scale, 0.0, new Vector3d(0.04, 0.2, 0.2), random));
                int tick = 0;
                long from = System.nanoTime();
                for (; tick < 600 && !body.isAsleep(); tick++) body.tick(worlds[w], List.of());
                micros += (System.nanoTime() - from) / 1000.0 / Math.max(1, tick);
                runs++;
                longest = Math.max(longest, tick);
                expect(body.isAsleep(), limb + " of " + build + " x" + scale + " never rests on " + names[w] + ", " + seed);
                LimbState end = body.state();
                expect(end.place().isFinite(), "not a number");
                double under = Double.NEGATIVE_INFINITY;
                for (Solid s : worlds[w].solids()) if (end.place().x > s.minX() && end.place().x < s.maxX() && end.place().z > s.minZ() && end.place().z < s.maxZ()) under = Math.max(under, s.maxY());
                if (w == 0) inside = Math.max(inside, Math.abs(end.place().y - body.depth(new Quaternionf(end.turn()), (float) end.bend())));
                expect(end.place().y > under, limb + " of " + build + " x" + scale + " under the ground of " + names[w]);
            }
            System.out.printf(Locale.ROOT, "%-10s of %-11s x%.2f: rests within %3d ticks, off the flat by %.4f, %4.0f us a tick%n", limb, build, scale, longest, inside, micros / runs);
            expect(inside < 0.02 * scale, "does not lie on the flat");
        }
    }

    /** Heads put down on their neck and on their crown, turned by a hair. */
    private static void standingHeads() {
        int slowest = 0;
        for (int i = 0; i < 24; i++) {
            LimbRagdoll head = limb(Limb.HEAD, LimbBuild.PLAYER, 1.0);
            Quaterniond turn = new Quaterniond().rotationY(i).rotateX((i % 2 == 0 ? 0.0 : Math.PI) + 0.02 * (i % 5 - 2));
            head.set(new LimbState(new Vector3d(0.0, 4.6 * PIXEL, 0.0), turn, 0.0, new Vector3d(), new Vector3d(), 0.0, false));
            int tick = 0;
            double fastest = 0.0;
            for (; tick < 400 && !head.isAsleep(); tick++) {
                head.tick(Blocks.floor(), List.of());
                fastest = Math.max(fastest, head.state().spin().length());
            }
            double neck = Math.abs(head.state().turn().transform(new Vector3d(0.0, 1.0, 0.0)).y);
            slowest = Math.max(slowest, tick);
            expect(head.isAsleep() && neck < 0.2, String.format(Locale.ROOT, "a head stands: neck %.2f, asleep %b", neck, head.isAsleep()));
            expect(fastest < 0.6, String.format(Locale.ROOT, "a head jumps over (%.2f radians a tick)", fastest));
        }
        System.out.println("heads put on their neck or crown lie on a side within " + slowest + " ticks");
    }

    /** Someone goes past through it, or kicks it once and stops. */
    private static void kicks() {
        for (double speed : new double[] {0.065, WALK, SPRINT}) for (Limb limb : new Limb[] {Limb.HEAD, Limb.RIGHT_ARM, Limb.LEFT_LEG}) {
            double[] far = new double[2];
            double high = 0.0;
            for (int once = 0; once < 2; once++) for (int seed = 0; seed < 8; seed++) {
                LimbRagdoll body = limb(limb, LimbBuild.PLAYER, 1.0);
                body.set(thrown(0.0, 0.5, 0.0, new Vector3d(), new Random(seed)));
                for (int t = 0; t < 200; t++) body.tick(Blocks.floor(), List.of());
                Vector3d start = body.state().place();
                boolean touched = false;
                double z = start.z - 2.0;
                for (int t = 0; t < 300; t++) {
                    double going = once == 1 && touched || z > start.z + 9.0 ? 0.0 : speed;
                    z += going;
                    touched |= body.tick(Blocks.floor(), going == 0.0 ? List.of() : List.of(walker(start.x + 0.05, z, going)));
                    high = Math.max(high, body.state().place().y);
                }
                expect(body.isAsleep(), "still moving long after a kick");
                far[once] += (body.state().place().z - start.z) / 8.0;
            }
            System.out.printf(Locale.ROOT, "%-9s kicked at %.3f: %.2f blocks if they go on, %.2f if they stop at once, up to %.2f high%n", limb, speed, far[0], far[1], high);
        }
    }

    /** A server and a client, {@code delay} ticks apart each way ({@code jitter}: every third move of theirs comes a tick late, two at once then): the client's player runs into a limb, then someone else does. */
    private static void follow(int delay, boolean jitter) {
        double worstJump = 0.0;
        double worstOff = 0.0;
        double apart = 0.0;
        int late = 0;
        int said = 0;
        for (int seed = 0; seed < 10; seed++) for (Limb limb : new Limb[] {Limb.HEAD, Limb.RIGHT_ARM}) {
            Blocks world = Blocks.floor().add(-60, 0, 4, 60, 0.5, 60);
            LimbRagdoll server = limb(limb, LimbBuild.PLAYER, 1.0);
            LimbState start = thrown(0.0, 1.4, 0.0, new Vector3d(0.0, 0.2, 0.05), new Random(seed));
            start = LimbState.unpack(start.pack());
            server.set(start);
            LimbRagdoll body = null;
            LimbPrediction client = null;
            List<Object[]> words = new ArrayList<>();
            words.add(new Object[] {start, 0, 0});
            int serverTicks = 0, saidAt = 0, kicked = 0, touchedAt = -9, clientTicks = 0, clientTouchedAt = -9;
            boolean saidAsleep = false;
            Vector3d drawn = null;
            Vector3d speedBefore = new Vector3d();
            int sinceKick = -1;
            Vector3d lies = new Vector3d();
            Vector3d next = new Vector3d();
            for (int t = 0; t < 420; t++) {
                // Their own player walks at it at 120 of their time, the server sees it later; another at 270.
                List<Pusher> atServer = new ArrayList<>();
                if (t == 119) lies = server.state().place();
                double own = lies.z - 3.0 + SPRINT * (t - delay - 120);
                boolean late1 = jitter && (t + seed) % 3 == 0;
                boolean both = jitter && (t + seed) % 3 == 1;
                if (t - delay >= 120 && own < lies.z + 0.5) atServer.add(walker(lies.x, late1 ? own - SPRINT : own, late1 ? 0.0 : both ? Math.min(LimbTuning.MAX_PUSH_SPEED, 2.0 * SPRINT) : SPRINT));
                if (t == 269) next = server.state().place();
                double other = next.z + 3.0 - WALK * (t - 270);
                if (t >= 270 && other > next.z - 3.0) atServer.add(new Pusher(next.x - 0.3, 0.5 * Math.round(next.y * 2.0 - 0.5), other - 0.3, next.x + 0.3, 2.5, other + 0.3, 0.0, 0.0, -WALK));
                boolean touched = server.tick(world, serverTicks < LimbTuning.PUSH_GRACE ? List.of() : atServer);
                serverTicks++;
                boolean kick = touched && serverTicks - touchedAt > LimbTuning.KICK_APART;
                if (touched) touchedAt = serverTicks;
                if (kick) kicked = serverTicks;
                int every = serverTicks - touchedAt <= LimbTuning.SYNC_TICKS ? LimbTuning.KICKED_SYNC_TICKS : LimbTuning.SYNC_TICKS;
                if (server.isAsleep() ? !saidAsleep : saidAsleep || kick || serverTicks - saidAt >= every) {
                    saidAt = serverTicks;
                    saidAsleep = server.isAsleep();
                    said++;
                    words.add(new Object[] {LimbState.unpack(server.state().pack()), serverTicks, kicked, t + delay});
                }
                Object[] heard = null;
                for (Object[] word : words) if (word.length == 3 ? t >= delay : (int) word[3] <= t) heard = word;
                if (heard == null) continue;
                if (client == null) {
                    body = limb(limb, LimbBuild.PLAYER, 1.0);
                    body.set((LimbState) heard[0]);
                    client = new LimbPrediction(body, (int) heard[1], (int) heard[2]);
                    drawn = client.place(1.0, new Vector3d());
                }
                Object[] word = heard;
                client.follow(() -> (LimbState) word[0], (int) heard[1], (int) heard[2], world);
                List<Pusher> atClient = new ArrayList<>();
                double here = lies.z - 3.0 + SPRINT * (t - 120);
                if (t >= 120 && here < lies.z + 0.5) atClient.add(walker(lies.x, here, SPRINT));
                boolean slept = body.isAsleep();
                boolean felt = body.tick(world, client.age() < LimbTuning.PUSH_GRACE ? List.of() : atClient);
                clientTicks++;
                boolean first = felt && clientTicks - clientTouchedAt > LimbTuning.KICK_APART;
                if (felt) clientTouchedAt = clientTicks;
                client.ticked(atClient, felt, first, body.isAsleep() && !slept);
                expect(client.place(0.0, new Vector3d()).distance(drawn) < 1.0E-3, "a jump between two ticks");
                Vector3d now = client.place(1.0, new Vector3d());
                if (first && sinceKick < 0) sinceKick = 0;
                if (sinceKick >= 0 && sinceKick++ == 1 && now.z - drawn.z < 0.02) late++;
                Vector3d speed = now.sub(drawn, new Vector3d());
                worstJump = Math.max(worstJump, speed.distance(speedBefore));
                worstOff = Math.max(worstOff, now.distance(body.place(1.0, new Vector3d())));
                speedBefore = speed;
                drawn = now;
            }
            apart = Math.max(apart, drawn.distance(server.place(1.0, new Vector3d())));
            expect(sinceKick > 0 || delay == 0, "never kicked");
        }
        System.out.printf(Locale.ROOT, "%d ticks away%s: ends %.3f from the server's, put right by at most %.2f, speed changes by at most %.2f a tick, %d of 20 kicks late, said %.0f times each%n",
                delay, jitter ? ", jittery" : "", apart, worstOff, worstJump, late, said / 20.0);
        expect(apart < 0.04, "the client does not end where the server does");
        expect(late == 0 || delay == 0, "the player's own kick shows late");
    }
}
