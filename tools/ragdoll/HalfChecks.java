package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.ragdoll.Joint;
import fr.nolimbsleft.ragdoll.Pusher;
import fr.nolimbsleft.ragdoll.RagdollWorld;
import fr.nolimbsleft.ragdoll.RigidBox;
import fr.nolimbsleft.ragdoll.Solid;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checks the halves of a split body ({@link HalfRagdoll}) without the game: run by {@code python tools/ragdoll_checks.py}. Each starts
 * bent as the tear leaves it, and falls on flat ground, over ledges, down steps, against a wall, then is walked into. What
 * must hold: what is drawn first is exactly what was, the drawn surface moves without a jump, nothing ends in a block, it sleeps, held up.
 */
public final class HalfChecks {

    private static final double PIXEL = 0.9375 / 16.0;
    /** How far the top of each half has turned as the tear ends. */
    private static final float TIP = 1.0F;

    private record Blocks(List<Solid> solids) implements RagdollWorld {
        Blocks fill(double x0, double y0, double z0, double x1, double y1, double z1) {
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

    /** As {@code SplitPose} bends a half: a ruler held at the crotch. */
    private static HalfRagdoll.Line bent(float side, float tip) {
        return (y, place, turn) -> {
            float d = Math.max(0.0F, 12.0F - y);
            float x = 0.0F;
            float up = 0.0F;
            int n = 200;
            for (int i = 0; i < n; i++) {
                float a = angle((i + 0.5F) * d / n, tip);
                x += (float) Math.sin(a) * d / n;
                up += (float) Math.cos(a) * d / n;
            }
            float a = angle(d, tip);
            place.set(side * (x + 2.0F * (float) Math.cos(a)), 12.0F - up + 2.0F * (float) Math.sin(a), 0.0F);
            if (y > 12.0F) place.y = y;
            turn.rotationZ(side * a);
        };
    }

    private static float angle(float d, float tip) {
        float u = Math.min(1.0F, d / 20.0F);
        return tip * (2.0F * u - u * u);
    }

    private static HalfRagdoll half(float side, double x, double y, double z, double yaw, boolean arm, boolean leg) {
        HalfRagdoll.Measures measures = new HalfRagdoll.Measures(side, 4.0F, 8.0F, 4.0F, 4.0F, -8.0F, 0.0F, 6.0F, 12.0F,
                new float[][] {side > 0.0F ? new float[] {-1, -2, -2, 3, 10, 2} : new float[] {-3, -2, -2, 1, 10, 2}, {-2, 0, -2, 2, 12, 2}}, new float[] {4.0F, 6.0F});
        HalfRagdoll.Stance[] stances = new HalfRagdoll.Stance[2];
        for (int i = 0; i < 2; i++) {
            float tip = TIP - 0.05F * i;
            HalfRagdoll.Line line = bent(side, tip);
            Vector3f place = new Vector3f();
            Quaternionf turn = new Quaternionf();
            line.at(2.0F, place, turn);
            Vector3f shoulder = turn.transform(new Vector3f(side * 3.0F, 0.0F, 0.0F)).add(place);
            // The arm hangs down.
            HalfRagdoll.Hang[] limbs = {arm ? new HalfRagdoll.Hang(shoulder, new Quaternionf().rotationZYX(side * 0.15F, 0.0F, -0.2F)) : null,
                    leg ? new HalfRagdoll.Hang(new Vector3f(side * 1.9F, 12.0F, 0.0F), new Quaternionf()) : null};
            stances[i] = new HalfRagdoll.Stance(new HalfRagdoll.Space(new Vector3d(x, y, z), new Quaterniond().rotationY(yaw), PIXEL), line, limbs);
        }
        return new HalfRagdoll(measures, stances[0], stances[1], 0.25);
    }

    private static int failures;

    private static void expect(boolean holds, String scene, String otherwise) {
        if (holds) return;
        failures++;
        System.out.println("    FAILED " + scene + ": " + otherwise);
    }

    /** Points all over the drawn surface of the head and torso, of the limbs' upper halves too. */
    private static List<Vector3f> surface(HalfRagdoll half, float side, float partial, boolean arm, boolean leg) {
        HalfRagdoll.Frames frames = half.frames(partial);
        List<Vector3f> points = new ArrayList<>();
        for (float y = -8.0F; y <= 12.0F; y += 0.5F) {
            boolean head = y < 0.0F;
            float deep = head ? 4.0F : 2.0F;
            for (float x = 0.0F; x <= 4.0F; x += 2.0F) for (float z = -deep; z <= deep; z += deep) points.add(frames.at(y).place(y, side * x, y, z, new Vector3f()));
        }
        for (int limb = 0; limb < 2; limb++) {
            if (limb == 0 ? !arm : !leg) continue;
            for (float y = 0.0F; y <= 4.0F; y += 2.0F) points.add(frames.limbs[limb].transformPosition(new Vector3f(0.0F, y, 2.0F)));
        }
        return points;
    }

    private static void run(String scene, Blocks blocks, float side, double x, double y, double z, double yaw, boolean arm, boolean leg, boolean walked) {
        HalfRagdoll half = half(side, x, y, z, yaw, arm, leg);
        HalfRagdoll.Space space = new HalfRagdoll.Space(new Vector3d(x, y, z), new Quaterniond().rotationY(yaw), PIXEL);
        double start = 0.0;
        Vector3f place = new Vector3f();
        Quaternionf turn = new Quaternionf();
        List<Vector3f> before = null;
        double jump = 0.0;
        double deepest = 0.0;
        int down = -1;
        int slept = -1;
        double landing = 0.0;
        Vector3d walkedFrom = null;
        for (int tick = 0; tick < 500; tick++) {
            List<Pusher> pushers = new ArrayList<>();
            if (walked && tick >= 200 && tick < 240) {
                if (tick == 200) walkedFrom = half.center(1.0);
                double at = walkedFrom.z - 3.0 + 0.216 * (tick - 200);
                pushers.add(new Pusher(walkedFrom.x - 0.3, y, at - 0.3, walkedFrom.x + 0.3, y + 1.8, at + 0.3, 0.0, 0.0, 0.216));
            }
            half.topple();
            half.ragdoll.tick(blocks, pushers);
            half.ticked();
            if (tick == 0) {
                HalfRagdoll.Frames frames = half.frames(0.0F);
                for (float h = -8.0F; h <= 12.0F; h += 0.25F) {
                    bent(side, TIP).at(h, place, turn);
                    start = Math.max(start, frames.at(h).place(h, side * 2.0F, h, 0.0F, new Vector3f()).distance(place));
                    Vector3f edge = turn.transform(new Vector3f(side * 2.0F, 0.0F, 4.0F)).add(place);
                    start = Math.max(start, frames.at(h).place(h, side * 4.0F, h, 4.0F, new Vector3f()).distance(edge));
                }
            }
            for (int part = 0; part < 4; part++) {
                List<Vector3f> now = surface(half, side, part / 4.0F, arm, leg);
                if (before != null) for (int i = 0; i < now.size(); i++) jump = Math.max(jump, 4.0 * PIXEL * now.get(i).distance(before.get(i)));
                before = now;
            }
            if (down < 0 && half.isDown()) {
                down = tick;
                landing = half.ragdoll.impact();
            }
            if (TRACE && tick < 26) trace(scene, tick, half, space);
            if (half.isStill()) {
                if (slept < 0) slept = tick;
            } else {
                slept = -1;
            }
        }
        for (Vector3f point : surface(half, side, 1.0F, arm, leg)) {
            Vector3d p = space.toWorld(point.x, point.y, point.z);
            for (Solid s : blocks.solids) {
                deepest = Math.max(deepest, Math.min(Math.min(Math.min(p.x - s.minX(), s.maxX() - p.x), Math.min(p.y - s.minY(), s.maxY() - p.y)), Math.min(p.z - s.minZ(), s.maxZ() - p.z)));
            }
        }
        double gap = 0.0;
        for (Joint joint : half.ragdoll.joints()) gap = Math.max(gap, joint.gap());
        Vector3d rest = half.center(1.0);
        half.ragdoll.wake();
        for (int i = 0; i < 40; i++) half.ragdoll.tick(blocks, List.of());
        double drift = rest.distance(half.center(1.0));
        System.out.printf(Locale.ROOT, "%-34s start off %6.4f px  fastest %4.2f  down at %3d (%.2f)  asleep at %4d  inside %5.3f  joints %5.3f  ends %5.2f %5.2f %5.2f  drift %5.3f%s%n", scene, start, jump,
                down, landing, slept, deepest, gap, rest.x - x, rest.y - y, rest.z - z, drift, walked ? String.format(Locale.ROOT, "  pushed %.2f", rest.distance(walkedFrom)) : "");
        expect(start < 0.02, scene, "does not start as it was drawn");
        expect(jump < 1.6, scene, "jumps");
        expect(slept >= 0, scene, "never came to rest");
        expect(deepest < 0.03, scene, "rests in a block");
        expect(gap < 0.03, scene, "rests with a joint open");
        expect(drift < 0.2, scene, "was not held up");
        if (walked) expect(rest.distance(walkedFrom) > 0.03, scene, "is not pushed");
    }

    private static final boolean TRACE = Boolean.getBoolean("halves.trace");

    /** The corners of each box, and the middle line, for a picture of it. */
    private static void trace(String scene, int tick, HalfRagdoll half, HalfRagdoll.Space space) {
        StringBuilder line = new StringBuilder("TRACE;" + scene + ";" + tick);
        for (RigidBox box : half.ragdoll.boxes()) {
            Vector3d at = box.position(1.0, new Vector3d());
            Quaternionf turn = box.turn(1.0, new Quaternionf());
            line.append(String.format(Locale.ROOT, ";%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.4f", at.x, at.y, at.z, turn.x, turn.y, turn.z, turn.w));
        }
        System.out.println(line);
    }

    private static Blocks flat() {
        return new Blocks(new ArrayList<>()).fill(-12, -1, -12, 12, 0, 12);
    }

    public static void main(String[] args) {
        for (float side : new float[] {1.0F, -1.0F}) {
            String name = side > 0.0F ? ", left" : ", right";
            run("half, flat" + name, flat(), side, 0.0, 0.0, 0.0, 0.3, true, true, true);
            run("half, no arm" + name, flat(), side, 0.0, 0.0, 0.0, 0.0, false, true, true);
            run("half, no leg" + name, flat(), side, 0.0, 0.0, 0.0, 0.0, true, false, true);
            run("half, no limbs" + name, flat(), side, 0.0, 0.0, 0.0, 0.0, false, false, true);
            // The body's left is -x, its right +x.
            for (double out : new double[] {0.35, 0.8, 1.2}) {
                Blocks ledge = new Blocks(new ArrayList<>()).fill(-12, -3, -12, 12, -1, 12).fill(-out, -1, -12, out, 0, 12);
                run(String.format(Locale.ROOT, "half, ledge at %.2f%s", out, name), ledge, side, 0.0, 0.0, 0.0, 0.0, true, true, false);
            }
            Blocks stairs = new Blocks(new ArrayList<>()).fill(-0.5, -8, -12, 0.5, 0, 12);
            for (int step = 0; step < 12; step++) for (int s = -1; s <= 1; s += 2) {
                double near = 0.5 + step * 0.5;
                stairs.fill(s > 0 ? near : -near - 0.5, -8, -12, s > 0 ? near + 0.5 : -near, -0.5 * (step + 1), 12);
            }
            stairs.fill(-14, -8, -12, -6.5, -7, 12).fill(6.5, -8, -12, 14, -7, 12);
            run("half, steps" + name, stairs, side, 0.0, 0.0, 0.0, 0.0, true, true, false);
            run("half, wall" + name, flat().fill(0.8, 0, -12, 1.8, 3, 12).fill(-1.8, 0, -12, -0.8, 3, 12), side, 0.0, 0.0, 0.0, 0.0, true, true, false);
        }
        System.out.println(failures == 0 ? "HALVES OK" : failures + " FAILURES");
        if (failures > 0) System.exit(1);
    }
}
