package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.gore.GoreFaces.SkinBox;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The boxes of a body the gore is cut out of ({@link TornMesh}, {@link SpineMesh}): each limb's, in its
 * own space (model pixels, y down from its pivot) with its place in the texture, the head's and its hat's,
 * and for a mob the head's whole model (snout, ears, nose: what a severed head shows). A player's are
 * vanilla's player model ({@link #player}); a mob's are read from its model ({@link ModelShapes}),
 * one per model, so that the same model always gives the same shape (the meshes are cached by it).
 * A baby's is {@link #scaled} to a grown body's size, its gore then drawn smaller with it.
 */
public final class BodyShape {

    /**
     * A limb's box (its outer layer around it, if the body has one): across x from {@code x0} to
     * {@code x1}, z from {@code z0} to {@code z1}, down from {@code top} (the shoulder or hip) to
     * {@code bottom} (the hand or foot).
     */
    public record LimbBox(float x0, float x1, float z0, float z1, float top, float bottom, SkinMap skin, @Nullable SkinMap outer) {

        /**
         * Where {@code limb} gives way when torn off: as far down from its top as a player's ({@link Limb#tearY}),
         * or as far in proportion on a limb shorter than a player's.
         */
        public float tearY(Limb limb) {
            float length = bottom - top;
            return top + (limb.tearY() - limb.topY()) * Math.min(1.0F, length / PLAYER_LIMB_LENGTH);
        }

        /** Where {@code limb} bends: as far down as a player's elbow or knee, in proportion. */
        public float jointY(Limb limb) {
            return BodyShape.jointY(limb, top, bottom);
        }

        private LimbBox scaled(float factor) {
            return new LimbBox(x0 * factor, x1 * factor, z0 * factor, z1 * factor, top * factor, bottom * factor, ScaledSkin.of(skin, factor),
                    outer == null ? null : ScaledSkin.of(outer, factor));
        }
    }

    /** A box's texture map, the box grown {@code factor} times about its part's pivot. */
    private record ScaledSkin(SkinMap skin, float factor) implements SkinMap {

        static SkinMap of(SkinMap skin, float factor) {
            return factor == 1.0F ? skin : new ScaledSkin(skin, factor);
        }

        @Override
        public float minX() {
            return skin.minX() * factor;
        }

        @Override
        public float minY() {
            return skin.minY() * factor;
        }

        @Override
        public float minZ() {
            return skin.minZ() * factor;
        }

        @Override
        public float maxX() {
            return skin.maxX() * factor;
        }

        @Override
        public float maxY() {
            return skin.maxY() * factor;
        }

        @Override
        public float maxZ() {
            return skin.maxZ() * factor;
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
            return skin.uv(direction, x / factor, y / factor, z / factor);
        }

        @Override
        public float seam() {
            return skin.seam() * factor;
        }

        @Override
        public float[] uv(Direction direction, float x, float y, float z, float within) {
            return skin.uv(direction, x / factor, y / factor, z / factor, within / factor);
        }
    }

    /**
     * A skull's texture map: its underside, whose texels colour the neck and the spine, is see-through in a
     * skeleton's texture; the crown's are read instead.
     */
    private record SkullSkin(SkinMap skin) implements SkinMap {

        static SkinMap of(SkinMap skin) {
            return skin instanceof SkullSkin ? skin : new SkullSkin(skin);
        }

        @Override
        public float minX() {
            return skin.minX();
        }

        @Override
        public float minY() {
            return skin.minY();
        }

        @Override
        public float minZ() {
            return skin.minZ();
        }

        @Override
        public float maxX() {
            return skin.maxX();
        }

        @Override
        public float maxY() {
            return skin.maxY();
        }

        @Override
        public float maxZ() {
            return skin.maxZ();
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
            return skin.uv(direction == Direction.UP ? Direction.DOWN : direction, x, y, z);
        }
    }

    /** How much a {@link #scaled} shape's body and head are grown. */
    private record Scale(float body, float head) {}

    private static final float PLAYER_LIMB_LENGTH = 12.0F;
    private static final float SHELL = 0.25F;

    private static final BodyShape PLAYER_WIDE = buildPlayer(false);
    private static final BodyShape PLAYER_SLIM = buildPlayer(true);

