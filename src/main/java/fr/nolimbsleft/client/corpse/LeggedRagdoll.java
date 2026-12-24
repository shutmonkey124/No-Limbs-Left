package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.ragdoll.Ragdoll;
import fr.nolimbsleft.ragdoll.RagdollTuning;
import fr.nolimbsleft.ragdoll.RigidBox;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.Random;
import java.util.function.Predicate;

/**
 * A headless trunk on legs as a {@link Ragdoll}: the boxes of its trunk stiff together, and each leg it still has in one box, limp on its
 * hip. It takes over a body as it was drawn, with the speed it had, as {@link CorpseRagdoll} does one built like a player. Knows
 * nothing of the game: {@link LeggedBody} reads it.
 */
final class LeggedRagdoll {

    private static final Vector3d ALONG = new Vector3d(0.0, -1.0, 0.0);

    final Ragdoll ragdoll;
    /** By {@link LeggedMeasures#part}, null for a leg it has lost. */
    final RigidBox[] boxes;

    private final LeggedMeasures measures;
    private final LeggedBuild build;
    /** Blocks a model pixel is. */
    private final double pixel;
    /** From each box's own axes, its length along y, to its part's at rest. */
    private final Quaterniond[] lengths;
    private final boolean stands;
    /** Which way it goes over, on end. */
    private final boolean onBack;
    private int ticks;
    private final Vector3d lean = new Vector3d();

    /**
     * The turns and pivots of {@code now} and {@code before} are in the order of {@link LeggedMeasures#part}; {@code before}: how it stood
     * {@code ago} ticks earlier, null if that is not known; {@code gap}: how far it stays from the ground (model pixels);
     * {@code pushedBack}: someone holds it from the front.
     */
    LeggedRagdoll(LeggedMeasures measures, LeggedBuild build, double pixel, CorpseRagdoll.Stance now, CorpseRagdoll.Stance before, double ago,
                  Predicate<Limb> has, double gap, boolean pushedBack, long seed) {
        this.measures = measures;
        this.build = build;
        this.pixel = pixel;
        this.ragdoll = new Ragdoll(pixel / Limb.PIXEL);
        this.boxes = new RigidBox[measures.parts()];
        this.lengths = new Quaterniond[boxes.length];
        int trunk = measures.trunk().length;
        for (int i = 0; i < boxes.length; i++) {
            LeggedMeasures.Piece piece = measures.part(i);
            lengths[i] = i < trunk ? new Quaterniond() : new Quaterniond().rotationTo(ALONG, direction(piece));
            Limb limb = i < trunk ? null : measures.limbs()[i - trunk];
            if (limb != null && !has.test(limb)) continue;
            Vector3d half = new Quaterniond(lengths[i]).conjugate().transform(new Vector3d(piece.half(0), piece.half(1), piece.half(2))).absolute().mul(pixel);
            boxes[i] = ragdoll.box(half.x, half.y, half.z, gap * pixel, i < trunk ? build.trunk()[i] : build.legs()[i - trunk].mass());
        }
        CorpseRagdoll.start(ragdoll, now, before, ago, this::place);
        join(now);

        Random random = new Random(seed * 0x9E3779B97F4A7C15L);
        Quaternionf turn = boxes[0].turn(1.0, new Quaternionf());
        stands = turn.transform(new Vector3d(0.0, 1.0, 0.0)).y > CorpseTuning.STANDING;
        double way = (random.nextDouble() * 2.0 - 1.0) * (pushedBack ? CorpseTuning.LEAN_ASIDE : Math.PI);
        turn.transform(lean.set(Math.sin(way), 0.0, Math.cos(way)).mul(build.lean() * (0.7 + 0.6 * random.nextDouble())));
        lean.y = 0.0;
        onBack = random.nextFloat() < CorpseTuning.ON_BACK_CHANCE;
    }

    /** Which way a leg goes from its hip, at rest (the body's axes): along the axis its box is furthest on. */
    private static Vector3d direction(LeggedMeasures.Piece leg) {
        int longest = 0;
        for (int axis = 1; axis < 3; axis++) if (Math.abs(leg.middle(axis)) > Math.abs(leg.middle(longest))) longest = axis;
        Vector3d way = new Vector3d();
        return way.setComponent(longest, Math.signum(leg.middle(longest)) * (longest == 2 ? 1.0 : -1.0));
    }

