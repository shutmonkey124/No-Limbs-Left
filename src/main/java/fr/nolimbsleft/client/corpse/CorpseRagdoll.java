package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.ragdoll.BodyJoints;
import fr.nolimbsleft.ragdoll.Joint;
import fr.nolimbsleft.ragdoll.Ragdoll;
import fr.nolimbsleft.ragdoll.RagdollTuning;
import fr.nolimbsleft.ragdoll.RigidBox;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A headless body as a {@link Ragdoll}: a pelvis and an upper torso, and each limb it still has in two boxes. It takes over a
 * body from a {@link Stance}, as it was drawn, with the speed it had; then its legs give way. Knows nothing of the game:
 * {@link Corpse} gives it one and reads the other.
 */
final class CorpseRagdoll {

    /** Where the model's soles are (model pixels, y down). */
    private static final double SOLES = 24.016;

    /**
     * How a body stands: where its model is ({@code feet}, between its soles, and {@code turn}, up being +y, its right +x and its
     * back +z), and how each part is turned and placed in it, as a model says it (the limbs, then the torso last).
     */
    record Stance(Vector3d feet, Quaterniond turn, float[][] turns, float[][] pivots) {

        /** The same, {@code blocks} higher. */
        Stance raised(double blocks) {
            return new Stance(new Vector3d(feet).add(0.0, blocks, 0.0), turn, turns, pivots);
        }
    }

    final Ragdoll ragdoll;
    final RigidBox pelvis;
    final RigidBox chest;
    /** By {@link Limb#LIMBS}, null for a limb it has lost; {@link #lower} is null too for one of iron, all in {@link #upper}. */
    final RigidBox[] upper = new RigidBox[Limb.LIMBS.size()];
    final RigidBox[] lower = new RigidBox[Limb.LIMBS.size()];
    /** Each limb's turn and place at the start, as if the torso were straight in the model. */
    final Quaternionf[] startTurns = new Quaternionf[Limb.LIMBS.size()];
    final float[][] startPivots = new float[Limb.LIMBS.size()][3];

    private final BodyMeasures measures;
    /** Blocks a model pixel is. */
    private final double pixel;
    private final Vector3d pelvisMiddle;
    private final Vector3d chestMiddle;
    private final boolean stands;
    /** Of iron: its trunk is one box ({@link #pelvis} and {@link #chest} the same), and so is each limb. */
    private final boolean stiff;
    private int ticks;
    // How its legs give way, each its own.
    private final double[] buckle = new double[2];
    private final Vector3d lean = new Vector3d();
    private final double slump;
    private final double swing;

    /**
     * {@code before}: how it stood {@code ago} ticks earlier, null if that is not known; {@code gaps}: how far the torso, then
     * each limb, stays from the ground (model pixels); {@code pushedBack}: someone holds it from the front; {@code stiff}: of iron,
     * {@code density} times as heavy as flesh.
     */
    CorpseRagdoll(BodyMeasures measures, double pixel, Stance now, Stance before, double ago, Predicate<Limb> has, double[] gaps,
                  boolean pushedBack, boolean stiff, double density, long seed) {
        this.stiff = stiff;
        this.measures = measures;
        this.pixel = pixel;
        this.ragdoll = new Ragdoll(pixel / Limb.PIXEL);
        float[] t = measures.torso();
        float waist = measures.waist();
        double bottom = stiff ? hips() : t[4];
        pelvisMiddle = middle(t, stiff ? t[1] : waist, bottom);
        chestMiddle = stiff ? pelvisMiddle : middle(t, t[1], waist);
        pelvis = box(t, stiff ? t[1] : waist, bottom, gaps[0], density * (stiff ? RagdollTuning.PELVIS_MASS + RagdollTuning.CHEST_MASS : RagdollTuning.PELVIS_MASS));
        chest = stiff ? pelvis : box(t, t[1], waist, gaps[0], density * RagdollTuning.CHEST_MASS);
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            if (!has.test(limb)) continue;
            float[] box = measures.limbs()[i];
            float joint = measures.joints()[i];
            if (stiff) {
                upper[i] = box(box, box[1], box[4], gaps[1 + i], density * (limb.isArm() ? RagdollTuning.UPPER_ARM_MASS + RagdollTuning.FOREARM_MASS
                        : RagdollTuning.THIGH_MASS + RagdollTuning.SHIN_MASS));
                continue;
            }
            upper[i] = box(box, box[1], joint, gaps[1 + i], density * (limb.isArm() ? RagdollTuning.UPPER_ARM_MASS : RagdollTuning.THIGH_MASS));
            lower[i] = box(box, joint, box[4], gaps[1 + i], density * (limb.isArm() ? RagdollTuning.FOREARM_MASS : RagdollTuning.SHIN_MASS));
        }
        if (stiff) {
            place(now);
            double lift = liftOff(now, gaps);
            now = now.raised(lift);
            if (before != null) before = before.raised(lift);
        }
        start(ragdoll, now, before, ago, this::place);
        join(now);

