package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.grab.GrabTuning;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tissue that joins the two halves of a body as they are split apart: thin fibres all along, sheets
 * of membrane (strips one above the other, the upper ones giving first: a sheet tears from its edge),
 * tendons at the hard points, a loop or two of gut. Each joins the halves from when the tear passes it,
 * gives a little for good as it is stretched ({@link Strand#rest}), and snaps once, when the gap there
 * first grows past what it bears: found beforehand from the split's own motion ({@link SplitMotion}), so
 * that what a strand looks like stays a pure function of time, the same on every client. Drawn by
 * {@code client.gore.SplitStrandMesh}.
 */
public final class SplitStrands {

    public enum Kind { FIBRE, SHEET, TENDON, GUT }

    /** Where strands of a kind are drawn from: how many, between which heights and depths (pixels), how thick, the gap they snap at. */
    private record Patch(Kind kind, int count, float y0, float y1, float z0, float z1, float width0, float width1, float gap0, float gap1) {}

    private static final Patch[] PATCHES = {
            new Patch(Kind.FIBRE, 10, -7.0F, -0.5F, -3.2F, 3.2F, 0.2F, 0.32F, 0.9F, 3.0F),
            new Patch(Kind.FIBRE, 10, 0.0F, 3.0F, -1.7F, 1.7F, 0.22F, 0.44F, 1.2F, 4.8F),
            new Patch(Kind.FIBRE, 13, 3.0F, 7.5F, -1.7F, 1.7F, 0.22F, 0.44F, 1.2F, 5.0F),
            new Patch(Kind.FIBRE, 16, 7.5F, 11.8F, -1.7F, 1.7F, 0.22F, 0.48F, 1.4F, 5.2F),
            new Patch(Kind.TENDON, 2, -0.2F, 1.4F, -0.6F, 1.6F, 0.6F, 0.8F, 5.0F, 8.0F),
            new Patch(Kind.TENDON, 1, 2.2F, 3.4F, -1.5F, -1.0F, 0.5F, 0.7F, 4.0F, 6.0F),
            new Patch(Kind.TENDON, 1, 5.0F, 7.0F, 0.7F, 1.4F, 0.6F, 0.8F, 5.0F, 8.0F),
            new Patch(Kind.TENDON, 2, 10.6F, 11.7F, -1.2F, 1.4F, 0.6F, 0.9F, 4.5F, 7.5F),
            new Patch(Kind.GUT, 1, 8.0F, 8.6F, -1.4F, -0.9F, 0.5F, 0.6F, 6.0F, 7.5F),
            new Patch(Kind.GUT, 1, 9.2F, 9.9F, -1.2F, -0.4F, 0.55F, 0.65F, 7.0F, 9.0F),
    };
    /** Sheets: the height of the top of each, its depth, how many strips, and the gap its last strip snaps at. */
    private static final float[][] SHEETS = {
            {-1.4F, -2.2F, 4, 2.8F}, {0.4F, 1.5F, 4, 3.2F}, {2.0F, -1.7F, 3, 2.6F}, {4.6F, 1.8F, 4, 3.2F},
            {6.6F, -1.75F, 6, 5.2F}, {8.0F, 0.6F, 4, 4.6F}, {8.6F, 1.8F, 6, 5.4F}, {9.4F, -1.7F, 5, 5.0F}
    };
    /** The height of a sheet's strip. */
    private static final float STRIP = 0.5F;
    /** How often the motion is sampled to find when each strand snaps (ticks). */
    private static final float SAMPLE = 0.25F;
    /** Whatever is left snaps this long after the halves came apart. */
    public static final float LAST_SNAP = GrabTuning.SPLIT_APART_TICK + 6.0F;
    private static final int MAX_CACHED = 16;

    /**
     * A strand across the tear, at the height {@code y} and depth {@code z} (model pixels), {@code width}
     * thick: the tear reaches it at tick {@code reached} of the split, it snaps at tick {@code snapped}
     * ({@code breakAt} of its length from the left half), {@code snapGap} pixels long; {@code widest}: the widest the gap has been,
     * every {@link #SAMPLE} from {@code reached} on; {@code pick}: a number for its own variety.
     */
    public record Strand(Kind kind, float y, float z, float width, float reached, float snapped, float breakAt, float snapGap, float[] widest, int pick) {

        /** Its length once let slack, at tick {@code time}: as far as it has been stretched so far. */
        public float rest(float time) {
            float i = Mth.clamp((time - reached) / SAMPLE, 0.0F, widest.length - 1.0F);
            int below = (int) i;
            return Mth.lerp(i - below, widest[below], widest[Math.min(widest.length - 1, below + 1)]);
        }
    }

    private record Key(int seed, float shift, float crown, float torsoHeight) {}

    private static final Map<Key, List<Strand>> CACHE = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, List<Strand>> eldest) {
            return size() > MAX_CACHED;
        }
    };

    private SplitStrands() {}

    /** The strands of the body of {@code seed}, the top of its torso at {@code shift} and that of its head {@code crown} from there (model pixels). */
    static List<Strand> of(int seed, float shift, float crown, float torsoHeight) {
        return CACHE.computeIfAbsent(new Key(seed, shift, crown, torsoHeight), key -> grow(seed, shift, crown, torsoHeight));
    }

    private static List<Strand> grow(int seed, float shift, float crown, float torsoHeight) {
        List<SplitPose> motion = new ArrayList<>();
        for (float t = GrabTuning.SPLIT_TEAR_TICK; t <= LAST_SNAP; t += SAMPLE) motion.add(SplitMotion.pose(t, seed, shift, crown, torsoHeight));
        List<Strand> strands = new ArrayList<>();
        int pick = 0;
        for (Patch patch : PATCHES) {
            for (int i = 0; i < patch.count(); i++, pick++) {
                float y = Mth.lerp((i + 0.5F + 0.45F * SplitPose.noise(seed + 11, pick)) / patch.count(), patch.y0(), patch.y1());
                strands.add(strand(motion, patch.kind(), (torsoHeight == SplitPose.CROTCH ? y : SplitMotion.height(y, -16, torsoHeight)) + shift, pick(seed + 12, pick, patch.z0(), patch.z1()),
                        pick(seed + 13, pick, patch.width0(), patch.width1()), pick(seed + 14, pick, patch.gap0(), patch.gap1()), seed, pick));
            }
        }
        for (float[] sheet : SHEETS) {
            int strips = (int) sheet[2];
            float top = sheet[0] + 0.5F * SplitPose.noise(seed + 15, pick);
            float strength = sheet[3] * (1.0F + 0.2F * SplitPose.noise(seed + 16, pick));
            for (int i = 0; i < strips; i++, pick++) {
                float gap = strength * Mth.lerp((i + 0.4F * SplitPose.noise(seed + 17, pick)) / (strips - 1.0F), 0.45F, 1.0F);
                strands.add(strand(motion, Kind.SHEET, (top + i * STRIP) * (torsoHeight / SplitPose.CROTCH) + shift, sheet[1], STRIP * 1.1F, Math.max(0.6F, gap), seed, pick));
            }
        }
        return strands;
    }

    private static Strand strand(List<SplitPose> motion, Kind kind, float y, float z, float width, float snapGap, int seed, int pick) {
        Vector3f left = new Vector3f();
        Vector3f right = new Vector3f();
        float reached = LAST_SNAP;
        float snapped = LAST_SNAP;
        List<Float> widest = new ArrayList<>();
        float most = 0.0F;
        for (SplitPose pose : motion) {
            if (y >= pose.crack()) continue;
            if (widest.isEmpty()) reached = pose.time();
            most = Math.max(most, pose.place(1.0F, 0.0F, y, z, left).distance(pose.place(-1.0F, 0.0F, y, z, right)));
            widest.add(most);
            if (most >= snapGap) {
                snapped = pose.time();
                break;
            }
        }
        float[] lengths = new float[Math.max(1, widest.size())];
        for (int i = 0; i < widest.size(); i++) lengths[i] = widest.get(i);
        return new Strand(kind, y, z, width, reached, snapped, pick(seed + 18, pick, 0.25F, 0.75F), Math.max(most, 0.1F), lengths, pick);
    }

    private static float pick(int seed, int i, float from, float to) {
        return Mth.lerp(0.5F + 0.5F * SplitPose.noise(seed, i), from, to);
    }
}
