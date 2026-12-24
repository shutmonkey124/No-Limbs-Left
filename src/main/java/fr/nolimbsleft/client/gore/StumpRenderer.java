package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.pose.BodyBends;
import fr.nolimbsleft.client.pose.Fold;
import fr.nolimbsleft.client.pose.LimbJoint;
import fr.nolimbsleft.client.render.ClientTime;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.client.render.Vertices;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The stumps of a body's missing limbs: the torn top of each, on the shoulder or hip it was torn from
 * ({@link TornMesh}, {@link TornMesh.Part#STUMP}), in the body's skin or texture and the gore texture,
 * and with gore on, blood run down the side of the torso under a torn arm. Without a head, the torn neck
 * on the torso (a head being pulled off, still on: {@link NeckTearRenderer}). Drawn once the body's
 * model is posed, from its parts ({@link Body}): a stump follows the body (crouching, turning to swing)
 * and a little of the swing the limb would have had. Called by each generation's {@code Stumps}.
 */
public final class StumpRenderer {

    /**
     * What the stumps of one body are drawn from: its model's root (null if the parts hang from nothing
     * that moves), torso and parts, its look, which outer layers it shows, gore, its stumps' variant, light,
     * and how much smaller than its model's pixels its gore is drawn ({@code scale}: a baby's, cut from
     * its {@link BodyShape#scaled} shape; 1 otherwise); whether a grabber holds it, and how it lies if it
     * is a corpse (null: upright).
     */
    public record Body(@Nullable ModelPart root, ModelPart torso, Function<Limb, ModelPart> parts, BodyShape shape,
                       ResourceLocation texture, Predicate<Limb> showsOuterLayer, boolean gore, int seed, int light, int overlay,
                       float scale, boolean held, @Nullable DrawnBody.Lying lying) {}

    /** The strands' time goes round once a day, to stay exact. */
    private static final long DAY_TICKS = 24000L;

    private StumpRenderer() {}

    /**
     * Draws {@code body}'s stumps ({@code changed}: some part is missing or posed), {@code present} saying
     * which parts it has.
     */
    public static void draw(Body body, boolean changed, Predicate<Limb> present, PoseStack poseStack, DrawTarget target) {
        if (!changed) return;
        if (!present.test(Limb.HEAD)) neck(body, TornMesh.of(Limb.HEAD, body.shape(), body.seed(), TornMesh.Part.STUMP, body.gore()), poseStack, target);
        for (Limb limb : Limb.LIMBS) {
            if (present.test(limb)) continue;
            TornMesh mesh = TornMesh.of(limb, body.shape(), body.seed(), TornMesh.Part.STUMP, body.gore());
            poseStack.pushPose();
            if (body.root() != null) body.root().translateAndRotate(poseStack);
            ModelPart part = body.parts().apply(limb);
            poseStack.translate(part.x / 16.0F, part.y / 16.0F, part.z / 16.0F);
            // A shoulder moves with the body; both keep a little of the limb's own swing.
            float swing = body.shape().stumpSwing();
            ModelPart torso = body.shape().hasShoulder(limb) ? body.torso() : null;
            BodyBends bends = body.lying() == null || !limb.isArm() ? BodyBends.NONE : body.lying().bends();
            Vector3f own = bends.ownTurn(part);
            Quaternionf turn = new Quaternionf(bends.upperTurn()).mul(new Quaternionf().rotationZYX(
                    (torso != null ? torso.zRot : 0) + swing * own.z,
                    (torso != null ? torso.yRot : 0) + swing * own.y,
                    (torso != null ? torso.xRot : 0) + swing * own.x));
            Poses.rotate(poseStack, turn);
            scale(body, poseStack);
            mesh = seen(body, mesh, poseStack);
            GoreQuads.drawClosed(target, poseStack, RenderType.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
            if (body.showsOuterLayer().test(limb)) {
                GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SLEEVE), body.light(), body.overlay());
            }
            if (body.gore()) {
                GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(body.shape().kind()).gore()), mesh.quads(TornMesh.Layer.GORE), body.light(), body.overlay());
                StrandRenderer.draw(target, poseStack, BloodLook.of(body.shape().kind()), mesh.strands(), body.lying() == null ? sway(turn, part) : lie(body, turn, part), GoreQuads.UNTINTED, body.light(), body.overlay());
            }
            GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(body.shape().kind()).gore()), mesh.quads(TornMesh.Layer.BREAK), body.light(), body.overlay());
            Embers.draw(target, poseStack, mesh, body.lying() == null && present.test(Limb.HEAD), body.light(), body.overlay());
            poseStack.popPose();
            if (body.gore() && body.shape().hasShoulder(limb)) bloodRun(body, limb, poseStack, target);
        }
    }

    /**
     * What moves the strands of a stump turned by {@code turn}: their weight (down the model, the body
     * standing), and the swing the limb would have had, which they lag behind.
     */
    @Nullable
    static StrandRenderer.Sway sway(Quaternionf turn, ModelPart part) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return null;
        Quaternionf toStump = new Quaternionf(turn).conjugate();
        Vector3f down = toStump.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vector3f drag = toStump.transform(new Vector3f(Mth.sin(part.zRot), 0.0F, Mth.sin(part.xRot))).mul(GoreTuning.STRAND_SWING);
        return new StrandRenderer.Sway(down, drag, time(level), Float.NaN);
    }

    /** What the strands of a corpse's stump do: fall towards the ground and lie on it, still. */
    private static StrandRenderer.Sway lie(Body body, Quaternionf turn, ModelPart part) {
        Vector3f down = body.lying().down();
        float ground = (body.lying().ground() - down.dot(part.x, part.y, part.z)) / body.scale();
        return new StrandRenderer.Sway(new Quaternionf(turn).conjugate().transform(new Vector3f(down)), new Vector3f(), 0.0F, ground);
    }

    /**
     * {@code mesh} as {@code body}'s stump shows it: simpler from far away, but on a body held by a grabber: the
     * piece it had before the tear was the whole one, and the change would show at the snap.
     */
    private static TornMesh seen(Body body, TornMesh mesh, PoseStack poseStack) {
        return body.held() ? mesh : mesh.seenFrom(poseStack.last().pose());
    }

    /** What the strands sway by (ticks). */
    static float time(ClientLevel level) {
        return level.getGameTime() % DAY_TICKS + ClientTime.partialTick();
    }

    /** What is left of the neck on top of the torso, moving with the torso. */
    private static void neck(Body body, TornMesh mesh, PoseStack poseStack, DrawTarget target) {
        poseStack.pushPose();
        torsoTop(body, poseStack);
        mesh = seen(body, mesh, poseStack);
        GoreQuads.drawClosed(target, poseStack, RenderType.entityTranslucent(body.texture()), mesh.quads(TornMesh.Layer.SKIN), body.light(), body.overlay());
        if (body.gore()) {
            GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(body.shape().kind()).gore()), mesh.quads(TornMesh.Layer.GORE), body.light(), body.overlay());
        }
        GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(body.shape().kind()).gore()), mesh.quads(TornMesh.Layer.BREAK), body.light(), body.overlay());
        Embers.draw(target, poseStack, mesh, false, body.light(), body.overlay());
        poseStack.popPose();
    }

    /** Blood run down the side of the torso, under the stump of an arm, over the waist if the body is folded there. */
    private static void bloodRun(Body body, Limb limb, PoseStack poseStack, DrawTarget target) {
        poseStack.pushPose();
        torso(body, poseStack);
        scale(body, poseStack);
        // Just off the torso's side (and its outer layer), from under the stump down.
        float side = limb.isRight() ? -1.0F : 1.0F;
        float x = side * (body.shape().torsoHalfWidth() + GoreTuning.RUN_LIFT);
        float top = body.shape().torsoTop() + limb.pivot().y() + limb.tearY() - 1.0F;
        float bottom = top + GoreTuning.RUN_LENGTH;
        int picture = body.seed() + limb.ordinal();
        float u0 = BloodPicture.BODY_RUN.u(picture, 0.0F);
        float u1 = BloodPicture.BODY_RUN.u(picture, 1.0F);
        float v0 = BloodPicture.BODY_RUN.v(0.0F);
        float v1 = BloodPicture.BODY_RUN.v(1.0F);
        // Its corners turn the same way seen from outside on both sides: 26.x lights by it.
        float half = side * GoreTuning.RUN_WIDTH / 2.0F;
        float[][] corners = {{x, top, -half, u0, v0}, {x, bottom, -half, u0, v1}, {x, bottom, half, u1, v1}, {x, top, half, u1, v0}};
        Vector3f normal = new Vector3f(side, 0.0F, 0.0F);
        Fold waist = waist(body);
        target.draw(poseStack, RenderType.entityTranslucent(BloodPicture.TEXTURE), (pose, buffer) -> {
            Fold.Sink sink = (face, faceNormal) -> run(face, Vertices.normal(pose, faceNormal, new Vector3f()), pose.pose(), buffer, body);
            if (waist == null) sink.quad(corners, normal);
            else waist.cut(corners, normal, torsoSeam(body, waist), sink);
        });
        poseStack.popPose();
    }

    private static void run(float[][] face, Vector3f normal, Matrix4f matrix, VertexConsumer buffer, Body body) {
        Vector3f position = new Vector3f();
        for (float[] corner : face) {
            matrix.transformPosition(corner[0] / 16.0F, corner[1] / 16.0F, corner[2] / 16.0F, position);
            Vertices.put(buffer, position.x, position.y, position.z, -1, corner[3], corner[4], body.overlay(), body.light(), normal.x, normal.y, normal.z);
        }
    }

    /** The torso's waist, folded, at its gore's scale; null: it is straight. */
    @Nullable
    private static Fold waist(Body body) {
        BodyBends bends = body.lying() == null ? BodyBends.NONE : body.lying().bends();
        return bends.waist() == null ? null : bends.waist().scaled(body.torso().xScale / body.scale());
    }

    /** Where the torso's box, and what clings to it, is cut at its {@code waist}. */
    private static Fold.Seam torsoSeam(Body body, Fold waist) {
        BodyShape shape = body.shape();
        float bottom = shape.torsoTop() + (waist.joint().y() - shape.torsoTop()) / LimbTuning.WAIST;
        return waist.seam(-shape.torsoHalfWidth(), shape.torsoTop(), waist.joint().z() - shape.torsoHalfDepth(),
                shape.torsoHalfWidth(), bottom, waist.joint().z() + shape.torsoHalfDepth());
    }

    /**
     * Into the torso's space, from the top of its box, under the neck (where a player's torso has its pivot), at its gore's
     * scale: in place of the torso's own scale (a small armour stand's), as for the limbs. With the upper
     * torso, if the body is folded at its waist.
     */
    static void torsoTop(Body body, PoseStack poseStack) {
        torso(body, poseStack);
        scale(body, poseStack);
        Fold waist = waist(body);
        if (waist != null) LimbJoint.turnAt(waist, Float.NEGATIVE_INFINITY, poseStack);
        float top = body.shape().torsoTop();
        float z = body.shape().neckZ();
        if (top != 0.0F || z != 0.0F) poseStack.translate(0.0F, top / 16.0F, z / 16.0F);
    }

    /** Into the torso's space, but for its scale. */
    private static void torso(Body body, PoseStack poseStack) {
        if (body.root() != null) body.root().translateAndRotate(poseStack);
        ModelPart torso = body.torso();
        poseStack.translate(torso.x / 16.0F, torso.y / 16.0F, torso.z / 16.0F);
        if (torso.xRot != 0.0F || torso.yRot != 0.0F || torso.zRot != 0.0F) {
            Poses.rotate(poseStack, new Quaternionf().rotationZYX(torso.zRot, torso.yRot, torso.xRot));
        }
    }

    private static void scale(Body body, PoseStack poseStack) {
        if (body.scale() != 1.0F) poseStack.scale(body.scale(), body.scale(), body.scale());
    }
}
