package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.limb.Limb;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The torn end of a limb, in the limb's own space (model pixels, like a {@code ModelPart}'s cubes: y down
 * from the pivot), as quads ready to draw: what stays on the body ({@link Part#STUMP}: the top of the
 * limb down to {@link Limb#tearY}) or the limb thrown off ({@link Part#SEVERED}: from there to the hand
 * or foot). For the head, in its own space (the neck at 0, the head above): the neck left on top of the
 * torso, and the head with the neck under it. Cut out of the body's own boxes ({@link BodyShape}: a
 * player's, or a mob's). Drawn by {@link StumpRenderer} and {@link HeadRenderer} or
 * {@link SeveredLimbDrawing}; built once per limb, body shape, variant and gore setting, then cached.
 *
 * <p>Nothing is cut flat ({@link TornMeshBuilder}): the skin's ragged edge, curling flaps of it, fat, bundles
 * of muscle each torn at its own length, a broken bone or a joint out of its socket, and {@link #strands()}
 * that hang and sway. Without gore, the same ragged shape in the skin's own colours, darker inside: no
 * flesh, no bone, no red. A skeleton's bone snaps, hollow; an armour stand's wood splinters.
 *
 * <p>The neck is torn the same way, a column 4 pixels across in the colours of the chin: on the torso, a
 * short ragged collar with the hole the spine left at its back (sunk to just above the torso, so that the
 * outer layer's top never hides it); under a torn-off head, a longer piece, the windpipe sticking out at
 * its front and a socket at its back where the spine comes out ({@code SpineMesh}, drawn on its own). The
 * head itself is the vanilla head's box and its hat layer, in the player's skin, or a mob's whole head.
 * A narrow neck (an armour stand's) has no hole for a spine.
 */
public final class TornMesh {

    public enum Part { STUMP, SEVERED }

    /**
     * Which texture a quad is drawn with: the body's (its limb, or its outer layer) or the gore texture;
     * {@code BREAK}, in the gore texture too, is the pale inside of a broken bone or stick, whatever the
     * gore setting; {@code GLOW}, what glows in it ({@link Embers}).
     */
    public enum Layer { SKIN, SLEEVE, GORE, BREAK, GLOW }

    /**
     * A quad: four corners of {x, y, z, u, v} (model pixels; u and v from 0 to 1 over its texture), its
     * normal and colour (ARGB).
     */
    public record Quad(float[][] corners, Vector3fc normal, int color) {

        /** This quad grown {@code factor} times about the origin, its texels kept. */
        Quad scaled(float factor) {
            float[][] grown = new float[corners.length][];
            for (int i = 0; i < corners.length; i++) {
                float[] corner = corners[i];
                grown[i] = new float[] {corner[0] * factor, corner[1] * factor, corner[2] * factor, corner[3], corner[4]};
            }
            return new Quad(grown, normal, color);
        }
    }

    /**
     * What hangs out of the tear and moves (gore only, {@link StrandRenderer}): from {@code root} (model
     * pixels), at first along {@code out}, {@code length} long and {@code width} wide, {@code depth} thick (0: a
     * sheet), its own {@code phase} (radians) so that no two sway together.
     */
    public record Strand(Vector3fc root, Vector3fc out, float length, float width, float depth, GoreMaterial material, float u, float phase) {}

    /** {@code coarse}: for far away, see {@link #seenFrom}. */
    record Key(Limb limb, BodyShape shape, int seed, Part part, boolean gore, boolean coarse) {}

    private static final Map<Key, TornMesh> CACHE = new HashMap<>();
    private static final int MAX_CACHED = 256;
    private final Map<Layer, List<Quad>> quads = new EnumMap<>(Layer.class);
    private final List<Strand> strands = new ArrayList<>();
    private final Vector3f center;
    /** The height the piece bends at (model pixels), or not a number: a limb torn off, at its elbow or knee. */
    private final float jointY;
    /** How many of the skin's quads, the first ones, are a head's neck and not the head on it. */
    int neckQuads;

    /** What it was built from; whether it is the coarse one; whether it was last seen from far. */
    private final Key key;
    private final boolean coarse;
    private boolean far;

    TornMesh(Key key, Vector3f center, float jointY) {
        this.key = key;
        coarse = key.coarse();
        this.center = center;
        this.jointY = jointY;
        for (Layer layer : Layer.values()) quads.put(layer, new ArrayList<>());
    }

    /**
     * @param seed the variant: the same for every client (from the player's UUID), so that everyone sees
     *             the same tear
     */
    public static TornMesh of(Limb limb, BodyShape shape, int seed, Part part, boolean gore) {
        return of(new Key(limb, shape, seed, part, gore, false));
    }

    private static TornMesh of(Key key) {
        if (CACHE.size() > MAX_CACHED) CACHE.clear();
        TornMesh mesh = CACHE.get(key);
        if (mesh == null) CACHE.put(key, mesh = new TornMeshBuilder(key).build());
        return mesh;
    }

    /**
     * This piece as {@code pose} (relative to the camera) places it: itself, or far away the same shape in
     * fewer faces, without what is too small to be seen there. The two are swapped a little further out than
     * back in: a camera that sways about does not make it flicker.
     */
    TornMesh seenFrom(Matrix4f pose) {
        if (coarse) return this;
        float size = pose.getScale(new Vector3f()).x;
        // On a screen (an inventory), it is seen from another place than the camera's.
        float distance = size > GoreQuads.ON_SCREEN ? 0.0F : pose.getTranslation(new Vector3f()).length() / size;
        far = distance > (far ? GoreTuning.COARSE_BACK_AT : GoreTuning.COARSE_FROM);
        return far ? of(new Key(key.limb(), key.shape(), key.seed(), key.part(), key.gore(), true)) : this;
    }

    public List<Quad> quads(Layer layer) {
        return quads.get(layer);
    }

    /** Of a torn-off head, only the neck's skin, without the head on it. */
    List<Quad> neck() {
        return quads.get(Layer.SKIN).subList(0, neckQuads);
    }

    boolean isStump() {
        return key.part() == Part.STUMP;
    }

    public List<Strand> strands() {
        return strands;
    }

    public float jointY() {
        return jointY;
    }

    /** The middle of the piece (model pixels): what a severed limb (or head) turns about. */
    public Vector3fc center() {
        return center;
    }
}
