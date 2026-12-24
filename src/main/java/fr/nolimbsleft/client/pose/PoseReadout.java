package fr.nolimbsleft.client.pose;

import fr.nolimbsleft.limb.Limb;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the last frame drew of the local player's limbs, for the automatic test's measures: each limb's
 * blend with its pose and, while it is posed, where its solved pivot, joint and end are (world).
 * Written by the renderer at extraction ({@link LimbPose#place}); only tests read it.
 *
 * <p>While {@link #recordFrames} is on, it also keeps every frame's limbs of every player model as they
 * are drawn (vanilla motion and pose blended), written when the model is posed
 * ({@code pose.mc26.BentLimbs}), for the test to check frame by frame ({@link #drainFrames}).
 */
public final class PoseReadout {

    private static final int LIMBS = Limb.values().length;
    private static final float[] WEIGHTS = new float[LIMBS];
    private static final Vec3[] ROOTS = new Vec3[LIMBS];
    private static final Vec3[] JOINTS = new Vec3[LIMBS];
    private static final Vec3[] ENDS = new Vec3[LIMBS];
    private static boolean changesModel;
    private static boolean recordingFrames;
    private static final List<DrawnFrame> FRAMES = new ArrayList<>();
    /**
     * The frame already recorded for each key, a pose (26.x) or an entity at a time (1.x, whose poses are
     * reused from one entity to the next): a model is posed several times a frame (player, armour, submission, drawing).
     */
    private static final Map<Object, Integer> FRAME_INDEX = new HashMap<>();

    /**
     * One limb as one frame draws it (world positions).
     *
     * @param solved whether its posed rotation was solved for this very frame
     * @param bend   the drawn bend of its elbow or knee (radians)
     * @param target where its end was aimed (world), null while it is not posed
     */
    public record DrawnLimb(boolean present, float weight, boolean solved, float bend, float lengthScale, Vec3 root, Vec3 joint, Vec3 end, @Nullable Vec3 target) {}

    /**
     * One player model as one frame draws it.
     *
     * @param time the frame's time, in ticks (the entity's tick count plus the partial tick)
     */
    public record DrawnFrame(int entityId, boolean local, float time, Vec3 feet, float bodyYaw, DrawnLimb[] limbs) {}

    private PoseReadout() {}

    public static void record(Limb limb, float weight, @Nullable Vec3 root, @Nullable Vec3 joint, @Nullable Vec3 end) {
        int i = limb.ordinal();
        WEIGHTS[i] = weight;
        ROOTS[i] = root;
        JOINTS[i] = joint;
        ENDS[i] = end;
    }

    public static void recordChangesModel(boolean changes) {
        changesModel = changes;
    }

    public static float weight(Limb limb) {
        return WEIGHTS[limb.ordinal()];
    }

    /** Where the solved limb's pivot, joint and end are (world), null while it is not posed. */
    @Nullable
    public static Vec3 root(Limb limb) {
        return ROOTS[limb.ordinal()];
    }

    @Nullable
    public static Vec3 joint(Limb limb) {
        return JOINTS[limb.ordinal()];
    }

    @Nullable
    public static Vec3 end(Limb limb) {
        return ENDS[limb.ordinal()];
    }

    /** Starts or stops keeping each frame's drawn limbs (off unless the test needs them: it costs a little every frame). */
    public static void recordFrames(boolean on) {
        recordingFrames = on;
        FRAMES.clear();
        FRAME_INDEX.clear();
    }

    public static boolean isRecordingFrames() {
        return recordingFrames;
    }

    /** Records {@code frame}, drawn for {@code key}: a later record with an equal key replaces it. */
    public static void recordFrame(Object key, DrawnFrame frame) {
        Integer index = FRAME_INDEX.get(key);
        if (index != null) {
            FRAMES.set(index, frame);
        } else {
            FRAME_INDEX.put(key, FRAMES.size());
            FRAMES.add(frame);
        }
    }

    /** The frames recorded since the last call, oldest first. */
    public static List<DrawnFrame> drainFrames() {
        List<DrawnFrame> frames = new ArrayList<>(FRAMES);
        FRAMES.clear();
        FRAME_INDEX.clear();
        return frames;
    }

    /** Did the last frame draw any limb unlike vanilla (posed, or missing)? */
    public static boolean changesModel() {
        return changesModel;
    }
}
