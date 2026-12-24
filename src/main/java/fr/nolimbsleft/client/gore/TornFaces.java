package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.limb.Limb;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

/**
 * The faces a {@link TornMesh} is built of ({@link TornMeshBuilder}), in a frame that runs along the piece:
 * {@code t} (model pixels) from its kept end towards the tear, whichever way that is in the model, and
 * each side of the limb named from there. Each face gets its texels (the body's, or a gore tile's), its
 * shade and its normal.
 */
abstract class TornFaces {

    /** The six sides of a box, named along the limb: towards the tear, towards the kept end, and around. */
    enum Side {
        END, BASE, X_MIN, X_MAX, Z_MIN, Z_MAX;

        boolean isAlongZ() {
            return this == X_MIN || this == X_MAX;
        }
    }

    /** What a face shows. */
    enum Look {
        SKIN,
        SLEEVE,
        /** The cloth's cut edge and back: the texels of its outer face along the edge. */
        SLEEVE_EDGE,
        /** Inside, without gore: the skin's texels from the face's own direction (the limb's top for ends), darker. */
        PLAIN,
        GORE,
        /** Inside a broken bone or stick, over the plain face. */
        BREAK,
        /** What glows inside. */
        GLOW
    }

    static final Side[] AROUND = {Side.X_MIN, Side.X_MAX, Side.Z_MIN, Side.Z_MAX};
    /** The columns' width: half a skin pixel. */
    static final float CELL = 0.5F;
    /** How far the outer layer stands off the limb (vanilla's {@code CubeDeformation} of 0.25). */
    static final float SHELL = 0.25F;
    static final float INSIDE_SHADE = 0.8F;
    private static final float PLAIN_INSIDE_SHADE = 0.6F;
    private static final float PLAIN_END_SHADE = 0.72F;
    /** How far the gore's lighting normals are tilted upwards. */
    private static final float WET_LIFT = 1.2F;
    /** The same for a bloodless inside, dry. */
    private static final float PLAIN_LIFT = 0.7F;
    static final int UNSTAINED = 0xFFFFFF;

    final Limb limb;
    final boolean head;
    /** Whether the piece goes down (+y) from its kept end to the tear: a limb's stump, a head's neck. */
    final boolean downward;
    /** What the shape is drawn from. */
    final RandomSource random;
    /** What the texels are picked with: apart, so that the shape is the same however many faces it is made of. */
    private final RandomSource paint;
    float x0;
    float x1;
    float z0;
    float z1;
    float top;
    float bottom;
    SkinMap skin;
    /** The outer layer, if the body has one on this limb. */
    SkinMap sleeve;
    /** How far along the piece its elbow or knee is, or not a number. */
    float jointT = Float.NaN;
    TornMesh mesh;
    /** Which layer the raw side of a curling strip is in: {@link TornMesh.Layer#BREAK}, shown without gore too, if it is nothing red. */
    TornMesh.Layer wounds = TornMesh.Layer.GORE;
    /** What the body's texels are multiplied by for the faces that follow (RGB): blood soaked into them. */
    int stain = UNSTAINED;

    /** The normal of the faces that follow, if not their own: a rounded thing made of blocks is lit as round. */
    Vector3f smooth;

    TornFaces(Limb limb, boolean downward, RandomSource random) {
        this.limb = limb;
        this.head = limb.isHead();
        this.downward = downward;
        this.random = random;
        this.paint = RandomSource.create(random.nextLong());
    }

    /** Height in the model of the point {@code t} along the piece. */
    final float y(float t) {
        return downward ? top + t : bottom - t;
    }

    // --- Boxes ---

    /** A whole box of gore: its sides of one material, its torn end of another. */
    final void box(float xa, float xb, float ta, float tb, float za, float zb, GoreMaterial sides, GoreMaterial end, float shade) {
        boxFace(Side.END, xa, xb, ta, tb, za, zb, Look.GORE, end, null, shade);
        boxFace(Side.BASE, xa, xb, ta, tb, za, zb, Look.GORE, sides, null, shade * INSIDE_SHADE);
        for (Side side : AROUND) boxFace(side, xa, xb, ta, tb, za, zb, Look.GORE, sides, null, shade);
    }

