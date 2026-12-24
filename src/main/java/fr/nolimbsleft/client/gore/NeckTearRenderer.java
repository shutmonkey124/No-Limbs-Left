package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.gore.TissueStrands.Strand;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * The neck of a head being torn off ({@link HeadTear}), between the torso and the model's own head, pulled
 * up. Whole, it is a column of skin in the chin's colours, stretched and twisted, thinner in the middle
 * the harder it is pulled, its cords standing out. Torn, it is the two ends it will be once the head is off
 * ({@link TornMesh}: so nothing changes at the snap but that they are apart) and what still joins them: the
 * skin ({@link SkinStrips}), the muscles, the windpipe, vessels and the last cords ({@link TissueStrands}),
 * around the spine, already coming out ({@link SpineMesh}). Once the head is off, the shreds left on either
 * side spring back, the body's drawn here, the head's by {@link HeadRenderer}. Drawn with the body's
 * stumps, by each generation's {@code Stumps}.
 */
public final class NeckTearRenderer {

    /** When the skin splits round the neck, as shares of the opening. */
    private static final float SKIN_FROM = 0.1F;
    private static final float SKIN_TO = 0.72F;
    /** Muscles, vessels and cords: how many, how thick (pixels), and when they snap (shares of the opening). */
    private static final int MUSCLES = 5;
    private static final float MUSCLE_MIN = 0.7F;
    private static final float MUSCLE_MAX = 1.15F;
    private static final float MUSCLE_SNAPS_FROM = 0.36F;
    private static final float MUSCLE_SNAPS_TO = 0.76F;
    private static final int CORDS = 7;
    private static final float CORD_MIN = 0.3F;
    private static final float CORD_MAX = 0.52F;
    private static final float CORD_SNAPS_FROM = 0.6F;
    private static final float CORD_SNAPS_TO = 0.98F;
    private static final float WINDPIPE = 1.15F;
    private static final float WINDPIPE_SNAPS = 0.8F;
    private static final float WINDPIPE_BREAKS = 0.42F;
    private static final int SPLINTERS = 5;
    private static final float SPLINTER = 0.4F;
    /** The stalks in a creeper's neck. */
    private static final int STALKS = 9;
    private static final float STALK = 0.75F;
    private static final float THIN_STALK = 0.4F;
    /** Snaps with the head only. */
    private static final float LAST = 2.0F;
    /** The strands take hold this deep in each end (pixels). */
    private static final float ROOT_DEPTH = 0.8F;
    /** Whole, the neck's middle thins by this share under the pull, and reddens (or darkens) by these. */
    private static final float NARROWING = 0.14F;
    private static final float REDDENING = 0.3F;
    private static final float PLAIN_DARKENING = 0.12F;
    /** The two cords of the neck standing out under the strain: how thick, how far out of the skin, where (pixels). */
    private static final float RIDGE = 0.55F;
    private static final float RIDGE_OUT = 0.42F;
    private static final float RIDGE_X = 1.05F;
    private static final float RIDGE_SHADE = 0.9F;
    private static final float[] RINGS = {0.0F, 0.2F, 0.4F, 0.6F, 0.8F, 1.0F};
    private static final float HALF_LENGTH = HeadTear.NECK_LENGTH / 2.0F;
    private static final Vector3fc SPINE_BACK = new Vector3f(0.0F, 0.0F, 1.0F);

    private NeckTearRenderer() {}

    /** Draws the neck of {@code body}, posed, its head ({@code present}: still on) pulled by {@code pulled} (model pixels). */
    public static void draw(StumpRenderer.Body body, HeadTear tear, boolean present, @Nullable Vector3fc pulled, PoseStack poseStack, DrawTarget target) {
        if (present && pulled == null || !present && tear.remains() <= 0.0F) return;
        poseStack.pushPose();
        StumpRenderer.torsoTop(body, poseStack);
        Matrix4f head = new Matrix4f();
        if (present) {
            ModelPart part = body.parts().apply(Limb.HEAD);
            ModelPart torso = body.torso();
            head.translate(pulled.x(), pulled.y(), pulled.z())
                    .rotate(new Quaternionf().rotationZYX(torso.zRot, torso.yRot, torso.xRot).conjugate())
                    .rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        } else {
            head.translate(0.0F, -tear.maxGap() - HeadTear.NECK_LENGTH, 0.0F);
        }
        boolean torn = !present || tear.opening() > 0.0F && -pulled.y() >= HeadTear.NECK_LENGTH;
        if (torn) torn(body, tear, present, head, poseStack, target);
        else whole(body, tear, head, poseStack, target);
        poseStack.popPose();
    }

