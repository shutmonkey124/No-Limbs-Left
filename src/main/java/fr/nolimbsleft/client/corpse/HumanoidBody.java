package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.ragdoll.Ragdoll;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A dead body built like a player, for its {@link Corpse}: its {@link CorpseRagdoll}, read as its model is posed. */
final class HumanoidBody implements LimpBody {

    /** From the middle of a torso lying down to the ground, and what is around the middles of the boxes (model pixels). */
    private static final double LYING = 2.6;
    private static final double REACH = 2.0;

    private final CorpseRagdoll boxes;
    private final BodyPose start;
    /** Blocks a model pixel is. */
    private final float pixel;
    /** Which of its sides is up, towards its back (1) or its front (-1): its limbs are drawn a little that way. */
    private float upSide;

    HumanoidBody(CorpseRagdoll boxes, BodyPose start, float pixel) {
        this.boxes = boxes;
        this.start = start;
        this.pixel = pixel;
        this.upSide = back().y < 0.0F ? -1.0F : 1.0F;
    }

    /** How far from the ground the torso, then each limb, stays (model pixels): what is worn on the {@code chest} and the {@code legs} lies in between. */
    static double[] gaps(double lift, boolean chest, boolean legs) {
        double[] gaps = new double[1 + Limb.LIMBS.size()];
        gaps[0] = gap(chest || legs) + lift;
        for (Limb limb : Limb.LIMBS) gaps[1 + limb.ordinal()] = gap(limb.isArm() ? chest : legs) + lift;
        return gaps;
    }

    private static double gap(boolean covered) {
        return covered ? CorpseTuning.ARMOUR_THICKNESS : CorpseTuning.GROUND_GAP;
    }

    @Override
    public Ragdoll ragdoll() {
        return boxes.ragdoll;
    }

    @Override
    public void giveWay() {
        boxes.giveWay();
    }

    @Override
    public void ticked() {
        float back = back().y;
        if (Math.abs(back) > 0.3F) upSide = Mth.approach(upSide, Math.signum(back), 0.1F);
    }

    /** Which way its back is. */
    private Vector3f back() {
        return boxes.chest.turn(1.0, new Quaternionf()).transform(new Vector3f(0.0F, 0.0F, 1.0F));
    }

    @Override
    public Vector3d feet(double partial, Quaternionf turn) {
        return boxes.feet(partial, turn);
    }

    @Override
    public void pose(BodyPose drawn, double partial, float settled) {
        float loose = 1.0F - settled;
        Quaternionf pelvis = boxes.pelvis.turn(partial, new Quaternionf());
        Quaternionf chest = boxes.chest.turn(partial, new Quaternionf());
        if (boxes.chest == boxes.pelvis) drawn.waist.identity();
        else drawn.waist.set(CorpseRagdoll.flip(new Quaternionf(pelvis).conjugate().mul(chest)));
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            Quaternionf turn;
            if (boxes.upper[i] == null) {
                // Its stump goes back to rest.
                turn = new Quaternionf().slerp(boxes.startTurns[i], loose);
            } else {
                Quaternionf upper = boxes.upper[i].turn(partial, new Quaternionf());
                if (boxes.lower[i] != null) {
                    Quaternionf lower = boxes.lower[i].turn(partial, new Quaternionf());
                    Quaternionf bent = new Quaternionf(upper).conjugate().mul(lower);
                    float angle = 2.0F * (float) Math.atan2(bent.w < 0.0F ? -bent.x : bent.x, Math.abs(bent.w));
                    drawn.bend[i] = Math.max(0.0F, limb.isArm() ? angle : -angle);
                }
                turn = CorpseRagdoll.flip(new Quaternionf(limb.isArm() ? chest : pelvis).conjugate().mul(upper));
            }
            drawn.turnPart(i, turn);
            drawn.pivots[i] = boxes.startPivots[i];
            drawn.depths[i] = CorpseTuning.LIMB_LIFTS[i] * upSide * settled;
        }
        // The neck goes back to rest; the torso is where the whole body is.
        drawn.loosen(Limb.HEAD.ordinal(), start, loose);
        drawn.loosen(BodyPose.TORSO, start, 0.0F);
    }

    @Override
    public Vector3d place(double partial) {
        Vector3d chest = boxes.chest.position(partial, new Vector3d());
        Vector3d middle = boxes.pelvis.position(partial, new Vector3d());
        double lowest = Math.min(chest.y, middle.y) - 2.0 * pixel;
        middle.add(chest).mul(0.5);
        middle.y = lowest;
        return middle;
    }

    @Override
    public Vector3d toWorld(double x, double y, double z, double partial) {
        return boxes.toWorld(x, y, z, partial);
    }

    /** What hangs, hangs from the shoulders and the neck: the ground is under them. */
    @Override
    public double ground(double partial) {
        return boxes.chest.position(partial, new Vector3d()).y - LYING * pixel;
    }

    @Override
    public double reach() {
        return REACH * pixel;
    }
}