    /** The face of a box on {@code side}: its sides span {@code ta}-{@code tb} (cut at the joint, to bend, and at the texture's seam), its ends lie at one of them. */
    final void boxFace(Side side, float xa, float xb, float ta, float tb, float za, float zb, Look look, GoreMaterial material, Direction from,
                       float shade) {
        if (side != Side.END && side != Side.BASE && jointT > ta && jointT < tb) {
            boxFace(side, xa, xb, ta, jointT, za, zb, look, material, from, shade);
            boxFace(side, xa, xb, jointT, tb, za, zb, look, material, from, shade);
            return;
        }
        float seamT = head || look != Look.SKIN && look != Look.PLAIN ? Float.NaN : downward ? skin.seam() - top : bottom - skin.seam();
        if (side != Side.END && side != Side.BASE && seamT > ta && seamT < tb) {
            boxFace(side, xa, xb, ta, seamT, za, zb, look, material, from, shade);
            boxFace(side, xa, xb, seamT, tb, za, zb, look, material, from, shade);
            return;
        }
        switch (side) {
            case END -> face(side, xa, xb, tb, tb, za, zb, look, material, from, shade);
            case BASE -> face(side, xa, xb, ta, ta, za, zb, look, material, from, shade);
            case X_MIN -> face(side, xa, xa, ta, tb, za, zb, look, material, from, shade);
            case X_MAX -> face(side, xb, xb, ta, tb, za, zb, look, material, from, shade);
            case Z_MIN -> face(side, xa, xb, ta, tb, za, za, look, material, from, shade);
            case Z_MAX -> face(side, xa, xb, ta, tb, zb, zb, look, material, from, shade);
        }
    }

    /**
     * One face, given along the limb ({@code ta}-{@code tb}: from the kept end towards the tear, equal
     * for an end), turned into the limb's space and the corner order of a vanilla box's face.
     *
     * @param from for the cloth's cut edge, the outer face whose texels it shows
     */
    final void face(Side side, float xa, float xb, float ta, float tb, float za, float zb, Look look, GoreMaterial material, Direction from,
                    float shade) {
        if (tb < ta || side != Side.END && side != Side.BASE && tb - ta < 1.0E-4F) return;
        Direction direction = facing(side);
        float[][] corners = GoreFaces.corners(direction, xa, xb, Math.min(y(ta), y(tb)), Math.max(y(ta), y(tb)), za, zb);
        TornMesh.Layer layer = TornMesh.Layer.SKIN;
        float tint = shade;
        switch (look) {
            // The neck has no skin of its own: the chin's, the head's underside.
            case SKIN -> GoreFaces.skinUv(corners, skin, head ? Direction.UP : direction, Float.NaN);
            case SLEEVE -> {
                layer = TornMesh.Layer.SLEEVE;
                GoreFaces.skinUv(corners, sleeve, direction, Float.NaN);
            }
            case SLEEVE_EDGE -> {
                layer = TornMesh.Layer.SLEEVE;
                GoreFaces.skinUv(corners, sleeve, from, y(Math.max(-SHELL, tb - 0.05F)));
            }
            case PLAIN -> {
                boolean end = direction.getAxis() == Direction.Axis.Y;
                GoreFaces.skinUv(corners, skin, head ? Direction.UP : end ? Direction.DOWN : direction, Float.NaN);
                tint *= end ? PLAIN_END_SHADE : PLAIN_INSIDE_SHADE;
            }
            case GORE, BREAK, GLOW -> {
                layer = look == Look.GORE ? TornMesh.Layer.GORE : look == Look.BREAK ? TornMesh.Layer.BREAK : TornMesh.Layer.GLOW;
                if (material.hasGrain()) grainUv(corners, side, material, tb);
                else GoreFaces.goreUv(corners, direction, material, paint);
                tint *= 0.94F + 0.06F * paint.nextFloat();
            }
        }
        Vector3f normal = new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        if (smooth != null) normal.set(smooth);
        if (look == Look.PLAIN) normal.add(0.0F, -PLAIN_LIFT, 0.0F).normalize();
        add(layer, corners, normal, tint);
    }

    /** Where in its tile the bundle now being built has its grain (texels): the same over all its faces, so that it runs on. */
    int grain;

    /**
     * Texels of a material with a grain, run on from face to face: along the piece, the tile's bottom (its
     * bloody end) at {@code end}; around it and across its end, one texel after another.
     */
    private void grainUv(float[][] corners, Side side, GoreMaterial material, float end) {
        float density = GoreTuning.GORE_TEXELS_PER_PIXEL;
        boolean across = side == Side.END || side == Side.BASE;
        float minS = Float.MAX_VALUE;
        float minT = Float.MAX_VALUE;
        for (float[] c : corners) {
            minS = Math.min(minS, side.isAlongZ() ? c[2] : c[0]);
            minT = Math.min(minT, c[2]);
        }
        float startS = Math.floorMod(Math.round(minS * density) + grain, material.width() - 1);
        float startT = Math.floorMod(Math.round(minT * density) + grain * 5, material.height() - 1);
        for (float[] c : corners) {
            float s = startS + ((side.isAlongZ() ? c[2] : c[0]) - minS) * density;
            float t = across ? startT + (c[2] - minT) * density : material.height() - Math.abs(y(end) - c[1]) * density;
            c[3] = (material.u() + Math.min(s, material.width())) / GoreMaterial.TEXTURE_SIZE;
            c[4] = (material.v() + Math.max(0.0F, Math.min(t, material.height()))) / GoreMaterial.TEXTURE_SIZE;
        }
    }

