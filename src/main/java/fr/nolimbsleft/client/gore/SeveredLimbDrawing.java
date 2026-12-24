package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbRagdoll;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Draws a {@link SeveredLimb} (a head too, when it has no spine to be drawn with by {@link HeadRenderer}):
 * the limb from its torn end ({@link TornMesh.Part#SEVERED}) to the hand or foot, in its owner's skin or
 * texture and shape ({@link BodyLooks}), outer layer included, as big as its body, turned as the entity
 * says, limp at its elbow or knee, what hangs from it trailing ({@link StrandRenderer}), its colours gone
 * and sunk into the ground at the end of its time. Called by each generation's
 * {@code SeveredLimbRenderer}, at the entity's place.
 */
public final class SeveredLimbDrawing {

    /** The entity's shadow (blocks). */
    public static final float SHADOW_RADIUS = 0.25F;
    /** A hat layer's thickness over the head (model pixels). */
    private static final float HAT_THICKNESS = 0.5F;
    /**
     * Limbs lying on the ground all rest at the same height: two lying across each other would have their
     * faces in the same planes and flicker (z-fighting), as would the face they lie on with the ground.
     * Each is drawn a little above it, by a step of its own (from its entity id): at most 0.14 pixel.
     */
    private static final float LIFT = 0.001F;
    private static final float LIFT_STEP = 0.001F;
    private static final int LIFT_STEPS = 8;

    private SeveredLimbDrawing() {}

    /**
     * A severed limb as it is drawn this frame: {@code limb} of a body shaped {@code shape} in {@code texture},
     * its stump's variant {@code seed}, {@code scale} times a player's size, turned by {@code orientation}; how far
     * below its place the ground it lies on is ({@code ground}, blocks; not a number: it lies on none); its joint's {@code bend}
     * (radians, about the model's x), the way it goes ({@code drift}, blocks per tick), the time (ticks) and how far
     * {@code gone} it is (0 to 1).
     */
    public record Piece(Limb limb, BodyShape shape, ResourceLocation texture, int seed, boolean gore, float scale, Quaternionfc orientation,
                        float ground, float bend, Vec3 drift, float time, float gone) {}

    /** {@code severed} at {@code partialTick}, or null for a head with a spine (drawn with it by {@link HeadRenderer}). */
    @Nullable
    public static Piece piece(SeveredLimb severed, float partialTick) {
        Limb limb = severed.limb();
        if (limb.isHead() && severed.bodyKind().isAlive()) return null;
        BodyLooks.Look look = BodyLooks.of(severed.owner());
        Quaternionf turn = severed.orientation(partialTick, new Quaternionf());
        float bend = severed.bend(partialTick);
        float ground = severed.onGround() ? (float) depth(severed, look.shape(), turn, bend) : Float.NaN;
        // The model's x points the other way from the physics'.
        return new Piece(limb, look.shape(), look.texture(), variant(severed.owner().hashCode(), severed.isSecond()), ClientConfig.gore() && severed.bodyKind().bleeds(), severed.scale(),
                turn, ground, -bend, severed.drift(partialTick), severed.tickCount + partialTick, severed.decay(partialTick));
    }

    /**
     * Where {@code severed} is drawn (world): its joint, or the middle of what has none. The physics know its size only
     * roughly, and keep it a little off what it lies on: what is seen of it is let down onto it.
     */
    public static Vec3 place(SeveredLimb severed, float partialTick) {
        Quaternionf turn = severed.orientation(partialTick, new Quaternionf());
        float bend = severed.bend(partialTick);
        double down = severed.depth(turn, bend) - depth(severed, BodyLooks.of(severed.owner()).shape(), turn, bend) - lift(severed.getId()) + severed.sink(partialTick);
        return severed.place(partialTick).subtract(0.0, down, 0.0);
    }

    /** From where the game puts the entity in a frame to where it is drawn. */
    public static Vec3 offset(SeveredLimb severed, float partialTick) {
        return place(severed, partialTick).subtract(Mth.lerp(partialTick, severed.xOld, severed.getX()), Mth.lerp(partialTick, severed.yOld, severed.getY()),
                Mth.lerp(partialTick, severed.zOld, severed.getZ()));
    }

    /** How far below its place its lowest corner is, as it is drawn (blocks). */
    private static double depth(SeveredLimb severed, BodyShape shape, Quaternionf turn, float bend) {
        double pixel = Limb.PIXEL * severed.scale();
        Limb limb = severed.limb();
        // The shoulder box alone misses long fingers, lower legs and equipment. Measure the
        // projected faces with the same hinge used when drawing, without changing server physics.
        if (!shape.segments.isEmpty()) {
            var faces = limb.isHead() ? shape.headModel() : shape.segments.get(limb);
            if (faces != null && !faces.isEmpty()) {
                var box = limb.isHead() ? null : shape.limb(limb);
                float y = box == null ? SeveredLimb.HEAD_CENTER.y() : box.jointY(limb);
                float x = box == null ? 0 : (box.x0()+box.x1())/2;
                float z = box == null ? 0 : (box.z0()+box.z1())/2;
                var hinge = box == null ? GoreQuads.Bend.NONE : GoreQuads.Bend.at(y, -bend, box);
                Vector3f down = new Quaternionf(turn).conjugate().transform(new Vector3f(0,-1,0)).mul(-1,-1,1);
                float[] deepest = {0};
                fr.nolimbsleft.client.pose.Fold.Sink measure = (corners, normal) -> {
                    for (float[] c : corners) deepest[0] = Math.max(deepest[0],
                            (c[0]-x)*down.x + (c[1]-y)*down.y + (c[2]-z)*down.z);
                };
                for (var face : faces) {
                    if (hinge.fold() == null) measure.quad(face.corners(), null);
                    else hinge.fold().cut(face.corners(),face.normal(),hinge.seam(),measure);
                }
                return pixel * deepest[0];
            }
        }
        if (limb.isHead()) {
            SkinMap head = shape.head();
            float middle = severed.build().headMiddle();
            return LimbRagdoll.depth(turn, bend, pixel * (Math.max(-head.minX(), head.maxX()) + HAT_THICKNESS), pixel * (Math.max(-head.minZ(), head.maxZ()) + HAT_THICKNESS),
                    pixel * (middle - head.minY() + HAT_THICKNESS), pixel * (head.maxY() - middle + HAT_THICKNESS), false);
        }
        BodyShape.LimbBox box = shape.limb(limb);
        boolean bends = severed.bodyKind().bends();
        float layer = box.outer() == null ? 0.0F : Math.max(0.0F, box.outer().maxX() - box.x1());
        float at = bends ? box.jointY(limb) : (box.tearY(limb) + box.bottom()) / 2.0F;
        return LimbRagdoll.depth(turn, bend, pixel * ((box.x1() - box.x0()) / 2.0F + layer), pixel * ((box.z1() - box.z0()) / 2.0F + layer),
                pixel * (at - box.tearY(limb)), pixel * (box.bottom() - at + layer), bends);
    }

    /** Draws {@code piece} at its entity's place. */
    public static void draw(Piece piece, int light, PoseStack poseStack, DrawTarget target) {
        TornMesh mesh = TornMesh.of(piece.limb(), piece.shape(), piece.seed(), TornMesh.Part.SEVERED, piece.gore());
        poseStack.pushPose();
        Poses.rotate(poseStack, piece.orientation());
        // Model space, as the living entity renderer turns it: x and y flipped, the player's scale (times the body's).
        float modelScale = Limb.PIXEL * 16.0F * piece.scale();
        poseStack.scale(-modelScale, -modelScale, modelScale);
        Vector3fc place = place(mesh);
        poseStack.translate(-place.x() / 16.0F, -place.y() / 16.0F, -place.z() / 16.0F);
        mesh = mesh.seenFrom(poseStack.last().pose());
        int overlay = OverlayTexture.NO_OVERLAY;
        int tint = decayed(piece.gone());
        GoreQuads.Bend bend = piece.limb().isHead() ? GoreQuads.Bend.NONE : GoreQuads.Bend.at(mesh.jointY(), piece.bend(), piece.shape().limb(piece.limb()));
        RenderType body = RenderType.entityTranslucent(piece.texture());
        GoreQuads.drawClosed(target, poseStack, body, mesh.quads(TornMesh.Layer.SKIN), bend, tint, light, overlay);
        GoreQuads.draw(target, poseStack, body, mesh.quads(TornMesh.Layer.SLEEVE), bend, tint, light, overlay);
        GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(piece.shape().kind()).gore()), mesh.quads(TornMesh.Layer.BREAK), GoreQuads.Bend.NONE, tint, light, overlay);
        Embers.draw(target, poseStack, mesh, false, light, overlay);
        if (piece.gore()) {
            GoreQuads.drawClosed(target, poseStack, RenderType.entityCutoutNoCull(BloodLook.of(piece.shape().kind()).gore()), mesh.quads(TornMesh.Layer.GORE), GoreQuads.Bend.NONE, tint, light, overlay);
            StrandRenderer.draw(target, poseStack, BloodLook.of(piece.shape().kind()), mesh.strands(), sway(piece, place), tint, light, overlay);
        }
        poseStack.popPose();
    }

    /** What pulls on the strands of {@code piece}, in its own space: the world's down, its flight, the ground it lies on. */
    private static StrandRenderer.Sway sway(Piece piece, Vector3fc place) {
        Quaternionf toPiece = new Quaternionf(piece.orientation()).conjugate();
        Vector3f down = toPiece.transform(new Vector3f(0.0F, -1.0F, 0.0F)).mul(-1.0F, -1.0F, 1.0F);
        Vec3 drift = piece.drift().scale(-GoreTuning.STRAND_DRAG);
        Vector3f drag = toPiece.transform(new Vector3f((float) drift.x, (float) drift.y, (float) drift.z)).mul(-1.0F, -1.0F, 1.0F);
        float ground = Float.isNaN(piece.ground()) ? Float.NaN
                : down.dot(place) + piece.ground() / (Limb.PIXEL * piece.scale());
        return new StrandRenderer.Sway(down, drag, piece.time(), ground);
    }

    /** What the colours of a piece {@code gone} that far are multiplied by. */
    private static int decayed(float gone) {
        if (gone <= 0.0F) return GoreQuads.UNTINTED;
        int red = Math.round(255.0F * Mth.lerp(gone, 1.0F, 0.62F));
        int green = Math.round(255.0F * Mth.lerp(gone, 1.0F, 0.55F));
        int blue = Math.round(255.0F * Mth.lerp(gone, 1.0F, 0.50F));
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** How far the severed limb with entity id {@code entityId} is drawn above where it lies (blocks), its own among the limbs lying with it. */
    private static float lift(int entityId) {
        return LIFT + Math.floorMod(entityId, LIFT_STEPS) * LIFT_STEP;
    }

    /** The point of the piece {@code severed} is that is drawn at its place (its limb's own space, model pixels). */
    public static Vector3fc drawnPoint(SeveredLimb severed) {
        return place(TornMesh.of(severed.limb(), BodyLooks.of(severed.owner()).shape(), variant(severed.owner().hashCode(), severed.isSecond()), TornMesh.Part.SEVERED,
                ClientConfig.gore() && severed.bodyKind().bleeds()));
    }

    /** Of a body whose stumps are of the variant {@code seed}, its limbs' ({@code second}: the second leg of a spider's pair, torn its own way). */
    static int variant(int seed, boolean second) {
        return second ? ~seed : seed;
    }

    /** The middle of its joint, or its own. */
    private static Vector3fc place(TornMesh mesh) {
        Vector3fc center = mesh.center();
        return Float.isNaN(mesh.jointY()) ? center : new Vector3f(center.x(), mesh.jointY(), center.z());
    }

    /** {@code severed}, just thrown, goes on from where the client drew the limb last: its {@link #drawnPoint} at {@code at}, turned by {@code turn}. */
    public static void goOnFrom(SeveredLimb severed, Vec3 at, Quaternionfc turn, float partialTick) {
        severed.goOnFrom(at, turn, partialTick);
        severed.goOnFrom(at.add(at.subtract(place(severed, partialTick))), turn, partialTick);
    }
}
