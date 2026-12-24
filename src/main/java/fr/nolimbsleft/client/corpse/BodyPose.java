package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.ModelShapes;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.Limb;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Where a body's model is and how each of its parts is turned, for one frame: its place in the world, its
 * whole turn, and the turn of each {@link Limb} (the head too) and of the torso. Either taken from what the
 * game has just drawn ({@link #takeRoot}, {@link #takeParts}) or given to it ({@link #applyRoot},
 * {@link #applyParts}): a {@link Corpse} is drawn from nothing else.
 */
public final class BodyPose {

    /** The torso, after the parts of {@link Limb}. */
    static final int TORSO = Limb.values().length;
    private static final int PARTS = TORSO + 1;
    /** Those of a trunk on legs are its own: {@link LeggedParts#part}. */

    /** Where the game places the entity's model (world): what its shadow, light and culling go by. */
    Vec3 place = Vec3.ZERO;
    /** From there to between the feet (blocks, before the entity's own scale), and the body's turn (at rest: up is +y, its back +z, its right +x). */
    final Vector3f feet = new Vector3f();
    final Quaternionf turn = new Quaternionf();
    /** Each part's turn: xRot, yRot, zRot. */
    float[][] turns = new float[PARTS][3];
    /** Each part's place (model pixels), as taken; and how far from it to the model's own rest place it is (0 to 1). */
    float[][] pivots = new float[PARTS][3];
    float settled;
    /** How far each part is moved from there along the body's depth, towards its back (model pixels). */
    float[] depths = new float[PARTS];
    /** How far each elbow and knee is bent (radians, by {@link Limb#LIMBS}): 0 straight, positive the way it goes, an elbow forwards, a knee backwards. */
    final float[] bend = new float[Limb.LIMBS.size()];
    /**
     * The upper torso's turn from the pelvis, in the torso's own space: folded at the waist. The pelvis is
     * where {@link #turn} has the body, its legs with it; the arms and the neck, turned and placed above as
     * if the waist were straight, go with the upper torso.
     */
    final Quaternionf waist = new Quaternionf();
    /** When it was taken (the corpses' clock). */
    float time;
    /** The boxes of the model it was taken from; null if none was. */
    @Nullable
    BodyMeasures measures;
    /** The same of a trunk on legs. */
    @Nullable
    LeggedMeasures legged;

    /** A body standing at {@code place}, facing {@code bodyYaw}, its limbs straight. */
    static BodyPose standing(Vec3 place, float bodyYaw) {
        BodyPose pose = new BodyPose();
        pose.place = place;
        pose.turn.rotationY((float) Math.toRadians(180.0F - bodyYaw));
        pose.settled = 1.0F;
        return pose;
    }

    /** Whether a model has been read. */
    boolean isMeasured() {
        return measures != null || legged != null;
    }

    /** Has it hold {@code parts} parts. */
    void fit(int parts) {
        if (turns.length == parts) return;
        turns = new float[parts][3];
        pivots = new float[parts][3];
        depths = new float[parts];
    }

    /** Part {@code i} is turned by {@code turn} (made a unit). */
    void turnPart(int i, Quaternionf turn) {
        Vector3f angles = turn.normalize().getEulerAnglesZYX(new Vector3f());
        turns[i][0] = angles.x;
        turns[i][1] = angles.y;
        turns[i][2] = angles.z;
    }

    /** Part {@code i} goes back to rest from how it is in {@code start}: {@code loose} from 1 to 0. */
    void loosen(int i, BodyPose start, float loose) {
        for (int axis = 0; axis < 3; axis++) turns[i][axis] = i < start.turns.length ? (float) Math.IEEEremainder(start.turns[i][axis], Mth.TWO_PI) * loose : 0.0F;
    }

    // --- For the automatic test, which lays bodies in poses of its own ({@link DrawnBody#setTestPose}) ---

    /** Stands at {@code at} (world), facing {@code bodyYaw}, leaning {@code back} (radians, lying on its back at a quarter turn). */
    public void stand(Vec3 at, float bodyYaw, float back) {
        place = at;
        feet.zero();
        turn.rotationY((float) Math.toRadians(180.0F - bodyYaw)).rotateX(back);
    }

    public void turn(Limb limb, float xRot, float yRot, float zRot) {
        turns[limb.ordinal()][0] = xRot;
        turns[limb.ordinal()][1] = yRot;
        turns[limb.ordinal()][2] = zRot;
    }

    public void bend(Limb limb, float angle) {
        bend[limb.ordinal()] = angle;
    }

    public void fold(Quaternionfc upperTorso) {
        waist.set(upperTorso);
    }

    /** As {@code other}, which is about to change. */
    void set(BodyPose other) {
        place = other.place;
        feet.set(other.feet);
        turn.set(other.turn);
        fit(other.turns.length);
        for (int i = 0; i < turns.length; i++) {
            System.arraycopy(other.turns[i], 0, turns[i], 0, 3);
            System.arraycopy(other.pivots[i], 0, pivots[i], 0, 3);
        }
        settled = other.settled;
        time = other.time;
    }

    /** This pose, of a body made as {@code measures} says and drawn {@code scale} times its size, as a ragdoll takes it over. */
    CorpseRagdoll.Stance stance(BodyMeasures measures, float scale) {
        int limbs = Limb.LIMBS.size();
        float[][] allTurns = new float[limbs + 1][];
        float[][] allPivots = new float[limbs + 1][3];
        for (int i = 0; i <= limbs; i++) {
            int part = i == limbs ? TORSO : i;
            float[] rest = i == limbs ? measures.torsoPivot() : measures.pivots()[i];
            allTurns[i] = turns[part].clone();
            for (int axis = 0; axis < 3; axis++) allPivots[i][axis] = Mth.lerp(settled, pivots[part][axis], rest[axis]);
        }
        return stance(allTurns, allPivots, scale);
    }

    /** The same of a trunk on legs. */
    CorpseRagdoll.Stance stance(LeggedMeasures measures, float scale) {
        float[][] allTurns = new float[measures.parts()][3];
        float[][] allPivots = new float[measures.parts()][];
        for (int i = 0; i < allTurns.length; i++) {
            // Never drawn as it stands: at rest.
            if (i < turns.length) allTurns[i] = turns[i].clone();
            allPivots[i] = measures.part(i).pivot().clone();
        }
        return stance(allTurns, allPivots, scale);
    }

    private CorpseRagdoll.Stance stance(float[][] allTurns, float[][] allPivots, float scale) {
        return new CorpseRagdoll.Stance(new Vector3d(place.x + feet.x * scale, place.y + feet.y * scale, place.z + feet.z * scale),
                new Quaterniond(turn), allTurns, allPivots);
    }

    /** The renderer has just turned the model: {@code before} it did, and {@code after}. */
    void takeRoot(Matrix4f before, Matrix4f after) {
        Matrix4f own = before.invert(new Matrix4f()).mul(after);
        own.getTranslation(feet);
        own.getUnnormalizedRotation(turn);
    }

    void applyRoot(PoseStack poseStack) {
        poseStack.translate(feet.x, feet.y, feet.z);
        Poses.rotate(poseStack, turn);
    }

    /** The model has just been posed. */
    void takeParts(Function<Limb, ModelPart> parts, ModelPart torso) {
        for (int i = 0; i < PARTS; i++) takePart(i, i == TORSO ? torso : parts.apply(Limb.values()[i]));
        settled = 0.0F;
        if (measures == null) measures = measure(parts, torso);
    }

    void takeParts(LeggedParts parts) {
        fit(parts.count());
        for (int i = 0; i < parts.count(); i++) takePart(i, parts.part(i));
        settled = 0.0F;
        if (legged == null) legged = parts.measure();
    }

    private void takePart(int i, ModelPart part) {
        turns[i][0] = part.xRot;
        turns[i][1] = part.yRot;
        turns[i][2] = part.zRot;
        pivots[i][0] = part.x;
        pivots[i][1] = part.y;
        pivots[i][2] = part.z;
    }

    /** The boxes of the model whose parts these are; null if a part has none. */
    @Nullable
    private static BodyMeasures measure(Function<Limb, ModelPart> parts, ModelPart torso) {
        ModelPart.Cube trunk = ModelShapes.firstCube(torso);
        if (trunk == null) return null;
        Vector3f at = ModelShapes.pivot(torso);
        int count = Limb.LIMBS.size();
        float[][] limbs = new float[count][];
        float[][] pivots = new float[count][];
        float[] joints = new float[count];
        for (Limb limb : Limb.LIMBS) {
            ModelPart part = parts.apply(limb);
            ModelPart.Cube cube = ModelShapes.firstCube(part);
            if (cube == null) return null;
            Vector3f pivot = ModelShapes.pivot(part);
            limbs[limb.ordinal()] = new float[] {cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ};
            pivots[limb.ordinal()] = new float[] {pivot.x, pivot.y, pivot.z};
            joints[limb.ordinal()] = BodyShape.jointY(limb, cube.minY, cube.maxY);
        }
        return new BodyMeasures(new float[] {trunk.minX + at.x, trunk.minY + at.y, trunk.minZ + at.z, trunk.maxX + at.x, trunk.maxY + at.y, trunk.maxZ + at.z},
                new float[] {at.x, at.y, at.z}, at.y + BodyShape.waistY(trunk.minY, trunk.maxY), limbs, pivots, joints);
    }

    /** Poses a model's parts, each handed to {@code remember} before it is changed (1.x models are shared, and not reset). */
    void applyParts(Function<Limb, ModelPart> parts, ModelPart torso, Consumer<ModelPart> remember) {
        for (int i = 0; i < PARTS; i++) applyPart(i, i == TORSO ? torso : parts.apply(Limb.values()[i]), remember);
    }

    void applyParts(LeggedParts parts, Consumer<ModelPart> remember) {
        for (int i = 0; i < parts.count(); i++) applyPart(i, parts.part(i), remember);
    }

    private void applyPart(int i, ModelPart part, Consumer<ModelPart> remember) {
        remember.accept(part);
        part.setRotation(turns[i][0], turns[i][1], turns[i][2]);
        Vector3f rest = ModelShapes.pivot(part);
        part.setPos(Mth.lerp(settled, pivots[i][0], rest.x), Mth.lerp(settled, pivots[i][1], rest.y),
                Mth.lerp(settled, pivots[i][2], rest.z) + depths[i]);
    }
}