    private void add(TornMesh.Layer layer, float[][] corners, Vector3f normal, float shade) {
        float[][] wound = GoreFaces.wound(corners, normal);
        // Wet flesh catches the light: lit as if turned partly upwards (y is down here), so the torn end of a
        // stump, which faces the ground, is not left in the dark.
        if (layer == TornMesh.Layer.GORE || layer == TornMesh.Layer.BREAK) normal.add(0.0F, -WET_LIFT, 0.0F).normalize();
        int color = layer == TornMesh.Layer.GORE || layer == TornMesh.Layer.BREAK || layer == TornMesh.Layer.GLOW || stain == UNSTAINED ? GoreFaces.grey(shade) : GoreFaces.tint(stain, shade);
        mesh.quads(layer).add(new TornMesh.Quad(wound, normal, color));
    }

    // --- Curling strips ---

    /**
     * A strip torn loose from {@code side}, from {@code acrossA} to {@code acrossB} along it, rooted at
     * {@code root}, {@code out} off the limb's side and {@code thick}: {@code segments} pieces {@code step} long,
     * each turned {@code curl} radians further out than the one before (the first by {@code lean}). Its
     * outside in the texels it had on the limb, its inside {@code inside} (null: the same texels, darker); {@link Look#BREAK}: all of it {@code inside}.
     */
    final void strip(Side side, float acrossA, float acrossB, float root, float out, float thick, int segments, float step, float lean, float curl,
                     Look look, GoreMaterial inside) {
        float[] o = new float[segments + 1];
        float[] t = new float[segments + 1];
        float[] turn = new float[segments + 1];
        o[0] = out;
        t[0] = root;
        turn[0] = lean;
        for (int i = 0; i < segments; i++) {
            float angle = lean + curl * i;
            o[i + 1] = o[i] + (float) Math.sin(angle) * step;
            t[i + 1] = t[i] + (float) Math.cos(angle) * step;
            turn[i + 1] = i + 1 < segments ? angle + curl / 2.0F : angle;
        }
        float[] innerO = new float[segments + 1];
        float[] innerT = new float[segments + 1];
        for (int i = 0; i <= segments; i++) {
            innerO[i] = o[i] - (float) Math.cos(turn[i]) * thick;
            innerT[i] = t[i] + (float) Math.sin(turn[i]) * thick;
        }
        for (int i = 0; i < segments; i++) {
            float flatA = root + step * i;
            float flatB = flatA + step;
            float angle = lean + curl * i;
            float no = (float) Math.cos(angle);
            float nt = -(float) Math.sin(angle);
            float shade = 1.0F - 0.05F * i;
            stripFace(side, acrossA, acrossB, o[i], t[i], o[i + 1], t[i + 1], flatA, flatB, look, look == Look.BREAK ? inside : null, no, nt, 0.0F, shade);
            stripFace(side, acrossA, acrossB, innerO[i], innerT[i], innerO[i + 1], innerT[i + 1], flatA, flatB, look, inside, -no, -nt, 0.0F, INSIDE_SHADE);
            for (int edge = 0; edge < 2; edge++) {
                float across = edge == 0 ? acrossA : acrossB;
                float[][] corners = {point(side, across, o[i], t[i]), point(side, across, innerO[i], innerT[i]),
                        point(side, across, innerO[i + 1], innerT[i + 1]), point(side, across, o[i + 1], t[i + 1])};
                stripUv(side, corners, across, flatA, flatB, look, inside);
                add(layerOf(look, inside), corners, normal(side, 0.0F, 0.0F, edge == 0 ? -1.0F : 1.0F), INSIDE_SHADE);
            }
        }
        float[][] corners = {point(side, acrossA, o[segments], t[segments]), point(side, acrossA, innerO[segments], innerT[segments]),
                point(side, acrossB, innerO[segments], innerT[segments]), point(side, acrossB, o[segments], t[segments])};
        stripUv(side, corners, (acrossA + acrossB) / 2, root + step * segments - 0.1F, root + step * segments, look, inside);
        add(layerOf(look, inside), corners, normal(side, (float) Math.sin(turn[segments]), (float) Math.cos(turn[segments]), 0.0F), 1.0F);
    }

