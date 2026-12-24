package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.pose.PoseReadout;
import fr.nolimbsleft.client.pose.PoseReadout.DrawnFrame;
import fr.nolimbsleft.client.pose.PoseReadout.DrawnLimb;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Frame by frame checks of the limbs of every player model drawn while a grab is filmed
 * ({@link GrabSteps}), from {@link PoseReadout#drainFrames}: no value that is not a number, no posed limb
 * drawn with a pose not solved for its frame, no elbow or knee folded so far that its mitred seam turns
 * the limb's faces inside out, segments of constant length, each joint and end moving smoothly from one frame to the next (relative to its shoulder or hip, so that
 * the body's own motion does not count) and, for a grab, each hand fully on its target where it was aimed.
 */
final class PoseFrameCheck {

    /** Half the thickness of a limb with its outer layer, and the length of each of its segments (model pixels). */
    private static final double HALF_THICKNESS = 2.25;
    private static final double SEGMENT = 6.0;
    /**
     * Fastest a hand or foot may move from its shoulder or hip (blocks per tick, beyond the body's own
     * speed): vanilla's sprinting swing stays well under it. Measured over at least {@link #MIN_SPAN} ticks, so that very short frames do
     * not turn rounding into speed.
     */
    private static final double MAX_SPEED = 1.5;
    private static final double MIN_SPAN = 0.05;
    /** A frame further than this from the previous one (blocks, ticks, degrees of body turn) is a cut, not motion. */
    private static final double CUT_DISTANCE = 1.5;
    private static final double CUT_TIME = 1.5;
    private static final double CUT_TURN = 45.0;

    private final String label;
    /** Whether limbs in their own motion are checked too (a grab poses the held player's limbs without aiming them). */
    private final boolean everyLimb;
    /** Furthest a limb fully aimed may end from its target (blocks). */
    private final double maxMiss;
    private final Map<Integer, DrawnFrame> previous = new HashMap<>();
    /** Each model's first drawn segment lengths, per limb (upper, lower): slim and wide arms differ. */
    private final Map<Integer, double[][]> firstLengths = new HashMap<>();
    private int frames;
    private int nonFinite;
    private int unsolved;
    private int inverted;
    private double maxBend;
    private double maxSeam;
    private double maxLengthChange;
    private double maxSpeed;
    private String maxSpeedAt = "-";
    private String firstUnsolvedAt = "-";
    private String firstInvertedAt = "-";
    private double worstMiss;
    private String worstMissAt = "-";

    /** Only posed limbs, with no target to reach: the check before a grab is filmed. */
    PoseFrameCheck() {
        this("pose", false, Double.POSITIVE_INFINITY);
    }

    PoseFrameCheck(String label, boolean everyLimb, double maxMiss) {
        this.label = label;
        this.everyLimb = everyLimb;
        this.maxMiss = maxMiss;
    }

    /**
     * Checks the frames drawn since the last call; {@code step} names where the test is, for the log.
     * Returns how many of them drew the local player.
     */
    int check(String step) {
        int local = 0;
        for (DrawnFrame frame : PoseReadout.drainFrames()) {
            frames++;
            if (frame.local()) local++;
            DrawnFrame before = previous.put(frame.entityId(), frame);
            boolean continuous = before != null && isContinuous(before, frame);
            for (Limb limb : Limb.LIMBS) {
                int i = limb.ordinal();
                DrawnLimb drawn = frame.limbs()[i];
                if (!drawn.present()) continue;
                if (!isFinite(drawn)) {
                    nonFinite++;
                    continue;
                }
                String at = format("%s, %s of %s, weight %.2f, time %.2f", step, name(limb), frame.local() ? "the player" : "entity " + frame.entityId(),
                        drawn.weight(), frame.time());
                if (drawn.weight() > 0 && !drawn.solved()) {
                    if (unsolved++ == 0) firstUnsolvedAt = at;
                }
                double bend = Math.abs(drawn.bend());
                maxBend = Math.max(maxBend, bend);
                double seam = HALF_THICKNESS * Math.tan(bend / 2);
                maxSeam = Math.max(maxSeam, seam);
                if (seam >= SEGMENT) {
                    if (inverted++ == 0) firstInvertedAt = at + format(", bend %.2f rad", bend);
                }
                double upper = drawn.joint().distanceTo(drawn.root());
                double lower = drawn.end().distanceTo(drawn.joint());
                double[] first = firstLengths.computeIfAbsent(frame.entityId(), id -> new double[Limb.values().length][])[i];
                // A grabber's arms grow and shrink while holding: only vanilla-length limbs are checked.
                boolean vanillaLength = drawn.lengthScale() == 1.0F;
                if (vanillaLength && first == null) {
                    firstLengths.get(frame.entityId())[i] = new double[] {upper, lower};
                } else if (vanillaLength) {
                    maxLengthChange = Math.max(maxLengthChange, Math.max(Math.abs(upper - first[0]), Math.abs(lower - first[1])));
                }
                if (drawn.weight() >= 0.999F && drawn.target() != null && drawn.end().distanceTo(drawn.target()) > worstMiss) {
                    worstMiss = drawn.end().distanceTo(drawn.target());
                    worstMissAt = at + format(", aimed %.3f blocks from its root, the limb %.3f + %.3f long, bend %.2f",
                            drawn.target().distanceTo(drawn.root()), drawn.joint().distanceTo(drawn.root()), drawn.end().distanceTo(drawn.joint()), drawn.bend());
                }
                if (!continuous) continue;
                DrawnLimb last = before.limbs()[i];
                // Vanilla's own motion (both frames unposed) is not checked: a mannequin moved by /tp swings its limbs as it likes.
                if (!last.present() || !everyLimb && drawn.weight() <= 0 && last.weight() <= 0) continue;
                double span = Math.max(MIN_SPAN, frame.time() - before.time());
                double move = Math.max(
                        drawn.end().subtract(drawn.root()).distanceTo(last.end().subtract(last.root())),
                        drawn.joint().subtract(drawn.root()).distanceTo(last.joint().subtract(last.root())));
                // A body moving fast (a mannequin's /tp, smoothed over 3 ticks) may swing its limbs that much faster.
                double bodyMove = frame.feet().distanceTo(before.feet());
                double speed = Math.max(0, move - bodyMove) / span;
                if (speed > maxSpeed) {
                    maxSpeed = speed;
                    maxSpeedAt = at + format(", moved %.3f blocks (the body %.3f) in %.3f ticks, weight before %.2f",
                            move, bodyMove, frame.time() - before.time(), last.weight());
                }
            }
        }
        return local;
    }

    /** Logs the worst values met, and fails the test on any violation. */
    void report() {
        DevAutoTest.log(format("%s frames: %d frames; bend at most %.3f rad (mitred seam %.2f of %.0f pixels); segment lengths vary by at most %.6f blocks;"
                + " fastest hand, foot, elbow or knee %.3f blocks/tick beyond the body's speed (%s); a fully aimed end at most %.4f blocks off its target (%s)", label, frames, maxBend, maxSeam, SEGMENT, maxLengthChange, maxSpeed, maxSpeedAt, worstMiss, worstMissAt));
        DevAutoTest.log(format("%s frames: %d non-finite limbs; %d posed limbs drawn unsolved (first: %s); %d limbs inside out (first: %s)",
                label, nonFinite, unsolved, firstUnsolvedAt, inverted, firstInvertedAt));
        if (frames == 0) DevAutoTest.fail("no frame of the limbs was recorded");
        if (nonFinite > 0) DevAutoTest.fail("a limb was drawn with a value that is not a number");
        if (unsolved > 0) DevAutoTest.fail("a posed limb was drawn with a pose not solved for its frame");
        if (inverted > 0) DevAutoTest.fail("an elbow or knee folded so far that its limb was drawn inside out");
        if (maxLengthChange > 1.0E-4) DevAutoTest.fail("a drawn limb segment changed length");
        if (maxSpeed > MAX_SPEED) DevAutoTest.fail("a limb jumped from one frame to the next");
        if (worstMiss > maxMiss) DevAutoTest.fail(format("a limb ended %.3f blocks off where it was aimed (%s)", worstMiss, worstMissAt));
    }

    private static boolean isContinuous(DrawnFrame before, DrawnFrame frame) {
        double turn = Math.abs(((frame.bodyYaw() - before.bodyYaw()) % 360 + 540) % 360 - 180);
        double time = frame.time() - before.time();
        return time > 0 && time <= CUT_TIME && frame.feet().distanceTo(before.feet()) <= CUT_DISTANCE && turn <= CUT_TURN;
    }

    private static boolean isFinite(DrawnLimb limb) {
        return Float.isFinite(limb.weight()) && Float.isFinite(limb.bend()) && isFinite(limb.root()) && isFinite(limb.joint()) && isFinite(limb.end());
    }

    private static boolean isFinite(Vec3 v) {
        return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }

    private static String name(Limb limb) {
        return limb.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }
}
