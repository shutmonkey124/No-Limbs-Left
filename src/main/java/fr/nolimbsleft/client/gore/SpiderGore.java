package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.grab.LimbTear;
import fr.nolimbsleft.client.grab.SpiderPose;
import fr.nolimbsleft.client.mob.SpiderParts;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The wounds of a spider: what is left of its missing legs and head, and what is being torn off it. Its legs go sideways and its head
 * forwards, where all the gore is cut out of limbs that hang and a head that stands on its neck: each is read turned that way
 * ({@link SpiderBody#hanging}, {@link TurnedSkin}) and drawn turned back. So it is drawn as two bodies like any other
 * ({@link StumpRenderer.Body}), the first with one leg of each pair and the head, the second with the other legs. Called by each
 * generation's {@code SpiderModels}, the model posed.
 */
public final class SpiderGore {

    //? if >=26.1 {
    /*private static final RenderType EYES = net.minecraft.client.renderer.rendertype.RenderTypes.eyes(ResourceLocation.withDefaultNamespace("textures/entity/spider/spider_eyes.png"));
    *///?} elif >=1.21 {
    private static final RenderType EYES = RenderType.eyes(ResourceLocation.withDefaultNamespace("textures/entity/spider_eyes.png"));
    //?} else {
    /*private static final RenderType EYES = RenderType.eyes(new ResourceLocation("textures/entity/spider_eyes.png"));
    *///?}

    /** By the model's head part. */
    private static final Map<ModelPart, BodyShape> SHAPES = new WeakHashMap<>();

    /** How a spider is drawn this frame, its model aside: {@code seed} picks its wounds, {@code weight} is how much a grab has it. */
    public record Look(ResourceLocation texture, boolean gore, int seed, int light, int overlay, float weight,
                       @Nullable DrawnBody.Lying lying) {}

    private SpiderGore() {}

    // --- Its shape ---

    /** The shape of the spider whose model's parts are {@code parts}, its limbs hanging, its head on its neck. */
    public static BodyShape shape(SpiderParts parts) {
        return SHAPES.computeIfAbsent(parts.head(), head -> read(parts));
    }

    private static BodyShape read(SpiderParts parts) {
        Map<Limb, BodyShape.LimbBox> limbs = new EnumMap<>(Limb.class);
        Map<Limb, Vector3fc> pivots = new EnumMap<>(Limb.class);
        for (Limb pair : Limb.LIMBS) {
            int leg = SpiderBody.leg(pair, false);
            SkinMap skin = TurnedSkin.of(CubeSkin.of(ModelShapes.firstCube(parts.legs()[leg])), SpiderBody.hanging(pair));
            limbs.put(pair, new BodyShape.LimbBox(skin.minX(), skin.maxX(), skin.minZ(), skin.maxZ(), skin.minY(), skin.maxY(), skin, null));
            pivots.put(pair, SpiderBody.hip(leg));
        }
        pivots.put(Limb.HEAD, SpiderBody.NECK);
        ModelPart.Cube thorax = ModelShapes.firstCube(parts.thorax());
        Matrix4f standing = new Matrix4f().rotation(new Quaternionf(SpiderBody.hanging(Limb.HEAD)).conjugate());
        return new BodyShape(limbs, TurnedSkin.of(CubeSkin.of(ModelShapes.firstCube(parts.head())), SpiderBody.hanging(Limb.HEAD)), null,
                ModelShapes.quads(parts.head(), standing), thorax.maxX, thorax.maxZ, 0.0F, BodyKind.CHITIN, pivots);
    }

    /** A box's texture map, its space turned: what is {@code turn}ed into the part's own. Only by quarter turns. */
    private record TurnedSkin(SkinMap skin, Quaternionfc turn, Vector3f min, Vector3f max) implements SkinMap {

        static SkinMap of(SkinMap skin, Quaternionfc turn) {
            Quaternionf back = new Quaternionf(turn).conjugate();
            Vector3f a = rounded(back.transform(new Vector3f(skin.minX(), skin.minY(), skin.minZ())));
            Vector3f b = rounded(back.transform(new Vector3f(skin.maxX(), skin.maxY(), skin.maxZ())));
            return new TurnedSkin(skin, turn, new Vector3f(a).min(b), new Vector3f(a).max(b));
        }

        /** A quarter turn is not exact: its boxes lie on the texels' grid all the same. */
        private static Vector3f rounded(Vector3f v) {
            return v.mul(16.0F).round().div(16.0F);
        }

        @Override
        public float minX() {
            return min.x;
        }

        @Override
        public float minY() {
            return min.y;
        }

        @Override
        public float minZ() {
            return min.z;
        }

        @Override
        public float maxX() {
            return max.x;
        }

        @Override
        public float maxY() {
            return max.y;
        }

        @Override
        public float maxZ() {
            return max.z;
        }

        @Override
        public float textureWidth() {
            return skin.textureWidth();
        }

        @Override
        public float textureHeight() {
            return skin.textureHeight();
        }

        @Override
        public float[] uv(Direction direction, float x, float y, float z) {
            Vector3f at = turn.transform(new Vector3f(x, y, z));
            Vector3f out = turn.transform(new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ()));
            Direction own = direction;
            float nearest = 0.5F;
            for (Direction side : Direction.values()) {
                if (out.dot(side.getStepX(), side.getStepY(), side.getStepZ()) > nearest) own = side;
            }
            float[] uv = skin.uv(own, at.x, at.y, at.z);
            return new float[] {Math.round(uv[0] * 256.0F) / 256.0F, Math.round(uv[1] * 256.0F) / 256.0F};
        }
    }

    // --- Drawing ---

    /** Whether {@code leg} is on a spider that has the pairs {@code present}, held as {@code pose} has it (null: not held). */
    public static boolean isOn(int leg, Predicate<Limb> present, @Nullable SpiderPose pose) {
        boolean pair = present.test(SpiderBody.pair(leg));
        return pose == null ? pair : pose.isOn(leg, pair);
    }

    /** Draws the wounds of the spider whose model, posed, is made of {@code parts}; {@code present}: what the server says it has. */
    public static void draw(SpiderParts parts, Look look, Predicate<Limb> present, @Nullable SpiderPose pose, PoseStack poseStack, DrawTarget target) {
        BodyShape shape = shape(parts);
        ModelPart head = hanging(parts.head(), SpiderBody.hanging(Limb.HEAD));
        ModelPart neck = new ModelPart(List.of(), Map.of());
        neck.setPos(SpiderBody.NECK.x(), SpiderBody.NECK.y(), SpiderBody.NECK.z());
        turn(neck, new Quaternionf(SpiderBody.hanging(Limb.HEAD)));
        boolean headOn = present.test(Limb.HEAD);
        for (boolean second : new boolean[] {false, true}) {
            Function<Limb, ModelPart> hanging = limb -> limb.isHead() ? head
                    : hanging(parts.legs()[SpiderBody.leg(limb, second)], SpiderBody.hanging(limb));
            StumpRenderer.Body body = new StumpRenderer.Body(parts.root(), neck, hanging, shape, look.texture(), limb -> false, look.gore(),
                    SeveredLimbDrawing.variant(look.seed(), second), look.light(), look.overlay(), 1.0F, look.weight() > 0.0F, look.lying());
            Predicate<Limb> on = limb -> limb.isHead() ? second || headOn : isOn(SpiderBody.leg(limb, second), present, pose);
            StumpRenderer.draw(body, true, on, poseStack, target);
            if (pose == null) continue;
            LimbTear tear = pose.openTear(second);
            if (tear != null) LimbTearRenderer.draw(body, tear, on.test(tear.limb()), look.weight(), poseStack, target);
            HeadTear headTear = second ? null : pose.headTear();
            if (headTear == null) continue;
            NeckTearRenderer.draw(body, headTear, headOn, pulled(parts.head(), look.weight()), poseStack, target);
        }
    }

    /** A part that hangs as the gore has it, where the model's own {@code part} is, as {@code hanging} turns the one into the other. */
    private static ModelPart hanging(ModelPart part, Quaternionfc hanging) {
        ModelPart turned = new ModelPart(List.of(), Map.of());
        turned.setPos(part.x, part.y, part.z);
        turn(turned, new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).mul(hanging));
        return turned;
    }

    private static void turn(ModelPart part, Quaternionf turn) {
        Vector3f angles = turn.getEulerAnglesZYX(new Vector3f());
        part.setRotation(angles.x, angles.y, angles.z);
    }

    /** How far the {@code head} is pulled off its neck, along it (y) and across; null: not at all. */
    @Nullable
    private static Vector3f pulled(ModelPart head, float weight) {
        Vector3f pulled = new Vector3f(head.x, head.y, head.z).sub(SpiderBody.NECK);
        new Quaternionf(SpiderBody.hanging(Limb.HEAD)).conjugate().transform(pulled);
        return weight <= 0.0F || pulled.y >= 0.0F ? null : pulled;
    }

    /** The eyes of a torn-off head, still glowing ({@code SpiderEyesLayer} has them on the body). */
    static void eyes(BodyShape shape, PoseStack poseStack, DrawTarget target, int light, int overlay) {
        if (shape.headModel() != null) GoreQuads.drawClosed(target, poseStack, EYES, shape.headModel(), light, overlay);
    }

    // --- Where it bleeds ---

    /**
     * Where the wound of the first or {@code second} leg of {@code pair}, or of the head, is, and which way it opens ({@code direction} filled in,
     * if not null); {@code toWorld} places the model.
     */
    static Vec3 wound(Limb pair, boolean second, Function<Vector3fc, Vec3> toWorld, @Nullable Vector3f direction) {
        Vector3f at;
        Vector3f out;
        if (pair.isHead()) {
            out = new Vector3f(0.0F, 0.0F, -1.0F);
            at = new Vector3f(SpiderBody.NECK).add(new Vector3f(out).mul(GoreTuning.NECK_STUMP));
        } else {
            int leg = SpiderBody.leg(pair, second);
            out = SpiderBody.turn(leg, SpiderBody.angles(leg, SpiderBody.restBack(leg), SpiderBody.restDown(leg))).transform(new Vector3f(0.0F, 1.0F, 0.0F));
            at = new Vector3f(out).mul(pair.tearY() + 1.5F).add(SpiderBody.hip(leg));
        }
        Vec3 place = toWorld.apply(at);
        if (direction != null) {
            Vec3 open = toWorld.apply(new Vector3f(at).add(out)).subtract(place).normalize();
            direction.set((float) open.x, (float) open.y, (float) open.z);
        }
        return place;
    }
}