    private void stripFace(Side side, float a, float b, float oa, float ta, float ob, float tb, float flatA, float flatB, Look look, GoreMaterial inside,
                           float normalOut, float normalT, float normalAcross, float shade) {
        // The texels it had on the limb: read from where it was, flat.
        float[][] flat = {point(side, a, 0.0F, flatA), point(side, b, 0.0F, flatA), point(side, b, 0.0F, flatB), point(side, a, 0.0F, flatB)};
        if (inside != null) GoreFaces.goreUv(flat, facing(side), inside, paint);
        else GoreFaces.skinUv(flat, look == Look.SLEEVE ? sleeve : skin, head ? Direction.UP : facing(side), Float.NaN);
        float[][] corners = {point(side, a, oa, ta), point(side, b, oa, ta), point(side, b, ob, tb), point(side, a, ob, tb)};
        for (int i = 0; i < 4; i++) {
            corners[i][3] = flat[i][3];
            corners[i][4] = flat[i][4];
        }
        add(layerOf(look, inside), corners, normal(side, normalOut, normalT, normalAcross), shade);
    }

    /** The strip's cut edges: a line of its texels at {@code across}, from {@code flatA} to {@code flatB}. */
    private void stripUv(Side side, float[][] corners, float across, float flatA, float flatB, Look look, GoreMaterial inside) {
        if (inside != null) {
            GoreFaces.goreUv(corners, facing(side), inside, paint);
            return;
        }
        float[][] flat = {point(side, across, 0.0F, flatA), point(side, across, 0.0F, flatA), point(side, across, 0.0F, flatB), point(side, across, 0.0F, flatB)};
        GoreFaces.skinUv(flat, look == Look.SLEEVE ? sleeve : skin, head ? Direction.UP : facing(side), Float.NaN);
        for (int i = 0; i < 4; i++) {
            corners[i][3] = flat[i][3];
            corners[i][4] = flat[i][4];
        }
    }

    private TornMesh.Layer layerOf(Look look, GoreMaterial inside) {
        return inside != null ? wounds : look == Look.SLEEVE ? TornMesh.Layer.SLEEVE : TornMesh.Layer.SKIN;
    }

    /** The point {@code across} along {@code side}, {@code out} off it, {@code t} along the piece; its texels left to fill. */
    final float[] point(Side side, float across, float out, float t) {
        return switch (side) {
            case X_MIN -> new float[] {x0 - out, y(t), across, 0, 0};
            case X_MAX -> new float[] {x1 + out, y(t), across, 0, 0};
            case Z_MIN -> new float[] {across, y(t), z0 - out, 0, 0};
            case Z_MAX -> new float[] {across, y(t), z1 + out, 0, 0};
            case END, BASE -> throw new IllegalArgumentException("not a side around the limb: " + side);
        };
    }

    private Vector3f normal(Side side, float out, float t, float across) {
        Direction direction = facing(side);
        float along = downward ? t : -t;
        return side.isAlongZ() ? new Vector3f(direction.getStepX() * out, along, across) : new Vector3f(across, along, direction.getStepZ() * out);
    }

    // --- Directions ---

    final Direction facing(Side side) {
        return switch (side) {
            case END -> downward ? Direction.UP : Direction.DOWN;
            case BASE -> downward ? Direction.DOWN : Direction.UP;
            case X_MIN -> Direction.WEST;
            case X_MAX -> Direction.EAST;
            case Z_MIN -> Direction.NORTH;
            case Z_MAX -> Direction.SOUTH;
        };
    }

    static Side opposite(Side side) {
        return switch (side) {
            case X_MIN -> Side.X_MAX;
            case X_MAX -> Side.X_MIN;
            case Z_MIN -> Side.Z_MAX;
            case Z_MAX -> Side.Z_MIN;
            case END -> Side.BASE;
            case BASE -> Side.END;
        };
    }

    // --- Randomness ---

    /** {@code count} values from -1 to 1, each close to its neighbours (wrapping around). */
    final float[] smoothNoise(int count, int passes) {
        float[] values = new float[count];
        for (int i = 0; i < count; i++) values[i] = random.nextFloat() * 2 - 1;
        for (int pass = 0; pass < passes; pass++) {
            float[] smoothed = new float[count];
            for (int i = 0; i < count; i++) {
                smoothed[i] = (values[(i + count - 1) % count] + 2 * values[i] + values[(i + 1) % count]) / 4;
            }
            values = smoothed;
        }
        float peak = 1.0E-3F;
        for (float value : values) peak = Math.max(peak, Math.abs(value));
        for (int i = 0; i < count; i++) values[i] /= peak;
        return values;
    }

    final float between(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    static float snap(float value) {
        return Math.round(value / CELL) * CELL;
    }
}