    // --- Whole ---

    private static void whole(StumpRenderer.Body body, HeadTear tear, Matrix4f head, PoseStack poseStack, DrawTarget target) {
        float half = body.shape().neckWidth() / 2.0F;
        float strain = tear.kind().stretches() ? tear.strain() : 0.0F;
        SkinMap skin = new NeckSkin(body.shape().head(), half);
        List<TornMesh.Quad> quads = new ArrayList<>();
        Vector3f[][] rings = new Vector3f[RINGS.length][];
        for (int r = 0; r < RINGS.length; r++) {
            rings[r] = ring(head, RINGS[r], half * (1.0F - NARROWING * strain * bulge(RINGS[r])));
        }
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int r = 0; r < RINGS.length - 1; r++) {
            int colour = strained(strain * bulge((RINGS[r] + RINGS[r + 1]) / 2.0F), body.gore() && tear.kind() == BodyKind.FLESH, 1.0F);
            for (int s = 0; s < 4; s++) {
                Direction side = sides[s];
                float[] u0 = skin.uv(side, half * CORNER_X[s], 0.0F, half * CORNER_Z[s]);
                float[] u1 = skin.uv(side, half * CORNER_X[(s + 1) % 4], 0.0F, half * CORNER_Z[(s + 1) % 4]);
                quads.add(quad(rings[r][s], rings[r][(s + 1) % 4], rings[r + 1][(s + 1) % 4], rings[r + 1][s], u0, u1, skin, side, colour));
            }
        }
        if (strain > 0.05F && half > RIDGE_X) for (float side : new float[] {-1.0F, 1.0F}) ridge(quads, skin, head, half, side * RIDGE_X, strain, body.gore());
        GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(body.texture()), quads, body.light(), body.overlay());
    }

    /** The corners of a ring, going round from the front: each side runs from its own to the next. */
    private static final float[] CORNER_X = {-1.0F, 1.0F, 1.0F, -1.0F};
    private static final float[] CORNER_Z = {-1.0F, -1.0F, 1.0F, 1.0F};

    private static float bulge(float t) {
        return 4.0F * t * (1.0F - t);
    }

    /** The neck's section {@code t} of the way from the torso to the head, {@code half} wide: turned with the head by as much. */
    private static Vector3f[] ring(Matrix4f head, float t, float half) {
        Vector3f[] ring = new Vector3f[4];
        for (int i = 0; i < 4; i++) ring[i] = between(head, t, half * CORNER_X[i], half * CORNER_Z[i]);
        return ring;
    }

    /** The point at {@code x}, {@code z} of the neck's section, {@code t} of the way from the torso to the head. */
    private static Vector3f between(Matrix4f head, float t, float x, float z) {
        return new Vector3f(x, 0.0F, z).lerp(head.transformPosition(new Vector3f(x, 0.0F, z)), t);
    }

    /** A cord of the neck standing out of its front at {@code x}, taut from the collarbone to the jaw. */
    private static void ridge(List<TornMesh.Quad> quads, SkinMap skin, Matrix4f head, float half, float x, float strain, boolean gore) {
        float out = RIDGE_OUT * strain;
        float[] uv = skin.uv(Direction.NORTH, x, 0.0F, -half);
        int front = strained(0.3F * strain, gore, 1.0F);
        int flank = strained(0.3F * strain, gore, RIDGE_SHADE);
        for (int r = 0; r < RINGS.length - 1; r++) {
            Vector3f[][] ends = new Vector3f[2][];
            for (int e = 0; e < 2; e++) {
                float t = RINGS[r + e];
                float width = half * (1.0F - NARROWING * strain * bulge(t));
                // Closer together towards the collarbone.
                float at = x * Mth.lerp(t, 0.55F, 1.0F) * width / half;
                float proud = -width - out * (0.35F + 0.65F * bulge(t));
                ends[e] = new Vector3f[] {between(head, t, at - RIDGE / 2.0F, -width), between(head, t, at - RIDGE / 2.0F, proud),
                        between(head, t, at + RIDGE / 2.0F, proud), between(head, t, at + RIDGE / 2.0F, -width)};
            }
            quads.add(quad(ends[0][1], ends[0][2], ends[1][2], ends[1][1], uv, uv, skin, Direction.NORTH, front));
            quads.add(quad(ends[0][0], ends[0][1], ends[1][1], ends[1][0], uv, uv, skin, Direction.WEST, flank));
            quads.add(quad(ends[0][2], ends[0][3], ends[1][3], ends[1][2], uv, uv, skin, Direction.EAST, flank));
        }
    }

    private static TornMesh.Quad quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float[] ua, float[] ub, SkinMap skin, Direction side, int colour) {
        Vector3f outwards = new Vector3f(side.getStepX(), 0.0F, side.getStepZ());
        Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a)).normalize();
        if (normal.dot(outwards) < 0.0F) normal.negate();
        float w = skin.textureWidth();
        float h = skin.textureHeight();
        float[][] corners = {{a.x, a.y, a.z, ua[0] / w, ua[1] / h}, {b.x, b.y, b.z, ub[0] / w, ub[1] / h},
                {c.x, c.y, c.z, ub[0] / w, ub[1] / h}, {d.x, d.y, d.z, ua[0] / w, ua[1] / h}};
        return new TornMesh.Quad(GoreFaces.wound(corners, normal), normal, colour);
    }

    private static int strained(float strain, boolean gore, float shade) {
        int red = Math.round(255.0F * shade * (1.0F - 0.05F * strain));
        int rest = Math.round(255.0F * shade * (1.0F - (gore ? REDDENING : PLAIN_DARKENING) * strain));
        return 0xFF000000 | red << 16 | rest << 8 | rest;
    }

    // --- Torn ---

    private static void torn(StumpRenderer.Body body, HeadTear tear, boolean present, Matrix4f head, PoseStack poseStack, DrawTarget target) {
        BodyShape shape = body.shape();
        float half = shape.neckWidth() / 2.0F;
        int seed = body.seed();
        boolean flesh = tear.kind().isSoft();
        // The neck's own space: the tear at 0, the head's end above it, the torso's below.
        Matrix4f above = new Matrix4f(head).translate(0.0F, HALF_LENGTH, 0.0F);
        Matrix4f below = new Matrix4f().translate(0.0F, -HALF_LENGTH, 0.0F);
        NeckSkin skin = new NeckSkin(shape.head(), half);
        BodyShape.LimbBox box = new BodyShape.LimbBox(-half, half, -half, half, -HALF_LENGTH, HALF_LENGTH, skin, null);
        RenderType texture = RenderType.entityTranslucent(body.texture());
        List<TornMesh.Quad> onBody = new ArrayList<>();
        if (present) {
            TornMesh collar = TornMesh.of(Limb.HEAD, shape, seed, TornMesh.Part.STUMP, body.gore());
            TornMesh end = TornMesh.of(Limb.HEAD, shape, seed, TornMesh.Part.SEVERED, body.gore());
            piece(body, collar, collar.quads(TornMesh.Layer.SKIN), box, tear, poseStack, target);
            Vector3f at = head.getTranslation(new Vector3f());
            poseStack.pushPose();
            poseStack.translate(at.x / 16.0F, at.y / 16.0F, at.z / 16.0F);
            Poses.rotate(poseStack, head.getNormalizedRotation(new Quaternionf()));
            piece(body, end, end.neck(), box, tear, poseStack, target);
            if (body.gore()) {
                Vector3f down = head.getNormalizedRotation(new Quaternionf()).conjugate().transform(new Vector3f(0.0F, 1.0F, 0.0F));
                StrandRenderer.draw(target, poseStack, BloodLook.of(shape.kind()), end.strands(), new StrandRenderer.Sway(down, new Vector3f(), StumpRenderer.time(Minecraft.getInstance().level), Float.NaN),
                        LimbTearRenderer.hanging(tear.opening()), GoreQuads.UNTINTED, body.light(), body.overlay());
            }
            poseStack.popPose();
            if (tear.kind().stretches()) {
                float gap = -head.m31() - HeadTear.NECK_LENGTH;
                new SkinStrips(onBody, skin, 0.0F, above, below, gap, body.gore() && tear.kind() == BodyKind.FLESH, null).add(SKIN_FROM, SKIN_TO, seed * 31 + 11, tear::brokenFor);
            }
            if (tear.kind().hasSpine()) spine(body, head, poseStack, target);
        }
        // Bone, wood and stalks have their own colours, nothing red, whatever the gore setting.
        List<TornMesh.Quad> strands = body.gore() || !flesh ? new ArrayList<>() : onBody;
        TissueStrands.add(strands, strands(half, seed, tear.kind(), false), below, above, tear.maxGap(), tear::brokenFor, tear.remains(), present, paint(body.gore(), skin, tear.kind()));
        GoreQuads.draw(target, poseStack, texture, onBody, body.light(), body.overlay());
        if (strands != onBody) GoreQuads.draw(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(shape.kind()).gore()), strands, body.light(), body.overlay());
    }

    /** One end of the neck, as it is drawn once the head is off, but for what sticks out of its wound, tucked in at first, and the blood soaking it. */
    private static void piece(StumpRenderer.Body body, TornMesh mesh, List<TornMesh.Quad> skin, BodyShape.LimbBox box, HeadTear tear, PoseStack poseStack,
                              DrawTarget target) {
        RenderType wound = RenderType.entityCutoutNoCull(BloodLook.of(body.shape().kind()).gore());
        float out = LimbTearRenderer.sticksOut(tear.opening());
        LimbTearRenderer.easedOut(body, RenderType.entityTranslucent(body.texture()), skin, box, Math.max(0.0F, out), LimbTearRenderer.soaked(tear.opening()),
                true, poseStack, target);
        LimbTearRenderer.easedOut(body, wound, mesh.quads(TornMesh.Layer.BREAK), box, Math.max(0.0F, out), 1.0F, true, poseStack, target);
        Embers.draw(target, poseStack, mesh, mesh.isStump(), body.light(), body.overlay());
        if (body.gore()) LimbTearRenderer.easedOut(body, wound, mesh.quads(TornMesh.Layer.GORE), box, out, 1.0F, true, poseStack, target);
    }

    /**
     * The shreds left hanging under a head just torn off by {@code tear}, in the head's own space (gore:
     * from the gore texture, else from its body's), of the variant {@code seed}.
     */
    static List<TornMesh.Quad> shredsUnderHead(HeadTear tear, BodyShape shape, int seed, boolean gore) {
        List<TornMesh.Quad> quads = new ArrayList<>();
        if (tear.remains() <= 0.0F) return quads;
        float half = shape.neckWidth() / 2.0F;
        Matrix4f above = new Matrix4f().translate(0.0F, HALF_LENGTH, 0.0F);
        Matrix4f below = new Matrix4f(above).translate(0.0F, tear.maxGap(), 0.0F);
        TissueStrands.add(quads, strands(half, seed, tear.kind(), true), above, below, tear.maxGap(), tear::brokenFor, tear.remains(), false,
                paint(gore, new NeckSkin(shape.head(), half), tear.kind()));
        return quads;
    }

    /** What holds the two ends together, in the neck's space, from the torso's end to the head's (or {@code fromHead}, the other way). */
    private static List<Strand> strands(float half, int seed, BodyKind kind, boolean fromHead) {
        RandomSource random = RandomSource.create(seed * 31L + 5L);
        List<Strand> strands = new ArrayList<>(MUSCLES + CORDS + 1);
        if (kind == BodyKind.POWDER) {
            for (int i = 0; i < STALKS; i++) {
                boolean thick = i % 2 == 0;
                float snaps = i == STALKS - 1 ? LAST : Mth.lerp((i + random.nextFloat()) / (STALKS - 1), MUSCLE_SNAPS_FROM, CORD_SNAPS_TO);
                strands.add(strand(half, random, thick ? STALK : THIN_STALK, Mth.lerp(random.nextFloat(), 1.8F, 3.2F), snaps, GoreMaterial.STALK, fromHead));
            }
            return strands;
        }
        if (!kind.isSoft()) {
            for (int i = 0; i < SPLINTERS; i++) {
                float snaps = i == SPLINTERS - 1 ? LAST : 0.7F + 0.3F * (i + random.nextFloat()) / (SPLINTERS - 1);
                strands.add(strand(half, random, SPLINTER, 0.0F, snaps, splinter(kind), fromHead));
            }
            return strands;
        }
        for (int i = 0; i < MUSCLES; i++) {
            strands.add(strand(half, random, Mth.lerp(random.nextFloat(), MUSCLE_MIN, MUSCLE_MAX), Mth.lerp(random.nextFloat(), 1.8F, 2.6F),
                    Mth.lerp((i + random.nextFloat()) / MUSCLES, MUSCLE_SNAPS_FROM, MUSCLE_SNAPS_TO),
                    random.nextFloat() < 0.6F ? GoreMaterial.MUSCLE : GoreMaterial.FLESH_DARK, fromHead));
        }
        for (int i = 0; i < CORDS; i++) {
            float snaps = i == CORDS - 1 ? LAST : Mth.lerp((i + random.nextFloat()) / (CORDS - 1), CORD_SNAPS_FROM, CORD_SNAPS_TO);
            strands.add(strand(half, random, Mth.lerp(random.nextFloat(), CORD_MIN, CORD_MAX), Mth.lerp(random.nextFloat(), 2.0F, 3.4F), snaps,
                    i % 3 == 1 ? GoreMaterial.VESSEL : GoreMaterial.TENDON, fromHead));
        }
        if (half > WINDPIPE) {
            float z = -half + WINDPIPE / 2.0F + 0.3F;
            strands.add(oriented(new Vector3f(0.0F, ROOT_DEPTH, z), new Vector3f(0.0F, -ROOT_DEPTH, z), WINDPIPE, 2.0F, WINDPIPE_SNAPS, WINDPIPE_BREAKS, 0.3F,
                    GoreMaterial.DISC, fromHead));
        }
        return strands;
    }

    private static GoreMaterial splinter(BodyKind kind) {
        return switch (kind) {
            case BONE -> GoreMaterial.BONE_DRY;
            case IRON -> GoreMaterial.IRON_RAW;
            default -> GoreMaterial.WOOD_RAW;
        };
    }

    /** A strand from somewhere near the neck's sides to about the same place across the tear. */
    private static Strand strand(float half, RandomSource random, float width, float slack, float snapsAt, GoreMaterial material, boolean fromHead) {
        float reach = Math.max(0.0F, half - width / 2.0F - 0.1F);
        float angle = random.nextFloat() * Mth.TWO_PI;
        float out = 0.55F + 0.45F * random.nextFloat();
        float square = out / Math.max(Math.abs(Mth.cos(angle)), Math.abs(Mth.sin(angle)));
        float x = reach * square * Mth.cos(angle);
        float z = reach * square * Mth.sin(angle);
        float acrossX = Mth.clamp(x + random.nextFloat() - 0.5F, -reach, reach);
        float acrossZ = Mth.clamp(z + random.nextFloat() - 0.5F, -reach, reach);
        return oriented(new Vector3f(x, ROOT_DEPTH, z), new Vector3f(acrossX, -ROOT_DEPTH, acrossZ), width, slack, snapsAt,
                0.3F + 0.4F * random.nextFloat(), random.nextFloat(), material, fromHead);
    }

    private static Strand oriented(Vector3f onTorso, Vector3f onHead, float width, float slack, float snapsAt, float breaksAt, float phase,
                                   GoreMaterial material, boolean fromHead) {
        return fromHead ? new Strand(onHead, onTorso, width, slack, snapsAt, 1.0F - breaksAt, phase, material)
                : new Strand(onTorso, onHead, width, slack, snapsAt, breaksAt, phase, material);
    }

    /** Without gore, the strands of flesh are in the chin's colours, darker; else (null) each in its own material. */
    @Nullable
    static TissueStrands.Paint paint(boolean gore, SkinMap skin, BodyKind kind) {
        if (gore || !kind.isSoft()) return null;
        float[] from = skin.uv(Direction.NORTH, 0.0F, 0.0F, skin.minZ());
        return new TissueStrands.Paint(from[0] / skin.textureWidth(), from[1] / skin.textureHeight(), (from[0] + 1.0F) / skin.textureWidth(),
                (from[1] + 1.0F) / skin.textureHeight(), GoreFaces.grey(0.55F));
    }

    /** The spine between the two ends, where the head pulls it out of its hole, as {@link Spine} has it from the snap on. */
    private static void spine(StumpRenderer.Body body, Matrix4f head, PoseStack poseStack, DrawTarget target) {
        Vector3f socket = head.transformPosition(new Vector3f(Decapitations.SPINE_ROOT));
        Vector3f hole = new Vector3f(0.0F, -GoreTuning.NECK_HOLE_FLOOR, LimbTuning.SPINE_DEPTH);
        float out = socket.distance(hole) / SpineTuning.SLACK;
        int shown = Math.min(LimbTuning.SPINE_VERTEBRAE, (int) (out / LimbTuning.SPINE_PITCH) + 1);
        Vec3[] nodes = new Vec3[shown + 1];
        for (int i = 0; i <= shown; i++) {
            float along = i * LimbTuning.SPINE_PITCH;
            Vector3f at = along > out ? new Vector3f(hole).add(0.0F, along - out, 0.0F) : new Vector3f(socket).lerp(hole, along / out);
            nodes[i] = new Vec3(at.x, at.y, at.z);
        }
        Quaternionf[] turns = Spine.turns(nodes, head.transformDirection(new Vector3f(SPINE_BACK)));
        RenderType texture = SpineMesh.isInGoreTexture(body.gore(), body.shape()) ? RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE) : RenderType.entityTranslucent(body.texture());
        for (int i = 0; i < shown; i++) {
            Vec3 middle = nodes[i].add(nodes[i + 1]).scale(0.5 / 16.0);
            poseStack.pushPose();
            poseStack.translate(middle.x, middle.y, middle.z);
            Poses.rotate(poseStack, turns[i]);
            GoreQuads.drawClosed(target, poseStack, texture, SpineMesh.of(i, body.seed(), body.gore(), body.shape()), body.light(), body.overlay());
            poseStack.popPose();
        }
    }

    /** The neck's sides, {@code half} of its width from its middle, in the texels of the chin above them ({@link TornMesh} colours its ends the same). */
    record NeckSkin(SkinMap chin, float half) implements SkinMap {

        @Override
        public float minX() {
            return -half;
        }

        @Override
        public float minY() {
            return -HALF_LENGTH;
        }

        @Override
        public float minZ() {
            return -half;
        }

        @Override
        public float maxX() {
            return half;
        }

        @Override
        public float maxY() {
            return HALF_LENGTH;
        }

        @Override
        public float maxZ() {
            return half;
        }

        @Override
        public float textureWidth() {
            return chin.textureWidth();
        }

        @Override
        public float textureHeight() {
            return chin.textureHeight();
        }

        /** Half a texel in from the side's own edge: right on it, a pixel would pick either of two. */
        @Override
        public float[] uv(Direction direction, float x, float y, float z) {
            float inside = half - 0.5F;
            boolean alongX = direction.getAxis() == Direction.Axis.Z;
            return chin.uv(Direction.UP, alongX ? x : Mth.clamp(x, -inside, inside), chin.maxY(), alongX ? Mth.clamp(z, -inside, inside) : z);
        }
    }
}