    /** Every box where {@code stance} has it, still. */
    private void place(CorpseRagdoll.Stance stance) {
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i] == null) continue;
            LeggedMeasures.Piece piece = measures.part(i);
            Vector3d at = CorpseRagdoll.world(stance, i, new Vector3d(piece.middle(0), piece.middle(1), piece.middle(2)), pixel);
            boxes[i].place(at.x, at.y, at.z, CorpseRagdoll.worldTurn(stance, i).mul(lengths[i]));
        }
    }

    private void join(CorpseRagdoll.Stance now) {
        int trunk = measures.trunk().length;
        for (int i = 1; i < trunk; i++) {
            Vector3d at = CorpseRagdoll.world(now, i, new Vector3d(), pixel);
            ragdoll.join(boxes[0], boxes[i], at.x, at.y, at.z).cone(0.0, 1.0, 0.0, 1.0, CorpseTuning.TRUNK_GIVE, CorpseTuning.TRUNK_GIVE, CorpseTuning.TRUNK_DAMPING);
        }
        for (int leg = 0; leg < build.legs().length; leg++) {
            RigidBox box = boxes[trunk + leg];
            if (box == null) continue;
            LeggedBuild.Leg joint = build.legs()[leg];
            Vector3d hip = CorpseRagdoll.world(now, trunk + leg, new Vector3d(), pixel);
            ragdoll.join(boxes[0], box, hip.x, hip.y, hip.z)
                    .cone(joint.middle().x(), joint.middle().y(), joint.middle().z(), -1.0, joint.cone(), joint.twist(), CorpseTuning.LEG_DAMPING)
                    .rest(joint.rest().x(), joint.rest().y(), joint.rest().z(), joint.pull());
            for (int i = 1; i < trunk; i++) ragdoll.keepApart(box, boxes[i]);
        }
        for (int[] pair : build.apart()) {
            if (boxes[trunk + pair[0]] != null && boxes[trunk + pair[1]] != null) ragdoll.keepApart(boxes[trunk + pair[0]], boxes[trunk + pair[1]]);
        }
    }

    /** Just before each tick of the {@link #ragdoll}: its legs no longer hold it up, its trunk goes over. */
    void giveWay() {
        if (build.flat() > 0.0 && !ragdoll.isAsleep()) lieDown();
        if (!stands || ++ticks > CorpseTuning.GIVE_WAY_TICKS) return;
        double size = pixel / Limb.PIXEL;
        for (int i = 0; i < measures.trunk().length; i++) {
            boxes[i].push(lean.x * size, 0.0, lean.z * size);
            // About its feet, not sliding off them.
            double tip = CorpseTuning.TIP / size;
            boxes[i].spin(lean.z * tip, 0.0, -lean.x * tip);
        }
    }

    /** On end, it goes over: onto its back mostly, else its belly. */
    private void lieDown() {
        Quaternionf turn = boxes[0].turn(1.0, new Quaternionf());
        if (Math.abs(turn.transform(new Vector3d(0.0, 0.0, 1.0)).y) < CorpseTuning.ON_END) return;
        Vector3d belly = turn.transform(new Vector3d(0.0, -1.0, 0.0));
        Vector3d over = belly.cross(0.0, onBack ? 1.0 : -1.0, 0.0).mul(build.flat() * Limb.PIXEL / pixel);
        // About the end it stands on.
        int low = 0;
        for (int i = 1; i < measures.trunk().length; i++) if (boxes[i].position(1.0, new Vector3d()).y < boxes[low].position(1.0, new Vector3d()).y) low = i;
        Vector3d foot = boxes[low].position(1.0, new Vector3d()).sub(0.0, measures.trunk()[low].half(2) * pixel, 0.0);
        for (int i = 0; i < measures.trunk().length; i++) {
            Vector3d along = over.cross(boxes[i].position(1.0, new Vector3d()).sub(foot), new Vector3d());
            boxes[i].spin(over.x, over.y, over.z);
            boxes[i].push(along.x, along.y, along.z);
        }
    }

    /** The turn of part {@code i} in the model, whose first box is straight in it. */
    Quaternionf partTurn(int i, double partial) {
        Quaternionf own = boxes[i].turn(partial, new Quaternionf()).mul(new Quaternionf(lengths[i]).conjugate());
        return CorpseRagdoll.flip(boxes[0].turn(partial, new Quaternionf()).conjugate().mul(own));
    }

    /** Between the soles of the model whose first box is where this one's is; its turn left in {@code turn}. */
    Vector3d feet(double partial, Quaternionf turn) {
        boxes[0].turn(partial, turn);
        return turn.transform(rootMiddle().negate()).add(boxes[0].position(partial, new Vector3d()));
    }

    /** A place in the model at rest, on the first box of the trunk, in the world. */
    Vector3d toWorld(double x, double y, double z, double partial) {
        Vector3d place = CorpseRagdoll.own(x, y, z, pixel).sub(rootMiddle());
        return boxes[0].turn(partial, new Quaternionf()).transform(place).add(boxes[0].position(partial, new Vector3d()));
    }

    private Vector3d rootMiddle() {
        LeggedMeasures.Piece root = measures.trunk()[0];
        return CorpseRagdoll.own(root.pivot()[0] + root.middle(0), root.pivot()[1] + root.middle(1), root.pivot()[2] + root.middle(2), pixel);
    }

    /** How high the lowest corner of the trunk's first box is. */
    double lowest(double partial) {
        LeggedMeasures.Piece root = measures.trunk()[0];
        Quaternionf turn = boxes[0].turn(partial, new Quaternionf());
        double drop = 0.0;
        for (int axis = 0; axis < 3; axis++) drop += Math.abs(turn.transform(new Vector3d().setComponent(axis, root.half(axis))).y);
        return boxes[0].position(partial, new Vector3d()).y - drop * pixel;
    }
}
