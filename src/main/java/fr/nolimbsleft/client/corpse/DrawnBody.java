package fr.nolimbsleft.client.corpse;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.pose.BodyBends;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One living entity's frame, as far as {@link Corpses} are concerned: carried by its render state (26.x,
 * {@link Holder}) or its {@code EntityFrame} (1.x). A corpse is placed, turned and posed by its {@link Corpse};
 * how any other body that could become one is drawn is noted. Called where each generation's renderer
 * places the entity, turns its model ({@link #turn}) and has posed it ({@link #pose}).
 */
public final class DrawnBody {

    /** What a living entity's render state carries (26.x). */
    public interface Holder {
        DrawnBody nolimbsleft$drawnBody();
    }

    /** Which way is down in a corpse's model, how far that way the ground is (model pixels), and where the body is bent. */
    public record Lying(Vector3f down, float ground, BodyBends bends) {}

    /** What hangs from the upper torso. */
    private static final List<Limb> UPPER = List.of(Limb.HEAD, Limb.RIGHT_ARM, Limb.LEFT_ARM);
    @Nullable
    private static BiConsumer<LivingEntity, BodyPose> testPose;

    @Nullable
    private Corpse corpse;
    private float partialTick;
    @Nullable
    private BodyPose noted;
    /** Where a corpse is bent this frame, once its own model, the first, is posed. */
    @Nullable
    private BodyBends bends;

    /** The game starts drawing {@code entity} at {@code partialTick}. */
    public void begin(LivingEntity entity, float partialTick) {
        this.partialTick = partialTick;
        corpse = Corpses.of(entity);
        // The dead player themself is still read for their first-person hands.
        if (corpse != null && corpse.body != entity) corpse = null;
        bends = null;
        noted = corpse == null ? Corpses.lastDrawn(entity, partialTick) : null;
        if (corpse != null) corpse.draws++;
    }

    public boolean isCorpse() {
        return corpse != null;
    }

    /** Where a corpse's model is placed (world). */
    public Vec3 place() {
        return pose().place;
    }

    /** The model of a body that is no corpse is placed at {@code x}, {@code y}, {@code z} (world), everything taken into account. */
    public void placed(double x, double y, double z) {
        if (noted != null) noted.place = new Vec3(x, y, z);
    }

    /** In place of {@code vanilla}, which turns the model (from its feet) by its body's yaw, its swimming, its death. */
    public void turn(PoseStack poseStack, Runnable vanilla) {
        if (corpse != null) {
            pose().applyRoot(poseStack);
            return;
        }
        if (noted == null) {
            vanilla.run();
            return;
        }
        Matrix4f before = new Matrix4f(poseStack.last().pose());
        vanilla.run();
        noted.takeRoot(before, poseStack.last().pose());
    }

    /** A model of a corpse has been posed by the game: posed as the corpse lies, each part handed to {@code remember} first. */
    public void pose(Function<Limb, ModelPart> parts, ModelPart torso, Consumer<ModelPart> remember) {
        if (corpse == null) return;
        BodyPose pose = pose();
        pose.applyParts(parts, torso, remember);
        if (bends == null) bends = BodyBends.of(pose.bend, pose.waist, parts, torso);
        for (Limb part : UPPER) bends.carry(parts.apply(part));
    }

    /** The same for a model that is a trunk on legs, which bends nowhere. */
    public void pose(LeggedParts parts, Consumer<ModelPart> remember) {
        if (corpse != null) pose().applyParts(parts, remember);
    }

    /** Where a corpse is bent, its model posed; null for any other body. */
    @Nullable
    public BodyBends bends() {
        return bends;
    }

    private BodyPose pose() {
        BodyPose pose = corpse.pose(partialTick);
        if (testPose != null) testPose.accept(corpse.body, pose);
        return pose;
    }

    /** For the automatic test: changes how each corpse lies, whatever its {@link Corpse} says; null: nothing. */
    public static void setTestPose(@Nullable BiConsumer<LivingEntity, BodyPose> pose) {
        testPose = pose;
    }

    /** The body's own model is posed, as it will be drawn. */
    public void posed(Function<Limb, ModelPart> parts, ModelPart torso) {
        if (noted != null) noted.takeParts(parts, torso);
    }

    public void posed(LeggedParts parts) {
        if (noted != null) noted.takeParts(parts);
    }

    /** How a corpse lies this frame, for what hangs from its stumps; null for any other body. */
    @Nullable
    public Lying lying() {
        if (corpse == null) return null;
        pose();
        Vector3f down = new Vector3f();
        return new Lying(down, corpse.down(down), bends == null ? BodyBends.NONE : bends);
    }
}
