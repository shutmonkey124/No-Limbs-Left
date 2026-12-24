package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.gore.Decapitations;
import fr.nolimbsleft.client.gore.Decapitations.DrawnHead;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Frame by frame checks of the torn-off heads and their spines drawn while the decapitation steps run
 * ({@link DecapitationSteps}), from {@link Decapitations#drainFrames}: no value that is not a number,
 * each link of the spine its own length, the head and every vertebra moving smoothly from one frame to
 * the next (a vertebra relative to the head, so that a thrown head's own flight does not count: no jump
 * when the spine comes out of the body, nor when the head goes from the hand to its thrown entity), and
 * while the head is in the grabber's hand, the hand aimed right where it grips the head.
 */
final class SpineFrameCheck {

    /** Furthest a link may stray from its length (share of it): the chain is solved, not exact, between passes. */
    private static final double MAX_STRETCH = 0.08;
    /** Fastest the head may move, and a vertebra beyond the head (blocks per tick): far above a throw's speed. */
    private static final double MAX_HEAD_SPEED = 1.5;
    private static final double MAX_VERTEBRA_SPEED = 1.5;
    /** Measured over at least this long (ticks), so that very short frames do not turn rounding into speed. */
    private static final double MIN_SPAN = 0.05;
    /** Furthest the hand may be aimed from where it grips the head (blocks). */
    private static final double MAX_GRIP_MISS = 0.01;

    private final Map<Integer, DrawnHead> previous = new HashMap<>();
    private int frames;
    private int nonFinite;
    private double maxStretch;
    private String maxStretchAt = "-";
    private double maxHeadSpeed;
    private String maxHeadSpeedAt = "-";
    private double maxVertebraSpeed;
    private String maxVertebraSpeedAt = "-";
    private double maxGripMiss;
    private int heldFrames;

    /** Checks the frames drawn since the last call; {@code step} names where the test is, for the log. */
    void check(String step) {
        for (DrawnHead frame : Decapitations.drainFrames()) {
            frames++;
            Vec3[] nodes = frame.nodes();
            boolean finite = isFinite(frame.placement().center());
            for (Vec3 node : nodes) finite &= isFinite(node);
            if (!finite) {
                nonFinite++;
                continue;
            }
            String at = format("%s, time %.2f", step, frame.time());
            double link = LimbTuning.SPINE_PITCH * Limb.PIXEL * frame.placement().scale();
            for (int i = 0; i < nodes.length - 1; i++) {
                double stretch = Math.abs(nodes[i + 1].distanceTo(nodes[i]) - link) / link;
                if (stretch > maxStretch) {
                    maxStretch = stretch;
                    maxStretchAt = at + format(", link %d", i);
                }
            }
            if (frame.grip() != null && frame.handTarget() != null) {
                heldFrames++;
                maxGripMiss = Math.max(maxGripMiss, frame.grip().distanceTo(frame.handTarget()));
            }
            DrawnHead before = previous.put(frame.id(), frame);
            if (before == null || frame.time() <= before.time()) continue;
            double span = Math.max(MIN_SPAN, frame.time() - before.time());
            Vec3 headMove = frame.placement().center().subtract(before.placement().center());
            double headSpeed = headMove.length() / span;
            if (headSpeed > maxHeadSpeed) {
                maxHeadSpeed = headSpeed;
                maxHeadSpeedAt = at + format(", moved %.3f blocks in %.3f ticks", headMove.length(), frame.time() - before.time());
            }
            for (int i = 1; i < nodes.length; i++) {
                double move = nodes[i].subtract(before.nodes()[i]).subtract(headMove).length();
                double speed = move / span;
                if (speed > maxVertebraSpeed) {
                    maxVertebraSpeed = speed;
                    maxVertebraSpeedAt = at + format(", node %d moved %.3f blocks beyond the head in %.3f ticks", i, move, frame.time() - before.time());
                }
            }
        }
    }

    /** Logs the worst values met, and fails the test on any violation. */
    void report() {
        DevAutoTest.log(format("spine frames: %d frames (%d in the hand), %d not finite; links stray at most %.1f%% from their length (%s);"
                        + " head at most %.3f blocks/tick (%s); a vertebra at most %.3f blocks/tick beyond the head (%s); hand at most %.4f blocks from its grip",
                frames, heldFrames, nonFinite, maxStretch * 100, maxStretchAt, maxHeadSpeed, maxHeadSpeedAt, maxVertebraSpeed, maxVertebraSpeedAt, maxGripMiss));
        if (frames == 0) DevAutoTest.fail("no frame of a torn-off head was recorded");
        if (nonFinite > 0) DevAutoTest.fail("a spine was drawn with a value that is not a number");
        if (maxStretch > MAX_STRETCH) DevAutoTest.fail("a link of the spine was drawn stretched or squashed");
        if (maxHeadSpeed > MAX_HEAD_SPEED) DevAutoTest.fail("a torn-off head jumped from one frame to the next");
        if (maxVertebraSpeed > MAX_VERTEBRA_SPEED) DevAutoTest.fail("a vertebra jumped from one frame to the next");
        if (maxGripMiss > MAX_GRIP_MISS) DevAutoTest.fail(format("the hand was aimed %.3f blocks off where it grips the head", maxGripMiss));
    }

    private static boolean isFinite(Vec3 v) {
        return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }
}