    private final Map<Limb, LimbBox> limbs;
    private final SkinMap head;
    @Nullable
    private final SkinMap hat;
    @Nullable
    private final List<TornMesh.Quad> headModel;
    // A GeckoLib limb can have multiple bones, ornaments and non-box UVs.
    final Map<Limb, List<TornMesh.Quad>> segments = new EnumMap<>(Limb.class);
    private float crown = Float.NaN;
    private final float torsoHalfWidth;
    private final float torsoHalfDepth;
    private final float torsoTop;
    private final BodyKind kind;
    /** Where each part hangs in the model (model pixels): a player's, unless the model says otherwise. */
    private final Map<Limb, Vector3fc> pivots;
    /** This shape {@link #scaled} or {@link #of} another kind, kept: the meshes cut from a shape are cached by it. */
    private final Map<Scale, BodyShape> scaled = new HashMap<>();
    private final Map<BodyKind, BodyShape> ofKind = new EnumMap<>(BodyKind.class);

    public BodyShape(Map<Limb, LimbBox> limbs, SkinMap head, @Nullable SkinMap hat, @Nullable List<TornMesh.Quad> headModel,
                     float torsoHalfWidth, float torsoHalfDepth, float torsoTop, BodyKind kind, Map<Limb, Vector3fc> pivots) {
        this.limbs = new EnumMap<>(limbs);
        this.head = head;
        this.hat = hat;
        this.headModel = headModel;
        this.torsoHalfWidth = torsoHalfWidth;
        this.torsoHalfDepth = torsoHalfDepth;
        this.torsoTop = torsoTop;
        this.kind = kind;
        this.pivots = pivots;
    }

    /** A player's body, with slim (3 pixels) or wide (4 pixels) arms. */
    public static BodyShape player(boolean slim) {
        return slim ? PLAYER_SLIM : PLAYER_WIDE;
    }

    private static BodyShape buildPlayer(boolean slim) {
        Map<Limb, LimbBox> limbs = new EnumMap<>(Limb.class);
        for (Limb limb : Limb.LIMBS) {
            float width = limb.isArm() && slim ? 3.0F : 4.0F;
            float x0 = limb.isArm() ? (limb.isRight() ? 1.0F - width : -1.0F) : -2.0F;
            float x1 = x0 + width;
            float top = limb.topY();
            float bottom = top + PLAYER_LIMB_LENGTH;
            int[] skinUv = skinOrigin(limb, false);
            int[] sleeveUv = skinOrigin(limb, true);
            SkinBox skin = new SkinBox(x0, top, -2.0F, x1, bottom, 2.0F, skinUv[0], skinUv[1], width, PLAYER_LIMB_LENGTH, 4.0F);
            SkinBox sleeve = new SkinBox(x0 - SHELL, top - SHELL, -2.0F - SHELL, x1 + SHELL, bottom + SHELL, 2.0F + SHELL,
                    sleeveUv[0], sleeveUv[1], width, PLAYER_LIMB_LENGTH, 4.0F);
            limbs.put(limb, new LimbBox(x0, x1, -2.0F, 2.0F, top, bottom, skin, sleeve));
        }
        return new BodyShape(limbs, new SkinBox(-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F, 0, 0, 8.0F, 8.0F, 8.0F),
                new SkinBox(-4.5F, -8.5F, -4.5F, 4.5F, 0.5F, 4.5F, 32, 0, 8.0F, 8.0F, 8.0F), null, 4.0F, 2.0F, 0.0F, BodyKind.FLESH, Map.of());
    }

    /**
     * This shape with its torso and limbs grown {@code body} times and its head {@code head} times, each
     * about its pivot: a baby's, as big as a grown body's, so that its gore (bone, flesh, neck: as thick
     * as a grown body's) is cut to scale before being drawn as small as the baby.
     */
    public BodyShape scaled(float body, float head) {
        if (body == 1.0F && head == 1.0F) return this;
        return scaled.computeIfAbsent(new Scale(body, head), scale -> {
            Map<Limb, LimbBox> grown = new EnumMap<>(Limb.class);
            limbs.forEach((limb, box) -> grown.put(limb, box.scaled(body)));
            List<TornMesh.Quad> grownHead = headModel == null ? null : headModel.stream().map(quad -> quad.scaled(head)).toList();
            return new BodyShape(grown, ScaledSkin.of(this.head, head), hat == null ? null : ScaledSkin.of(hat, head), grownHead,
                    torsoHalfWidth * body, torsoHalfDepth * body, torsoTop * body, kind, pivots);
        });
    }