        // Seeds close to each other would start alike.
        Random random = new Random(seed * 0x9E3779B97F4A7C15L);
        Vector3d up = pelvis.turn(1.0, new Quaternionf()).transform(new Vector3d(0.0, 1.0, 0.0));
        stands = up.y > CorpseTuning.STANDING;
        boolean forwards = stiff || !pushedBack && random.nextFloat() < CorpseTuning.FACE_DOWN_CHANCE;
        double way = (random.nextDouble() * 2.0 - 1.0) * CorpseTuning.LEAN_ASIDE + (forwards ? Math.PI : 0.0);
        double strength = (stiff ? CorpseTuning.TOPPLE : CorpseTuning.LEAN) * (0.6 + 0.8 * random.nextDouble());
        pelvis.turn(1.0, new Quaternionf()).transform(lean.set(Math.sin(way), 0.0, Math.cos(way)).mul(strength));
        lean.y = 0.0;
        slump = (forwards ? -1.0 : 0.35) * CorpseTuning.SLUMP;
        swing = (random.nextDouble() * 2.0 - 1.0) * CorpseTuning.TURN_ASIDE;
        for (int side = 0; side < 2; side++) buckle[side] = CorpseTuning.BUCKLE * (0.2 + 1.2 * random.nextDouble());
    }

    /**
     * How far to raise a body of iron for its soles, leaning, to clear the ground it stands on by the gap it keeps: found in it, its
     * weight in one piece would hop as it comes out. No more than is not seen.
     */
    private double liftOff(Stance now, double[] gaps) {
        double lift = 0.0;
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) {
            int i = leg.ordinal();
            if (upper[i] == null) continue;
            float[] box = measures.limbs()[i];
            Quaternionf turn = upper[i].turn(1.0, new Quaternionf());
            double reach = 0.0;
            for (int axis = 0; axis < 3; axis++) {
                Vector3d half = new Vector3d().setComponent(axis, (box[axis + 3] - box[axis]) / 2.0 * pixel);
                reach += Math.abs(turn.transform(half).y);
            }
            lift = Math.max(lift, now.feet.y + gaps[1 + i] * pixel - (upper[i].position(1.0, new Vector3d()).y - reach));
        }
        return Math.min(lift, CorpseTuning.MOST_LIFT);
    }

    /** The lowest a leg's box begins: a trunk of iron, waist and all, comes down to there. */
    private double hips() {
        double lowest = measures.torso()[4];
        for (Limb leg : new Limb[] {Limb.RIGHT_LEG, Limb.LEFT_LEG}) lowest = Math.max(lowest, measures.pivots()[leg.ordinal()][1] + measures.limbs()[leg.ordinal()][1]);
        return lowest;
    }

    /** Has {@code place} put the boxes of {@code ragdoll} as {@code now} has them, going as fast as from {@code before}, {@code ago} ticks earlier (null: still). */
    static void start(Ragdoll ragdoll, Stance now, Stance before, double ago, Consumer<Stance> place) {
        if (before == null || ago <= 0.0) {
            place.accept(now);
            return;
        }
        // Where everything was, to know how fast it goes.
        place.accept(before);
        Vector3d[] places = new Vector3d[ragdoll.boxes().size()];
        Quaternionf[] turns = new Quaternionf[places.length];
        for (int i = 0; i < places.length; i++) {
            places[i] = ragdoll.boxes().get(i).position(1.0, new Vector3d());
            turns[i] = ragdoll.boxes().get(i).turn(1.0, new Quaternionf());
        }
        place.accept(now);
        for (int i = 0; i < places.length; i++) carryOn(ragdoll.boxes().get(i), places[i], turns[i], ago);
    }

    private static Vector3d middle(float[] box, double top, double bottom) {
        return new Vector3d((box[0] + box[3]) / 2.0, (top + bottom) / 2.0, (box[2] + box[5]) / 2.0);
    }

    /** A box as wide and deep as {@code box}, from {@code top} down to {@code bottom}. */
    private RigidBox box(float[] box, double top, double bottom, double gap, double mass) {
        return ragdoll.box((box[3] - box[0]) / 2.0 * pixel, (bottom - top) / 2.0 * pixel, (box[5] - box[2]) / 2.0 * pixel, gap * pixel, mass);
    }

    /** A turn in the model's space as one in the body's, and back: x and y point the other way. */
    static Quaternionf flip(Quaternionf turn) {
        return turn.set(-turn.x, -turn.y, turn.z, turn.w);
    }

    /** A place in the model as one from between the soles, in the body's axes (blocks). */
    static Vector3d own(double x, double y, double z, double pixel) {
        return new Vector3d(-x * pixel, (SOLES - y) * pixel, z * pixel);
    }

    private Vector3d own(double x, double y, double z) {
        return own(x, y, z, pixel);
    }

    private static Quaternionf turn(float[] turn) {
        return new Quaternionf().rotationZYX(turn[2], turn[1], turn[0]);
    }

    /** Every box where {@code stance} has it, still. */
    private void place(Stance stance) {
        int torso = stance.turns.length - 1;
        float[] pivot = measures.torsoPivot();
        put(pelvis, stance, torso, new Vector3d(pelvisMiddle).sub(pivot[0], pivot[1], pivot[2]));
        put(chest, stance, torso, new Vector3d(chestMiddle).sub(pivot[0], pivot[1], pivot[2]));
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            if (upper[i] == null) continue;
            float[] box = measures.limbs()[i];
            put(upper[i], stance, i, middle(box, box[1], stiff ? box[4] : measures.joints()[i]));
            if (lower[i] == null) continue;
            put(lower[i], stance, i, middle(box, measures.joints()[i], box[4]));
        }
    }

    /** {@code middle}: in the part's own space. */
    private void put(RigidBox box, Stance stance, int part, Vector3d middle) {
        Vector3d at = world(stance, part, middle);
        box.place(at.x, at.y, at.z, worldTurn(stance, part));
    }

    /** How a part of the model is turned in the world, in the body's axes. */
    static Quaterniond worldTurn(Stance stance, int part) {
        return new Quaterniond(stance.turn).mul(new Quaterniond(flip(turn(stance.turns[part]))));
    }

    /** A place in the space of a part of the model, whose pixels are {@code pixel} blocks, in the world. */
    static Vector3d world(Stance stance, int part, Vector3d place, double pixel) {
        turn(stance.turns[part]).transform(place);
        float[] pivot = stance.pivots[part];
        return stance.turn.transform(own(place.x + pivot[0], place.y + pivot[1], place.z + pivot[2], pixel)).add(stance.feet);
    }

    private Vector3d world(Stance stance, int part, Vector3d place) {
        return world(stance, part, place, pixel);
    }

    /** {@code box}, there {@code ago} ticks before, goes on as fast; a jump from one place to another is no speed. */
    private static void carryOn(RigidBox box, Vector3d place, Quaternionf turn, double ago) {
        Vector3d way = box.position(1.0, new Vector3d()).sub(place).div(ago);
        if (!(way.length() < CorpseTuning.MOST_SPEED)) return;
        box.push(way.x, way.y, way.z);
        Quaternionf turned = box.turn(1.0, new Quaternionf()).mul(turn.conjugate());
        double angle = 2.0 * Math.atan2(Math.sqrt(turned.x * turned.x + turned.y * turned.y + turned.z * turned.z), Math.abs(turned.w));
        if (angle < 1.0E-5) return;
        Vector3d axis = new Vector3d(turned.x, turned.y, turned.z).normalize().mul((turned.w < 0.0F ? -1.0 : 1.0) * Math.min(CorpseTuning.MOST_SPIN, angle / ago));
        box.spin(axis.x, axis.y, axis.z);
    }

    private void join(Stance now) {
        int torso = now.turns.length - 1;
        float[] box = measures.torso();
        float[] pivot = measures.torsoPivot();
        Vector3d waist = world(now, torso, new Vector3d((box[0] + box[3]) / 2.0 - pivot[0], measures.waist() - pivot[1], (box[2] + box[5]) / 2.0 - pivot[2]));
        if (!stiff) BodyJoints.waist(ragdoll, pelvis, chest, waist.x, waist.y, waist.z);
        Quaternionf straight = turn(now.turns[torso]).conjugate();
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            // Where it hangs in a model whose torso is at rest.
            Vector3f at = straight.transform(new Vector3f(now.pivots[i]).sub(new Vector3f(now.pivots[torso]))).add(new Vector3f(pivot));
            startPivots[i] = new float[] {at.x, at.y, at.z};
            startTurns[i] = new Quaternionf(straight).mul(turn(now.turns[i]));
            if (upper[i] != null) join(now, limb);
        }
        if (stiff) return;
        for (int right = 0; right < 4; right += 2) {
            if (upper[right] == null || upper[right + 1] == null) continue;
            if (right > 0) ragdoll.keepApart(upper[right], upper[right + 1]);
            ragdoll.keepApart(lower[right], lower[right + 1]);
            ragdoll.keepApart(upper[right], lower[right + 1]);
            ragdoll.keepApart(lower[right], upper[right + 1]);
        }
        for (int arm = 0; arm < 2; arm++) {
            for (int leg = 2; leg < 4; leg++) if (lower[arm] != null && upper[leg] != null) ragdoll.keepApart(lower[arm], upper[leg]);
        }
    }

    private void join(Stance now, Limb limb) {
        int i = limb.ordinal();
        Vector3d top = world(now, i, new Vector3d());
        Vector3d bend = world(now, i, new Vector3d(0.0, measures.joints()[i], 0.0));
        RigidBox trunk = limb.isArm() ? chest : pelvis;
        Vector3d middle = limb.isArm() ? chestMiddle : pelvisMiddle;
        float[] rest = measures.pivots()[i];
        if (stiff) {
            BodyJoints.rivet(ragdoll, trunk, upper[i], top.x, top.y, top.z)
                    .moveAnchor(-(rest[0] - middle.x) * pixel, -(rest[1] - middle.y) * pixel, (rest[2] - middle.z) * pixel, CorpseTuning.SETTLE_TICKS);
            return;
        }
        Joint joint = limb.isArm() ? BodyJoints.shoulder(ragdoll, trunk, upper[i], limb.isRight(), top.x, top.y, top.z)
                : BodyJoints.hip(ragdoll, trunk, upper[i], limb.isRight(), top.x, top.y, top.z);
        if (limb.isArm()) BodyJoints.elbow(ragdoll, upper[i], lower[i], bend.x, bend.y, bend.z);
        else BodyJoints.knee(ragdoll, upper[i], lower[i], bend.x, bend.y, bend.z);
        joint.moveAnchor(-(rest[0] - middle.x) * pixel, -(rest[1] - middle.y) * pixel, (rest[2] - middle.z) * pixel, CorpseTuning.SETTLE_TICKS);
        ragdoll.keepApart(lower[i], chest);
        ragdoll.keepApart(lower[i], pelvis);
        ragdoll.keepApart(upper[i], limb.isArm() ? pelvis : chest);
    }

    /** Just before each tick of the {@link #ragdoll}: nothing holds the body up any more, one knee goes before the other, the trunk follows. */
    void giveWay() {
        if (!stands || ++ticks > (stiff ? CorpseTuning.TOPPLE_TICKS : CorpseTuning.GIVE_WAY_TICKS)) return;
        Vector3d side = pelvis.turn(1.0, new Quaternionf()).transform(new Vector3d(1.0, 0.0, 0.0));
        if (stiff) {
            // As if it were hinged at its soles: its top goes first.
            chest.push(lean.x, 0.0, lean.z);
            double turn = lean.length() / (SOLES - chestMiddle.y) / pixel;
            Vector3d axis = new Vector3d(0.0, 1.0, 0.0).cross(lean).normalize().mul(turn);
            chest.spin(axis.x, 0.0, axis.z);
            return;
        }
        for (int i = 0; i < 2; i++) {
            int leg = Limb.RIGHT_LEG.ordinal() + i;
            if (upper[leg] == null) continue;
            upper[leg].spin(side.x * buckle[i], side.y * buckle[i], side.z * buckle[i]);
            lower[leg].spin(-side.x * buckle[i], -side.y * buckle[i], -side.z * buckle[i]);
        }
        double size = pixel / Limb.PIXEL;
        chest.push(lean.x * size, 0.0, lean.z * size);
        pelvis.push(lean.x * 0.5 * size, 0.0, lean.z * 0.5 * size);
        chest.spin(side.x * slump, side.y * slump + swing, side.z * slump);
    }

    /** Between the soles of the model whose pelvis is where this one's is, {@code partial} of the way through the last tick; its turn left in {@code turn}. */
    Vector3d feet(double partial, Quaternionf turn) {
        pelvis.turn(partial, turn);
        return turn.transform(own(pelvisMiddle.x, pelvisMiddle.y, pelvisMiddle.z).negate()).add(pelvis.position(partial, new Vector3d()));
    }

    /** A place in the model, at rest, in the world: with the upper torso if it is above the waist, with the pelvis otherwise. */
    Vector3d toWorld(double x, double y, double z, double partial) {
        boolean above = y < measures.waist();
        Vector3d from = above ? chestMiddle : pelvisMiddle;
        RigidBox box = above ? chest : pelvis;
        Vector3d place = own(x, y, z).sub(own(from.x, from.y, from.z));
        return box.turn(partial, new Quaternionf()).transform(place).add(box.position(partial, new Vector3d()));
    }
}
