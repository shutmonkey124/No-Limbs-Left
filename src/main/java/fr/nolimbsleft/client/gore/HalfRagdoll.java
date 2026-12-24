package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.ragdoll.BodyJoints;
import fr.nolimbsleft.ragdoll.Ragdoll;
import fr.nolimbsleft.ragdoll.RagdollTuning;
import fr.nolimbsleft.ragdoll.RigidBox;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * One half of a body split in half, as a {@link Ragdoll}: half a head, half a chest and half a pelvis, the arm and
 * the leg of that side in two boxes each. It takes over from the split's own animation ({@link Stance}): from where it was drawn,
 * as fast as it went. Gives back where all of it is ({@link #frames}) for {@link HalfMesh} to draw: the head and torso bend
 * smoothly along the boxes, and what they were bent otherwise at the start straightens out in a few ticks, so that nothing jumps.
 * Knows nothing of the game.
 */
final class HalfRagdoll {

    /** The two limbs of a half, where they are in the arrays below. */
    static final int ARM = 0;
    static final int LEG = 1;

    /** Where the model's soles are (model pixels, y down): the living entity renderer's 1.501 blocks. */
    static final double SOLES = 24.016;
    /** The blocks a pixel of a player's model is. */
    private static final double PLAYER_PIXEL = 0.9375 / 16.0;
    /** The head and torso are followed at heights this far apart (pixels): the slices they are cut into. */
    private static final float STEP = 0.5F;

    /**
     * Where the body's model is in the world: the middle of its soles, its turn (up being +y, its right +x and its back +z), and
     * the blocks one of its pixels is.
     */
    record Space(Vector3d feet, Quaterniond turn, double pixel) {

        Vector3d toWorld(double x, double y, double z) {
            return turn.transform(new Vector3d(-x * pixel, (SOLES - y) * pixel, z * pixel)).add(feet);
        }

        /** A turn in the model as one in the world. */
        private Quaterniond toWorld(Quaternionf turn) {
            return new Quaterniond(this.turn).mul(new Quaterniond(-turn.x, -turn.y, turn.z, turn.w));
        }

        private Vector3f toModel(Vector3d world) {
            Vector3d own = turn.transformInverse(new Vector3d(world).sub(feet)).div(pixel);
            return new Vector3f((float) -own.x, (float) (SOLES - own.y), (float) own.z);
        }

        private Quaternionf toModel(Quaternionf world) {
            Quaterniond own = new Quaterniond(turn).conjugate().mul(new Quaterniond(world));
            return new Quaternionf((float) -own.x, (float) -own.y, (float) own.z, (float) own.w);
        }
    }

    /** How the half is bent: where the point of its middle line at height {@code y} of the straight body is, and how it is turned there. */
    @FunctionalInterface
    interface Line {
        void at(float y, Vector3f place, Quaternionf turn);
    }

    /** Where a limb hangs from and how it is turned (model pixels). */
    record Hang(Vector3f place, Quaternionf turn) {}

    /** How the half was drawn at a moment; {@code limbs}: its arm then its leg, null for one it has lost. */
    record Stance(Space space, Line line, Hang[] limbs) {}

    /**
     * How big the half is, in the model straight and at rest (pixels, y down): its side (1: the body's left, -1: its right); out from
     * the middle, how wide the head and the torso are, and how deep; the heights of the top of the head, the neck, the waist and the
     * crotch; the box of its arm then its leg, in the limb's own space (x0, y0, z0, x1, y1, z1), and how far down each bends.
     */
    record Measures(float side, float headWidth, float headDepth, float torsoWidth, float torsoDepth, float top, float neck, float waist, float crotch,
                    float[][] limbs, float[] joints) {}

    /** What the straight half is turned and moved by, at each {@link #STEP} of its height, from {@code from} down. */
    static final class Column {
        private final float from;
        private final Matrix4f[] at;

        private Column(float from, int count) {
            this.from = from;
            this.at = new Matrix4f[count];
            for (int i = 0; i < count; i++) at[i] = new Matrix4f();
        }

        /** The point {@code x, y, z} of the straight body, held as what is at height {@code along} is, into {@code dest}. */
        Vector3f place(float along, float x, float y, float z, Vector3f dest) {
            float i = Math.max(0.0F, Math.min(at.length - 1.0F, (along - from) / STEP));
            int below = Math.min(at.length - 2, (int) i);
            float t = i - below;
            Matrix4f a = at[below];
            if (t < 1.0E-3F) return a.transformPosition(x, y, z, dest);
            Matrix4f b = at[below + 1];
            if (t > 0.999F) return b.transformPosition(x, y, z, dest);
            float s = 1.0F - t;
            return dest.set(
                    s * (a.m00() * x + a.m10() * y + a.m20() * z + a.m30()) + t * (b.m00() * x + b.m10() * y + b.m20() * z + b.m30()),
                    s * (a.m01() * x + a.m11() * y + a.m21() * z + a.m31()) + t * (b.m01() * x + b.m11() * y + b.m21() * z + b.m31()),
                    s * (a.m02() * x + a.m12() * y + a.m22() * z + a.m32()) + t * (b.m02() * x + b.m12() * y + b.m22() * z + b.m32()));
        }

        /** The direction {@code x, y, z} of the straight body at height {@code along}, into {@code dest}. */
        Vector3f turned(float along, float x, float y, float z, Vector3f dest) {
            int i = Math.max(0, Math.min(at.length - 1, Math.round((along - from) / STEP)));
            return at[i].transformDirection(x, y, z, dest);
        }
    }

    /** Where all of the half is at one moment, in its model's space. */
    static final class Frames {
        final Column head;
        final Column torso;
        /** By {@link #ARM} and {@link #LEG}: from the limb's own space to the model's, and its elbow's or knee's bend (about x, a {@code Fold}'s). */
        final Matrix4f[] limbs = {new Matrix4f(), new Matrix4f()};
        final float[] bends = new float[2];
        private final float neck;

        private Frames(Column head, Column torso, float neck) {
            this.head = head;
            this.torso = torso;
            this.neck = neck;
        }

        /** What holds the height {@code y}: the head or the torso. */
        Column at(float y) {
            return y < neck ? head : torso;
        }
    }

    final Ragdoll ragdoll;
    private final Space space;
    private final Measures measures;
    private final RigidBox pelvis;
    private final RigidBox chest;
    private final RigidBox head;
    private final RigidBox[] upper = new RigidBox[2];
    private final RigidBox[] lower = new RigidBox[2];
    /** The middle line's distance from the body's middle (pixels, with its side). */
    private final float middle;
    private final Vector3f headMiddle;
    private final Vector3f chestMiddle;
    private final Vector3f pelvisMiddle;
    private final Frames frames;
    /** How the head and torso were bent at the start, from how the boxes alone would have them. */
    private final Quaternionf[][] startTurns = new Quaternionf[2][];
    private final Vector3f[][] startPlaces = new Vector3f[2][];
    private int age;

    /** {@code before}: how it was {@code ago} ticks earlier. */
    HalfRagdoll(Measures measures, Stance now, Stance before, double ago) {
        this.space = now.space;
        this.measures = measures;
        this.ragdoll = new Ragdoll(space.pixel / PLAYER_PIXEL);
        this.middle = middle(measures);
        this.headMiddle = new Vector3f(measures.side * measures.headWidth / 2.0F, (measures.top + measures.neck) / 2.0F, 0.0F);
        this.chestMiddle = new Vector3f(middle, (measures.neck + measures.waist) / 2.0F, 0.0F);
        this.pelvisMiddle = new Vector3f(middle, (measures.waist + measures.crotch) / 2.0F, 0.0F);
        pelvis = box(measures.torsoWidth, measures.crotch - measures.waist, measures.torsoDepth, HalfTuning.TORSO_GAP, RagdollTuning.PELVIS_MASS / 2.0);
        chest = box(measures.torsoWidth, measures.waist - measures.neck, measures.torsoDepth, HalfTuning.TORSO_GAP, RagdollTuning.CHEST_MASS / 2.0);
        head = box(measures.headWidth, measures.neck - measures.top, measures.headDepth, HalfTuning.HEAD_GAP, RagdollTuning.HEAD_MASS / 2.0);
        for (int limb = 0; limb < 2; limb++) {
            if (now.limbs[limb] == null) continue;
            float[] b = measures.limbs[limb];
            float joint = measures.joints[limb];
            double gap = limb == ARM ? HalfTuning.ARM_GAP : HalfTuning.LEG_GAP;
            upper[limb] = box(b[3] - b[0], joint - b[1], b[5] - b[2], gap, limb == ARM ? RagdollTuning.UPPER_ARM_MASS : RagdollTuning.THIGH_MASS);
            lower[limb] = box(b[3] - b[0], b[4] - joint, b[5] - b[2], gap, limb == ARM ? RagdollTuning.FOREARM_MASS : RagdollTuning.SHIN_MASS);
        }

        int count = ragdoll.boxes().size();
        Vector3d[] places = new Vector3d[count];
        Quaternionf[] turns = new Quaternionf[count];
        place(before);
        for (int i = 0; i < count; i++) {
            places[i] = ragdoll.boxes().get(i).position(1.0, new Vector3d());
            turns[i] = ragdoll.boxes().get(i).turn(1.0, new Quaternionf());
        }
        Vector3f[] joints = place(now);
        for (int i = 0; i < count; i++) carryOn(ragdoll.boxes().get(i), places[i], turns[i], ago);
        join(now, joints);

        frames = new Frames(new Column(measures.top, steps(measures.top, measures.neck)), new Column(measures.neck, steps(measures.neck, measures.crotch)),
                measures.neck);
        straighten(now.line);
    }

    /** How far out from the body's middle the {@link Line} of the half of {@code measures} runs (pixels, with its side). */
    static float middle(Measures measures) {
        return measures.side * measures.torsoWidth / 2.0F;
    }

    private static int steps(float from, float to) {
        return Math.max(1, Math.round((to - from) / STEP)) + 1;
    }

    private RigidBox box(double width, double height, double depth, double gap, double mass) {
        double p = space.pixel;
        return ragdoll.box(width * p / 2.0, height * p / 2.0, depth * p / 2.0, gap * p, mass);
    }

    /** Every box where {@code stance} has it, still; returns where the waist and the neck are (in its model). */
    private Vector3f[] place(Stance stance) {
        Quaternionf turn = new Quaternionf();
        Vector3f at = new Vector3f();
        stance.line.at(pelvisMiddle.y, at, turn);
        put(stance.space, pelvis, at, turn);
        // The others on it, as they are turned there: end to end.
        Vector3f waist = turn.transform(new Vector3f(0.0F, measures.waist - pelvisMiddle.y, 0.0F)).add(at);
        stance.line.at(chestMiddle.y, at, turn);
        put(stance.space, chest, turn.transform(new Vector3f(0.0F, chestMiddle.y - measures.waist, 0.0F)).add(waist), turn);
        Vector3f neck = turn.transform(new Vector3f(0.0F, measures.neck - measures.waist, 0.0F)).add(waist);
        stance.line.at(headMiddle.y, at, turn);
        put(stance.space, head, turn.transform(new Vector3f(headMiddle.x - middle, headMiddle.y - measures.neck, 0.0F)).add(neck), turn);
        for (int limb = 0; limb < 2; limb++) {
            if (upper[limb] == null) continue;
            Hang hang = stance.limbs[limb];
            put(stance.space, upper[limb], hang.turn.transform(limbMiddle(limb, true)).add(hang.place), hang.turn);
            put(stance.space, lower[limb], hang.turn.transform(limbMiddle(limb, false)).add(hang.place), hang.turn);
        }
        return new Vector3f[] {waist, neck};
    }

    private static void put(Space space, RigidBox box, Vector3f at, Quaternionf turn) {
        Vector3d world = space.toWorld(at.x, at.y, at.z);
        box.place(world.x, world.y, world.z, space.toWorld(turn));
    }

    private Vector3f limbMiddle(int limb, boolean isUpper) {
        float[] b = measures.limbs[limb];
        float joint = measures.joints[limb];
        return new Vector3f((b[0] + b[3]) / 2.0F, (isUpper ? b[1] + joint : joint + b[4]) / 2.0F, (b[2] + b[5]) / 2.0F);
    }

    /** {@code box}, there {@code ago} ticks before, goes on as fast. */
    private static void carryOn(RigidBox box, Vector3d place, Quaternionf turn, double ago) {
        Vector3d way = box.position(1.0, new Vector3d()).sub(place).div(ago);
        double speed = way.length();
        if (!(speed < Double.MAX_VALUE)) return;
        if (speed > HalfTuning.MOST_SPEED) way.mul(HalfTuning.MOST_SPEED / speed);
        box.push(way.x, way.y, way.z);
        Quaternionf turned = box.turn(1.0, new Quaternionf()).mul(turn.conjugate());
        double angle = 2.0 * Math.atan2(Math.sqrt(turned.x * turned.x + turned.y * turned.y + turned.z * turned.z), Math.abs(turned.w));
        if (!(angle > 1.0E-5)) return;
        Vector3d axis = new Vector3d(turned.x, turned.y, turned.z).normalize().mul((turned.w < 0.0F ? -1.0 : 1.0) * Math.min(HalfTuning.MOST_SPIN, angle / ago));
        box.spin(axis.x, axis.y, axis.z);
    }

    private void join(Stance now, Vector3f[] joints) {
        boolean right = measures.side < 0.0F;
        Vector3d waist = space.toWorld(joints[0].x, joints[0].y, joints[0].z);
        // Half a trunk is stiffer than a whole one: the ribs and the spine on one side only bend it over its cut.
        BodyJoints.waist(ragdoll, pelvis, chest, waist.x, waist.y, waist.z)
                .cone(0.0, 1.0, -HalfTuning.WAIST_FORWARD, 1.0, HalfTuning.WAIST_CONE, HalfTuning.WAIST_TWIST, HalfTuning.TRUNK_DAMPING);
        Vector3d neck = space.toWorld(joints[1].x, joints[1].y, joints[1].z);
        BodyJoints.neck(ragdoll, chest, head, neck.x, neck.y, neck.z)
                .cone(0.0, 1.0, -HalfTuning.NECK_FORWARD, 1.0, HalfTuning.NECK_CONE, HalfTuning.NECK_TWIST, HalfTuning.TRUNK_DAMPING);
        for (int limb = 0; limb < 2; limb++) {
            if (upper[limb] == null) continue;
            Hang hang = now.limbs[limb];
            Vector3d top = space.toWorld(hang.place.x, hang.place.y, hang.place.z);
            float[] b = measures.limbs[limb];
            Vector3f bend = hang.turn.transform(new Vector3f((b[0] + b[3]) / 2.0F, measures.joints[limb], (b[2] + b[5]) / 2.0F)).add(hang.place);
            Vector3d at = space.toWorld(bend.x, bend.y, bend.z);
            if (limb == ARM) {
                BodyJoints.shoulder(ragdoll, chest, upper[limb], right, top.x, top.y, top.z);
                BodyJoints.elbow(ragdoll, upper[limb], lower[limb], at.x, at.y, at.z);
            } else {
                BodyJoints.hip(ragdoll, pelvis, upper[limb], right, top.x, top.y, top.z);
                BodyJoints.knee(ragdoll, upper[limb], lower[limb], at.x, at.y, at.z);
            }
            ragdoll.keepApart(lower[limb], chest);
            ragdoll.keepApart(lower[limb], pelvis);
            ragdoll.keepApart(lower[limb], head);
            ragdoll.keepApart(upper[limb], limb == ARM ? pelvis : chest);
            ragdoll.keepApart(upper[limb], head);
        }
        if (upper[ARM] != null && upper[LEG] != null) {
            ragdoll.keepApart(lower[ARM], upper[LEG]);
            ragdoll.keepApart(lower[ARM], lower[LEG]);
        }
    }

    // --- Its life ---

    /**
     * Just before each tick of the {@link #ragdoll}: at first, the pull that tore the body apart throws the half over, outwards,
     * about its foot; its arm trails behind.
     */
    void topple() {
        if (age >= HalfTuning.TOPPLE_TICKS) return;
        Vector3d axis = space.turn.transform(new Vector3d(0.0, 0.0, measures.side * HalfTuning.TOPPLE));
        Vector3d foot = space.toWorld(measures.side * measures.torsoWidth, SOLES, 0.0);
        Vector3d way = new Vector3d();
        for (RigidBox box : ragdoll.boxes()) {
            if (box == upper[ARM] || box == lower[ARM]) continue;
            axis.cross(box.position(1.0, way).sub(foot), way);
            box.push(way.x, way.y, way.z);
            box.spin(axis.x, axis.y, axis.z);
        }
    }

    /** To be called after each tick of the {@link #ragdoll}. */
    void ticked() {
        if (age <= HalfTuning.STRAIGHTEN_TICKS) age++;
    }

    /** Whether it lies as it did a tick ago: asleep, and all straightened out. */
    boolean isStill() {
        return ragdoll.isAsleep() && age > HalfTuning.STRAIGHTEN_TICKS;
    }

    /** Whether its trunk or its arm lies on something: not its foot only. */
    boolean isDown() {
        return pelvis.isHeld() || chest.isHeld() || head.isHeld() || upper[ARM] != null && (upper[ARM].isHeld() || lower[ARM].isHeld());
    }

    /** How many times a player's size it is. */
    double size() {
        return space.pixel / PLAYER_PIXEL;
    }

    /** The middle of its chest (world). */
    Vector3d center(double partial) {
        return chest.position(partial, new Vector3d());
    }

    // --- What is drawn ---

    /** Where all of it is, {@code partial} of the way through the last tick: always the same object, to be read before the next call. */
    Frames frames(float partial) {
        frames(partial, 1.0F - smooth(Math.max(0.0F, age - 1.0F + partial) / HalfTuning.STRAIGHTEN_TICKS));
        return frames;
    }

    /** Notes how {@code line} is bent otherwise than along the boxes. */
    private void straighten(Line line) {
        frames(1.0, 0.0F);
        Vector3f place = new Vector3f();
        Quaternionf turn = new Quaternionf();
        Column[] columns = {frames.head, frames.torso};
        for (int c = 0; c < 2; c++) {
            Column column = columns[c];
            startTurns[c] = new Quaternionf[column.at.length];
            startPlaces[c] = new Vector3f[column.at.length];
            for (int i = 0; i < column.at.length; i++) {
                float y = column.from + i * STEP;
                line.at(y, place, turn);
                Quaternionf own = column.at[i].getNormalizedRotation(new Quaternionf());
                Vector3f from = column.at[i].transformPosition(new Vector3f(middle, y, 0.0F));
                startTurns[c][i] = own.conjugate(new Quaternionf()).mul(turn);
                startPlaces[c][i] = own.transformInverse(new Vector3f(place).sub(from));
            }
        }
    }

    /** {@code bentStill}: how much of the bend it had at the start is left (1 to 0). */
    private void frames(double partial, float bentStill) {
        Matrix4f onPelvis = placed(pelvis, pelvisMiddle, partial);
        Matrix4f onChest = placed(chest, chestMiddle, partial);
        Matrix4f onHead = placed(head, headMiddle, partial);
        Quaternionf pelvisTurn = onPelvis.getNormalizedRotation(new Quaternionf());
        Quaternionf chestTurn = onChest.getNormalizedRotation(new Quaternionf());
        Quaternionf headTurn = onHead.getNormalizedRotation(new Quaternionf());
        Quaternionf turn = new Quaternionf();
        Vector3f place = new Vector3f();
        Vector3f other = new Vector3f();
        for (int i = 0; i < frames.head.at.length; i++) {
            float y = frames.head.from + i * STEP;
            set(0, i, y, onHead.transformPosition(place.set(middle, y, 0.0F)), turn.set(headTurn), bentStill);
        }
        for (int i = 0; i < frames.torso.at.length; i++) {
            float y = frames.torso.from + i * STEP;
            float up = smooth(0.5F + (measures.waist - y) / HalfTuning.WAIST_OVER);
            pelvisTurn.slerp(chestTurn, up, turn);
            // The top of the torso goes part of the way with the head: they gape less where the neck bends.
            turn.slerp(headTurn, HalfTuning.NECK_SHARE * smooth(1.0F - (y - measures.neck) / HalfTuning.NECK_OVER));
            onPelvis.transformPosition(place.set(middle, y, 0.0F));
            onChest.transformPosition(other.set(middle, y, 0.0F));
            set(1, i, y, place.lerp(other, up), turn, bentStill);
        }
        for (int limb = 0; limb < 2; limb++) {
            if (upper[limb] == null) continue;
            frames.limbs[limb].set(placed(upper[limb], limbMiddle(limb, true), partial));
            Quaternionf bend = upper[limb].turn(partial, new Quaternionf()).conjugate().mul(lower[limb].turn(partial, new Quaternionf()));
            // About the body's right, which is the other way round in the model.
            frames.bends[limb] = -(float) Math.IEEEremainder(2.0 * Math.atan2(bend.x, bend.w), 2.0 * Math.PI);
        }
    }

    private void set(int column, int i, float y, Vector3f place, Quaternionf turn, float bentStill) {
        if (bentStill > 0.0F) {
            place.add(turn.transform(new Vector3f(startPlaces[column][i]).mul(bentStill)));
            turn.mul(new Quaternionf().slerp(startTurns[column][i], bentStill));
        }
        Matrix4f at = (column == 0 ? frames.head : frames.torso).at[i];
        at.translationRotate(place.x, place.y, place.z, turn).translate(-middle, -y, 0.0F);
    }

    /** What moves the model at rest to where {@code box}, whose middle is at {@code from} there, now is. */
    private Matrix4f placed(RigidBox box, Vector3f from, double partial) {
        Vector3f to = space.toModel(box.position(partial, new Vector3d()));
        Quaternionf turn = space.toModel(box.turn(partial, new Quaternionf()));
        return new Matrix4f().translationRotate(to.x, to.y, to.z, turn).translate(-from.x, -from.y, -from.z);
    }

    private static float smooth(float x) {
        float t = Math.max(0.0F, Math.min(1.0F, x));
        return t * t * (3.0F - 2.0F * t);
    }
}
