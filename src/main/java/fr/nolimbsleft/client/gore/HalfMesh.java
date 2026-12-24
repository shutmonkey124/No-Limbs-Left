package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.pose.Fold;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * One half of a split body, or what it wears, as it falls and lies: cut once, straight ({@link SplitMesh#half}), then bent along its
 * {@link HalfRagdoll} each time it has moved ({@link #pose}): head and torso, inside and outside, corner by corner, every
 * height by one and the same turn, so that nothing gapes; its arm and leg cut and turned at the elbow and knee ({@link Fold}).
 */
final class HalfMesh {

    /** A limb's boxes: which it is ({@link HalfRagdoll#ARM}, {@link HalfRagdoll#LEG}), and how far down it bends. */
    private record Jointed(int limb, float joint, List<SplitMesh.LimbBox> boxes) {}

    private final SplitMesh straight;
    private final List<Jointed> limbs = new ArrayList<>();
    /** As last posed: the straight mesh's quads, moved, then what is made anew each time. */
    final SplitMesh posed;

    /** {@code joints}: how far down the arm and the leg bend. */
    HalfMesh(SplitMesh straight, List<SplitRenderer.LimbPart> parts, float side, float[] joints) {
        this.straight = straight;
        this.posed = new SplitMesh(straight.gore);
        for (int i = 0; i < straight.quads().size(); i++) {
            for (TornMesh.Quad quad : straight.quads().get(i)) {
                float[][] corners = new float[quad.corners().length][];
                for (int c = 0; c < corners.length; c++) corners[c] = quad.corners()[c].clone();
                posed.quads().get(i).add(new TornMesh.Quad(corners, new Vector3f(quad.normal()), quad.color()));
            }
        }
        for (SplitRenderer.LimbPart part : parts) {
            if (part.limb().isRight() == side > 0.0F) continue;
            int limb = part.limb().isArm() ? HalfRagdoll.ARM : HalfRagdoll.LEG;
            limbs.add(new Jointed(limb, joints[limb], SplitMesh.limb(part.part())));
        }
    }

    /** Moves it where {@code frames} says. */
    void pose(HalfRagdoll.Frames frames) {
        Vector3f at = new Vector3f();
        for (int i = 0; i < straight.quads().size(); i++) {
            List<TornMesh.Quad> from = straight.quads().get(i);
            List<TornMesh.Quad> to = posed.quads().get(i);
            if (to.size() > from.size()) to.subList(from.size(), to.size()).clear();
            for (int q = 0; q < from.size(); q++) {
                TornMesh.Quad quad = from.get(q);
                SplitMesh.Hold hold = straight.holds.get(i).get(q);
                HalfRagdoll.Column column = hold.head() ? frames.head : frames.torso;
                float middle = 0.0F;
                for (int c = 0; c < quad.corners().length; c++) {
                    float[] corner = quad.corners()[c];
                    float along = Float.isNaN(hold.at()) ? corner[1] : hold.at();
                    middle += along / quad.corners().length;
                    column.place(along, corner[0], corner[1], corner[2], at);
                    float[] moved = to.get(q).corners()[c];
                    moved[0] = at.x;
                    moved[1] = at.y;
                    moved[2] = at.z;
                }
                column.turned(middle, quad.normal().x(), quad.normal().y(), quad.normal().z(), (Vector3f) to.get(q).normal());
            }
        }
        for (Jointed limb : limbs) {
            Matrix4f matrix = frames.limbs[limb.limb];
            Fold fold = Fold.hinge(limb.joint, frames.bends[limb.limb], 1.0F);
            for (SplitMesh.LimbBox box : limb.boxes) {
                float[] e = box.extent();
                Fold.Seam seam = fold.seam(e[0], e[1], e[2], e[3], e[4], e[5]);
                for (TornMesh.Quad quad : box.quads()) {
                    fold.cut(quad.corners(), quad.normal(), seam, (corners, normal) -> {
                        float[][] moved = new float[corners.length][];
                        for (int c = 0; c < corners.length; c++) {
                            matrix.transformPosition(corners[c][0], corners[c][1], corners[c][2], at);
                            moved[c] = new float[] {at.x, at.y, at.z, corners[c][3], corners[c][4]};
                        }
                        posed.skin.add(new TornMesh.Quad(moved, matrix.transformDirection(normal, new Vector3f()), quad.color()));
                    });
                }
            }
        }
    }
}
