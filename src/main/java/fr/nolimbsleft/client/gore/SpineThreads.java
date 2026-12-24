package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.gore.TissueStrands.Strand;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * What still ties the spine a grabber pulls out ({@link HeadTear}) to the body: as each vertebra comes out
 * of the hole in the neck, nerves and shreds of flesh between it and the hole's rim, which stretch and snap
 * one after another ({@link TissueStrands}), the shreds springing back to both, then drawing in. Drawn by
 * {@link HeadRenderer}; where the vertebrae are is {@link Spine}'s, when each came out, the tear's.
 */
final class SpineThreads {

    private static final int PER_VERTEBRA = 2;
    /** How far a vertebra is out when its threads snap (pixels). */
    private static final float REACH_MIN = 1.8F;
    private static final float REACH_MAX = 4.6F;
    private static final float WIDTH_MIN = 0.26F;
    private static final float WIDTH_MAX = 0.5F;
    private static final float SLACK = 1.1F;
    /** The hole's rim: how high above the torso and how wide (pixels). */
    private static final float RIM_HEIGHT = 1.2F;
    private static final float RIM = 1.25F;
    /** Snapped, the shreds draw in after this long, over as long (ticks). */
    private static final float SHREDS_TICKS = 3.0F;

    private SpineThreads() {}

    /**
     * The threads of a spine whose nodes are {@code nodes}, coming out of {@code hole} (both in one space,
     * model pixels, y down), its variant {@code seed}; in {@code paint} without gore.
     */
    static List<TornMesh.Quad> of(HeadTear tear, Vector3f[] nodes, Vector3f hole, int seed, TissueStrands.Paint paint) {
        List<TornMesh.Quad> quads = new ArrayList<>();
        if (!tear.isSnapped() || tear.kind() != BodyKind.FLESH) return quads;
        for (int i = 1; i < nodes.length; i++) {
            float along = i * LimbTuning.SPINE_PITCH;
            RandomSource random = RandomSource.create(seed * 67L + i);
            for (int k = 0; k < PER_VERTEBRA; k++) {
                float angle = random.nextFloat() * Mth.TWO_PI;
                float reach = Mth.lerp(random.nextFloat(), REACH_MIN, REACH_MAX);
                float width = Mth.lerp(random.nextFloat(), WIDTH_MIN, WIDTH_MAX);
                float breaksAt = 0.25F + 0.5F * random.nextFloat();
                float phase = random.nextFloat();
                GoreMaterial material = random.nextFloat() < 0.65F ? GoreMaterial.TENDON : GoreMaterial.MUSCLE;
                if (raisedFor(tear, along) < 0.0F) continue;
                float broken = raisedFor(tear, along + reach);
                float remains = broken < 0.0F ? 1.0F : 1.0F - GoreFaces.smooth((broken - SHREDS_TICKS) / SHREDS_TICKS);
                if (remains <= 0.0F) continue;
                Vector3f rim = new Vector3f(hole).add(RIM * Mth.cos(angle), -RIM_HEIGHT, RIM * Mth.sin(angle));
                Vector3f onSpine = new Vector3f(nodes[i]).add(0.5F * Mth.cos(angle), 0.0F, 0.5F * Mth.sin(angle));
                TissueStrands.add(quads, List.of(new Strand(new Vector3f(), new Vector3f(), width, SLACK, 1.0F, breaksAt, phase, material)),
                        new Matrix4f().translation(rim), new Matrix4f().translation(onSpine), reach, opening -> broken, remains, true, paint);
            }
        }
        return quads;
    }

    /** How long ago the spine was {@code out} model pixels out of its hole (ticks); negative if it is not yet. */
    private static float raisedFor(HeadTear tear, float out) {
        float socketUp = -Decapitations.SPINE_ROOT.y() - GoreTuning.NECK_HOLE_FLOOR;
        return tear.raisedFor(out * SpineTuning.SLACK - socketUp);
    }
}