    /** This shape, made of {@code kind}: what it breaks into when torn. */
    public BodyShape of(BodyKind kind) {
        if (kind == this.kind) return this;
        return ofKind.computeIfAbsent(kind, other -> new BodyShape(limbs, other == BodyKind.BONE ? SkullSkin.of(head) : head, hat, headModel,
                torsoHalfWidth, torsoHalfDepth, torsoTop, other, pivots));
    }

    /** Whether {@code limb} hangs from a shoulder: beside the torso, one of its sides against it. */
    boolean hasShoulder(Limb limb) {
        return limb.isArm() && kind != BodyKind.CHITIN;
    }

    /** Share of a missing limb's swing its stump still follows: all of it for a spider, which goes on walking on them. */
    float stumpSwing() {
        return kind == BodyKind.CHITIN ? 1.0F : GoreTuning.STUMP_SWING;
    }

    /** Where {@code limb} hangs in the model, at rest (model pixels). */
    public Vector3fc pivot(Limb limb) {
        return pivots.getOrDefault(limb, limb.pivot());
    }

    /** What the body is made of. */
    public BodyKind kind() {
        return kind;
    }

    /** Where the limb's box (or its outer layer's) starts in the 64 by 64 skin. */
    private static int[] skinOrigin(Limb limb, boolean outer) {
        return switch (limb) {
            case RIGHT_ARM -> outer ? new int[] {40, 32} : new int[] {40, 16};
            case LEFT_ARM -> outer ? new int[] {48, 48} : new int[] {32, 48};
            case RIGHT_LEG -> outer ? new int[] {0, 32} : new int[] {0, 16};
            case LEFT_LEG -> outer ? new int[] {0, 48} : new int[] {16, 48};
            case HEAD -> throw new IllegalArgumentException("the head is not a limb's box");
        };
    }

    public LimbBox limb(Limb limb) {
        LimbBox box = limbs.get(limb);
        if (box == null) throw new IllegalArgumentException("not a limb: " + limb);
        return box;
    }

    /** The head's main box: what a neck is coloured from (its underside, the chin) and a severed head's cube. */
    public SkinMap head() {
        return head;
    }

    @Nullable
    public SkinMap hat() {
        return hat;
    }

    /** A mob's head as its model draws it, every box (in the head's space); null for a player's (its {@link #head} and {@link #hat}). */
    @Nullable
    public List<TornMesh.Quad> headModel() {
        return headModel;
    }

    /** The top of the head and all it has on (hat, ears), from the neck. */
    public float crown() {
        if (Float.isNaN(crown)) {
            crown = head.minY();
            if (headModel != null) for (TornMesh.Quad quad : headModel) for (float[] c : quad.corners()) crown = Math.min(crown, c[1]);
        }
        return crown;
    }

    /** Where {@code limb}, its box from {@code top} down to {@code bottom}, bends: as far down as a player's elbow or knee, in proportion. */
    public static float jointY(Limb limb, float top, float bottom) {
        return top + (limb.jointY() - limb.topY()) * (bottom - top) / PLAYER_LIMB_LENGTH;
    }

    /** Where a torso, its box from {@code top} down to {@code bottom}, bends. */
    public static float waistY(float top, float bottom) {
        return top + LimbTuning.WAIST * (bottom - top);
    }

    /** Half the torso's width (model pixels): where blood runs down its sides. */
    public float torsoHalfWidth() {
        return torsoHalfWidth;
    }

    /** Half the torso from chest to back (model pixels): how high a body lying down is. */
    public float torsoHalfDepth() {
        return torsoHalfDepth;
    }

    /** How far behind the middle of the torso the neck stands (model pixels): over it, but on an iron golem. */
    public float neckZ() {
        return kind == BodyKind.IRON ? pivot(Limb.HEAD).z() : 0.0F;
    }

    /** Where the torso's box starts above its pivot (model pixels, y down; 0 for a player's): what the neck stands on. */
    public float torsoTop() {
        return torsoTop;
    }

    /** How wide the neck is: a player's, an iron golem's wider, or half a narrow head (an armour stand's stick). */
    public float neckWidth() {
        if (kind == BodyKind.IRON) return GoreTuning.IRON_NECK_WIDTH;
        return Math.min(GoreTuning.NECK_WIDTH, (head.maxX() - head.minX()) / 2.0F);
    }
}
