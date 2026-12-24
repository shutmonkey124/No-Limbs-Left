package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBuild;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Builds a {@link TornMesh}. The limb is split into columns half a pixel across; each ends at its own
 * height, so the tear is a ragged, stepped surface. The outer ring is the skin, torn along a wavy edge,
 * soaked in blood near it, with a few flaps curling out; under it, lobes of fat; then the muscles, a few
 * bundles each torn at its own length, dark grooves between them; and in the middle either the bone, snapped
 * and hollow, or the joint it came out of: the ball at the end of one piece, its socket in the other
 * ({@link #outOfJoint}, the same for both). The outer layer (sleeve or trouser leg) is a thin shell torn
 * elsewhere than the skin, in tatters. What lies deep is darker. A body of bone or wood breaks on its own
 * way, in its own texels: a hollow shaft snapped at a slant and cracked, or long splinters; a shell cracks round
 * its pale flesh.
 */
final class TornMeshBuilder extends TornFaces {

    /** What a column is made of. */
    private enum Matter { SKIN, FAT, MUSCLE, GROOVE, LIP, HOLE, EMBER }

    /** Where the spine runs through the neck (model pixels): the columns it leaves a hole in, if the neck is this wide. */
    private static final float SPINE_HOLE_NECK = 3.0F;
    private static final float SPINE_HOLE_MIN_X = -1.0F;
    private static final float SPINE_HOLE_MAX_X = 1.0F;
    private static final float SPINE_HOLE_MIN_Z = -0.5F;
    private static final float SPINE_HOLE_MAX_Z = 1.5F;
    /** How far a broken face's own look lies over its plain one, against depth fighting (model pixels). */
    private static final float OVER = 0.04F;
    private static final float WINDPIPE_HALF = 0.75F;
    /** A limb at least this many columns across has room for fat between its skin and its muscles. */
    private static final int FAT_COLUMNS = 7;
    private static final int CELLS_PER_BUNDLE = 9;
    /** The broken bone's own columns: a quarter of a pixel. */
    private static final float BONE_CELL = 0.25F;
    /** Faces side by side that look the same are one, up to this many columns, their shades this close. */
    private static final int RUN = 4;
    private static final float SAME_SHADE = 0.07F;
    private static final int[] CRACK_COLUMNS = {1, 2};

    private final TornMesh.Part part;
    private final boolean gore;
    private final BodyKind kind;
    private final BloodLook blood;
    /** Nominal length of the piece, from its kept end to the tear. */
    private final float length;
    /** The side against the torso, never seen (stumps of arms only). */
    private final Side hidden;
    private final int columnsX;
    private final int columnsZ;
    /** Whether the neck is wide enough to have held a spine. */
    private final boolean spineHole;
    private final boolean outOfJoint;
    /** For far away ({@link TornMesh#seenFrom}): the same shape in fewer, bigger pieces, without what is too fine to be seen. */
    private final boolean coarse;
    /** The columns as they are drawn, across x and z: where each begins, and the last ends. Coarse, two in one but at the edges. */
    private final int[] groupsX;
    private final int[] groupsZ;
    /** Each column's length, from the kept end; what it is made of; and its bundle's grain. */
    private final float[][] columns;
    /** The bone's corner and its side, across the limb ({@link #clearBone}). */
    private float boneX;
    private float boneZ;
    private float boneSide;
    private final Matter[][] matters;
    private final int[][] grains;
    /** Per side, how far each half pixel of its skin is soaked in blood, back from the tear: deeply, then lightly. */
    private final float[][] soaked = new float[Side.values().length][];
    private final float[][] stained = new float[Side.values().length][];
    /** Per side, how far a crack runs down a bone or a stick (0: none). */
    private final float[] cracks = new float[Side.values().length];
    /** Per side, how high the raw (or, of a bone, the chipped) band along its edge is. */
    private final float[][] chipped = new float[Side.values().length][];
    /** Per side, where each half pixel of the outer layer ends (null: not made). */
    private final float[][] shellEnds = new float[Side.values().length][];
    /** Per side, the half pixels where a flap of skin curls out: the cloth ends short of it. */
    private final boolean[][] flapped = new boolean[Side.values().length][];
    /** A mob's whole head, if the body is a mob's (else the head is cut from {@link #skin} and {@link #sleeve}). */
    private final List<TornMesh.Quad> headModel;
    private final List<TornMesh.Quad> segment;
    /** The outside of the skin and the cloth, laid at the end ({@link #layPatches}). */
    private final List<Patch> patches = new ArrayList<>();

    TornMeshBuilder(TornMesh.Key key) {
        super(key.limb(), (key.part() == TornMesh.Part.STUMP) != key.limb().isHead(),
                RandomSource.create(key.seed() * 31L + key.limb().ordinal() * 2L + key.part().ordinal()));
        BodyShape shape = key.shape();
        headModel = shape.headModel();
        segment = shape.segments.get(limb);
        part = key.part();
        gore = key.gore();
        kind = shape.kind();
        blood = BloodLook.of(kind);
        float width;
        float tearY;
        float jointY = Float.NaN;
        if (head) {
            width = shape.neckWidth();
            x0 = -width / 2.0F;
            z0 = -width / 2.0F;
            z1 = width / 2.0F;
            // The torso's collar stands up from the torso's top; the head's neck hangs from inside the head.
            top = -GoreTuning.NECK_INSIDE;
            bottom = 0.0F;
            tearY = limb.tearY();
            length = part == TornMesh.Part.STUMP ? GoreTuning.NECK_STUMP : GoreTuning.NECK_INSIDE + limb.tearY();
            skin = shape.head();
            sleeve = shape.hat();
        } else {
            BodyShape.LimbBox box = shape.limb(limb);
            x0 = box.x0();
            width = box.x1() - box.x0();
            z0 = box.z0();
            z1 = box.z1();
            top = box.top();
            bottom = box.bottom();
            tearY = box.tearY(limb);
            length = part == TornMesh.Part.STUMP ? tearY - top : bottom - tearY;
            skin = box.skin();
            sleeve = box.outer();
            if (part == TornMesh.Part.SEVERED && kind.bends()) jointY = box.jointY(limb);
        }
        x1 = x0 + width;
        jointT = bottom - jointY;
        spineHole = head && kind.hasSpine() && width >= SPINE_HOLE_NECK;
        hidden = part == TornMesh.Part.STUMP && shape.hasShoulder(limb) ? (limb.isRight() ? Side.X_MAX : Side.X_MIN) : null;
        columnsX = Math.max(1, Math.round(width / CELL));
        columnsZ = Math.max(1, Math.round((z1 - z0) / CELL));
        columns = new float[columnsX][columnsZ];
        matters = new Matter[columnsX][columnsZ];
        grains = new int[columnsX][columnsZ];
        coarse = key.coarse();
        groupsX = groups(columnsX);
        groupsZ = groups(columnsZ);
        outOfJoint = kind == BodyKind.FLESH && !head && hasInside() && outOfJoint(limb, key.seed());
        Vector3f center;
        if (head) {
            center = part == TornMesh.Part.SEVERED ? new Vector3f(0.0F, kind == BodyKind.IRON ? LimbBuild.GOLEM.headMiddle() : SeveredLimb.HEAD_CENTER.y(), 0.0F) : new Vector3f(0.0F, -length / 2.0F, 0.0F);
        } else {
            center = new Vector3f((x0 + x1) / 2.0F, part == TornMesh.Part.STUMP ? (top + tearY) / 2.0F : (tearY + bottom) / 2.0F, (z0 + z1) / 2.0F);
        }
        mesh = new TornMesh(key, center, jointY);
    }

    /** Whether {@code limb} of the body {@code seed} came out of its joint rather than broke: the same for its stump and the piece torn off. */
    private static boolean outOfJoint(Limb limb, int seed) {
        float pick = RandomSource.create(seed * 57L + limb.ordinal()).nextFloat();
        return pick < (limb.isArm() ? GoreTuning.ARM_OUT_OF_JOINT : GoreTuning.LEG_OUT_OF_JOINT);
    }

    private int[] groups(int count) {
        if (!coarse) return IntStream.rangeClosed(0, count).toArray();
        IntStream inside = IntStream.iterate(1, i -> i < count - 1, i -> i + 2);
        return IntStream.concat(IntStream.concat(IntStream.of(0), inside), IntStream.of(Math.max(1, count - 1), count)).distinct().toArray();
    }

    TornMesh build() {
        for (Side side : AROUND) {
            int count = side.isAlongZ() ? columnsZ : columnsX;
            soaked[side.ordinal()] = new float[count];
            stained[side.ordinal()] = new float[count];
            flapped[side.ordinal()] = new boolean[count];
            chipped[side.ordinal()] = new float[count];
            cracks[side.ordinal()] = random.nextFloat() < GoreTuning.CRACKS ? snap(between(1.0F, GoreTuning.CRACK_LENGTH)) : 0.0F;
            for (int p = 0; p < count; p++) chipped[side.ordinal()][p] = CELL / 2 * (1 + random.nextInt(3));
        }
        switch (kind) {
            case FLESH -> tearFlesh();
            case BONE -> snapBone();
            case WOOD -> splinterWood();
            case IRON -> tearIron();
            case CHITIN -> crackShell();
            case POWDER -> tearHusk();
        }
        if (gore) soak();
        boolean collar = head && part == TornMesh.Part.STUMP;
        // A shell has no flaps: it breaks.
        if (kind == BodyKind.FLESH && !collar || kind == BodyKind.POWDER) flaps();
        if (kind == BodyKind.IRON) {
            wounds = TornMesh.Layer.BREAK;
            plates();
            if (!coarse) vines();
        }
        if (coarse) level();
        for (int i = 0; i + 1 < groupsX.length; i++) ends(groupsX[i], groupsX[i + 1]);
        for (Side side : AROUND) {
            int[] along = side.isAlongZ() ? groupsZ : groupsX;
            int deep = side.isAlongZ() ? columnsX : columnsZ;
            for (int p = 0; p + 1 < along.length; p++) outer(side, along[p], along[p + 1]);
            for (int d = 0; d < deep; d++) steps(side, d);
        }
        // A neck's kept end is inside the head, or on the torso's top: never seen.
        if (!head) {
            // The kept end: the top of the shoulder, or the underside of the hand or foot (a leg stump's is under the body).
            if (part == TornMesh.Part.SEVERED || limb.isArm() || kind == BodyKind.CHITIN) face(Side.BASE, x0, x1, 0, 0, z0, z1, Look.SKIN, null, null, 1.0F);
            if (sleeve != null) sleeve();
        }
        layPatches();
        mesh.neckQuads = mesh.quads(TornMesh.Layer.SKIN).size();
        if (head && part == TornMesh.Part.SEVERED) headCube();
        if (gore) {
            float boneEnd = kind == BodyKind.CHITIN ? length : head ? windpipe() : outOfJoint ? joint() : bone();
            // Sinews hang: none stand up out of the collar on the torso.
            boolean hangs = !collar && hasInside();
            // Little flesh in a thin shell: nothing to hide the break.
            boolean lean = kind == BodyKind.CHITIN && !head;
            if (hangs && !lean) sinews();
            if (!lean) chunks(boneEnd);
            if (hangs && !coarse) strands(boneEnd);
        }
        if (part == TornMesh.Part.SEVERED && segment != null) {
            // Keep the generated wound, strands and blood. Use the actual model for the outer surface.
            mesh.quads(TornMesh.Layer.SKIN).clear();
            mesh.quads(TornMesh.Layer.SLEEVE).addAll(segment);
        }
        return mesh;
    }

    /** Coarse, the columns drawn as one made one: as high as they are on the whole, of what most of them are. */
    private void level() {
        for (int gi = 0; gi + 1 < groupsX.length; gi++) {
            for (int gk = 0; gk + 1 < groupsZ.length; gk++) {
                int[] counts = new int[Matter.values().length];
                Matter most = matters[groupsX[gi]][groupsZ[gk]];
                for (int i = groupsX[gi]; i < groupsX[gi + 1]; i++) {
                    for (int k = groupsZ[gk]; k < groupsZ[gk + 1]; k++) if (++counts[matters[i][k].ordinal()] > counts[most.ordinal()]) most = matters[i][k];
                }
                float sum = 0.0F;
                int same = 0;
                int ownGrain = 0;
                for (int i = groupsX[gi]; i < groupsX[gi + 1]; i++) {
                    for (int k = groupsZ[gk]; k < groupsZ[gk + 1]; k++) {
                        if (matters[i][k] != most) continue;
                        sum += columns[i][k];
                        same++;
                        ownGrain = grains[i][k];
                    }
                }
                for (int i = groupsX[gi]; i < groupsX[gi + 1]; i++) {
                    for (int k = groupsZ[gk]; k < groupsZ[gk + 1]; k++) {
                        columns[i][k] = snap(sum / same);
                        matters[i][k] = most;
                        grains[i][k] = ownGrain;
                    }
                }
            }
        }
    }

    // --- The columns' heights ---

    /** Around the ring, a wavy edge in half pixels. */
    private void tearRing(float jag) {
        List<int[]> ring = ringOrder();
        float[] edge = smoothNoise(ring.size(), 2);
        for (int p = 0; p < ring.size(); p++) {
            int[] cell = ring.get(p);
            columns[cell[0]][cell[1]] = length + snap(edge[p] * jag);
            matters[cell[0]][cell[1]] = Matter.SKIN;
        }
    }

    private void tearFlesh() {
        tearRing(head ? GoreTuning.NECK_JAG : GoreTuning.SKIN_JAG);
        int inside = (columnsX - 2) * (columnsZ - 2);
        if (inside > 0) muscles(Math.max(2, inside / CELLS_PER_BUNDLE));
        if (!head && columnsX >= FAT_COLUMNS && columnsZ >= FAT_COLUMNS) fat();
        if (gore && !head && !outOfJoint) clearBone();
        if (outOfJoint && part == TornMesh.Part.STUMP) socket();
        if (!spineHole) return;
        // The flesh sinks round the windpipe, whose end shows.
        for (int i = 0; i < columnsX; i++) {
            if (Math.abs(x0 + (i + 0.5F) * CELL) > WINDPIPE_HALF + CELL / 2) continue;
            for (int k = 1; k <= 2; k++) {
                columns[i][k] = length - 2 * CELL;
                matters[i][k] = Matter.GROOVE;
            }
        }
        // The spine's way: the collar's hole, sunk to just above the torso; the neck's socket the spine comes out of.
        for (int i = 0; i < columnsX; i++) {
            for (int k = 0; k < columnsZ; k++) {
                if (!isSpineHole(i, k)) continue;
                columns[i][k] = part == TornMesh.Part.STUMP ? GoreTuning.NECK_HOLE_FLOOR : length - GoreTuning.NECK_SOCKET;
                matters[i][k] = Matter.HOLE;
            }
        }
    }

    /** A shell cracked across, jagged, a point or two sticking out, the pale flesh it was full of swelling out of it. */
    private void crackShell() {
        tearRing(head ? GoreTuning.NECK_JAG : GoreTuning.SNAP_JAG);
        int inside = (columnsX - 2) * (columnsZ - 2);
        if (inside > 0) muscles(Math.max(1, inside / CELLS_PER_BUNDLE));
        if (head) return;
        List<int[]> ring = ringOrder();
        for (int p = 0; p < GoreTuning.BONE_POINTS; p++) {
            int[] cell = ring.get(random.nextInt(ring.size()));
            columns[cell[0]][cell[1]] += snap(between(0.5F, 1.25F));
        }
    }

    /** Inside the ring, {@code count} bundles of muscle, each with its own length, a little domed, a groove where two meet. */
    private void muscles(int count) {
        float[][] middles = new float[count][];
        float[] lengths = new float[count];
        for (int b = 0; b < count; b++) {
            // The furthest of a few tries from the others: bundles spread over the wound.
            float best = -1.0F;
            for (int attempt = 0; attempt < 6; attempt++) {
                float[] middle = {between(1, columnsX - 1), between(1, columnsZ - 1)};
                float nearest = Float.MAX_VALUE;
                for (int other = 0; other < b; other++) nearest = Math.min(nearest, distance(middle, middles[other]));
                if (nearest > best) {
                    best = nearest;
                    middles[b] = middle;
                }
            }
            // The neck's flesh stays about level with its skin: a collar, not a bulge.
            lengths[b] = head || kind == BodyKind.CHITIN ? between(-CELL, CELL) : between(0.0F, GoreTuning.FLESH_BULGE + GoreTuning.BUNDLE_EXTRA);
        }
        for (int i = 1; i < columnsX - 1; i++) {
            for (int k = 1; k < columnsZ - 1; k++) {
                float[] at = {i + 0.5F, k + 0.5F};
                int own = 0;
                float nearest = Float.MAX_VALUE;
                float second = Float.MAX_VALUE;
                for (int b = 0; b < count; b++) {
                    float distance = distance(at, middles[b]);
                    if (distance < nearest) {
                        second = nearest;
                        nearest = distance;
                        own = b;
                    } else {
                        second = Math.min(second, distance);
                    }
                }
                boolean groove = second - nearest < GoreTuning.GROOVE && random.nextFloat() < 0.7F;
                float dome = nearest < 1.0F ? CELL : 0.0F;
                columns[i][k] = length + snap(lengths[own] + (groove ? -CELL : dome) + between(-0.2F, 0.2F));
                matters[i][k] = groove ? Matter.GROOVE : Matter.MUSCLE;
                grains[i][k] = own * 7 + 3;
            }
        }
    }

    /** Where the bone comes out, a little off the middle; the flesh sinks round it, dark, so that it stands out. */
    private void clearBone() {
        // Never thicker than half a thin limb (an enderman's).
        boneSide = Math.min(limb.isArm() ? GoreTuning.BONE_SIDE_ARM : GoreTuning.BONE_SIDE_LEG, Math.min(x1 - x0, z1 - z0) / 2.0F);
        // A quarter off the half-pixel grid, so that none of its faces lies in a column's.
        boneX = snap((x0 + x1 - boneSide) / 2 + (random.nextInt(3) - 1) * CELL) + CELL / 4;
        boneZ = snap((z0 + z1 - boneSide) / 2 + (random.nextInt(3) - 1) * CELL) + CELL / 4;
        for (int i = 1; i < columnsX - 1; i++) {
            for (int k = 1; k < columnsZ - 1; k++) {
                float cx = x0 + (i + 0.5F) * CELL;
                float cz = z0 + (k + 0.5F) * CELL;
                if (cx < boneX - CELL || cx > boneX + boneSide + CELL || cz < boneZ - CELL || cz > boneZ + boneSide + CELL) continue;
                columns[i][k] = length - (random.nextBoolean() ? CELL : 0.0F);
                matters[i][k] = Matter.GROOVE;
            }
        }
    }

    private static float distance(float[] a, float[] b) {
        return (float) Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** Lobes of fat along the inside of the skin, about level with it. */
    private void fat() {
        List<int[]> ring = new ArrayList<>();
        for (int[] cell : ringOrder()) {
            int i = Mth.clamp(cell[0], 1, columnsX - 2);
            int k = Mth.clamp(cell[1], 1, columnsZ - 2);
            ring.add(new int[] {i, k, cell[0], cell[1]});
        }
        float[] lobes = smoothNoise(ring.size(), 1);
        for (int p = 0; p < ring.size(); p++) {
            int[] cell = ring.get(p);
            if (lobes[p] < GoreTuning.FAT_GAPS) continue;
            columns[cell[0]][cell[1]] = columns[cell[2]][cell[3]] + (lobes[p] > 0.45F ? CELL : 0.0F);
            matters[cell[0]][cell[1]] = Matter.FAT;
            grains[cell[0]][cell[1]] = 0;
        }
    }

    /** The socket the joint's ball came out of: a deep hole in a ring of cartilage standing out of the flesh. */
    private void socket() {
        float cx = (x0 + x1) / 2.0F;
        float cz = (z0 + z1) / 2.0F;
        float size = jointSize();
        for (int i = 1; i < columnsX - 1; i++) {
            for (int k = 1; k < columnsZ - 1; k++) {
                float distance = (float) Math.hypot(x0 + (i + 0.5F) * CELL - cx, z0 + (k + 0.5F) * CELL - cz);
                if (distance < GoreTuning.SOCKET_RADIUS * size) {
                    columns[i][k] = Math.max(CELL, length - GoreTuning.SOCKET_DEPTH);
                    matters[i][k] = Matter.HOLE;
                } else if (distance < GoreTuning.SOCKET_LIP * size) {
                    columns[i][k] = length + 2 * CELL;
                    matters[i][k] = Matter.LIP;
                }
            }
        }
    }

    /** A dry bone snapped: a wall of hard bone at a slant, a long point or two, hollow inside. */
    private void snapBone() {
        // A neck breaks lower: its collar stays one.
        tearRing(head ? GoreTuning.NECK_JAG : GoreTuning.SNAP_JAG);
        float slant = head ? GoreTuning.NECK_JAG : GoreTuning.SNAP_SLANT;
        float slantX = between(-1.0F, 1.0F) * slant;
        float slantZ = between(-1.0F, 1.0F) * slant;
        for (int i = 0; i < columnsX; i++) {
            for (int k = 0; k < columnsZ; k++) {
                if (isRing(i, k)) {
                    columns[i][k] += snap(slantX * (2.0F * i / Math.max(1, columnsX - 1) - 1.0F) + slantZ * (2.0F * k / Math.max(1, columnsZ - 1) - 1.0F));
                } else {
                    columns[i][k] = Math.max(CELL, length - snap(between(0.5F, GoreTuning.MARROW_HOLLOW)));
                    matters[i][k] = Matter.HOLE;
                }
            }
        }
        List<int[]> ring = ringOrder();
        for (int p = 0; !head && p < GoreTuning.BONE_POINTS; p++) {
            int[] cell = ring.get(random.nextInt(ring.size()));
            columns[cell[0]][cell[1]] += snap(between(0.75F, 1.75F));
        }
    }

    /**
     * Iron torn open: a shell of plate, its edge jagged, drawn out in tongues here and there; dark behind it; and in the middle the
     * cast core, broken short, with the ember of what moves it in a crack round it.
     */
    private void tearIron() {
        tearRing(head ? GoreTuning.IRON_NECK_JAG : GoreTuning.IRON_JAG);
        List<int[]> ring = ringOrder();
        for (int p = 0; p < ring.size(); p++) {
            if (random.nextFloat() > 0.16F) continue;
            int[] cell = ring.get(p);
            int[] next = ring.get((p + 1) % ring.size());
            float tongue = snap(between(0.5F, head ? 0.5F * GoreTuning.IRON_TONGUE : GoreTuning.IRON_TONGUE));
            columns[cell[0]][cell[1]] += tongue;
            columns[next[0]][next[1]] = columns[cell[0]][cell[1]] - CELL;
        }
        float middleX = columnsX / 2.0F;
        float middleZ = columnsZ / 2.0F;
        for (int i = 1; i < columnsX - 1; i++) {
            for (int k = 1; k < columnsZ - 1; k++) {
                float away = Math.max(Math.abs(i + 0.5F - middleX) / middleX, Math.abs(k + 0.5F - middleZ) / middleZ);
                float core = GoreTuning.IRON_CORE_SHARE;
                if (away < core) {
                    // Its cracks glow.
                    boolean crack = random.nextFloat() < GoreTuning.IRON_CORE_CRACKS;
                    columns[i][k] = Math.max(CELL, length + (crack ? -CELL : snap(between(-CELL, GoreTuning.IRON_CORE_OUT))));
                    matters[i][k] = crack ? Matter.EMBER : Matter.MUSCLE;
                    grains[i][k] = 5;
                } else {
                    boolean ember = away < core + 2.2F / Math.min(columnsX, columnsZ) && random.nextFloat() < 0.8F;
                    columns[i][k] = Math.max(CELL, length - GoreTuning.IRON_HOLLOW + (ember ? CELL : snap(between(0.0F, CELL))));
                    matters[i][k] = ember ? Matter.EMBER : Matter.HOLE;
                }
            }
        }
    }

    /** Pieces of plate bent out of the tear, stiffly, their raw inside showing. */
    private void plates() {
        for (int f = 0; f < GoreTuning.IRON_FLAPS; f++) {
            Side side = AROUND[(f + random.nextInt(2)) % AROUND.length];
            int count = side.isAlongZ() ? columnsZ : columnsX;
            int width = Math.min(count, 2 + random.nextInt(4));
            int start = random.nextInt(count - width + 1);
            float length = between(GoreTuning.IRON_FLAP_MIN, GoreTuning.IRON_FLAP_MAX) * (head ? 0.6F : 1.0F);
            float lean = between(0.35F, 0.8F);
            if (side == hidden) continue;
            float root = Float.MAX_VALUE;
            for (int p = start; p < start + width; p++) {
                if (flapped[side.ordinal()][p]) root = -1.0F;
                root = Math.min(root, skinEndAt(side, p));
            }
            if (root < CELL) continue;
            for (int p = start; p < start + width; p++) {
                flapped[side.ordinal()][p] = true;
                int[] cell = ringCell(side, p);
                columns[cell[0]][cell[1]] = root;
            }
            float from = (side.isAlongZ() ? z0 : x0) + start * CELL;
            strip(side, from, from + width * CELL, root, OVER, SHELL + OVER, 2, length / 2.0F, lean, between(0.1F, 0.35F), Look.SKIN, GoreMaterial.IRON_RAW);
        }
    }

    /** The vines that grew over it, torn, hanging from the edge. */
    private void vines() {
        for (int v = 0; v < GoreTuning.VINES; v++) {
            Side side = AROUND[random.nextInt(AROUND.length)];
            int count = side.isAlongZ() ? columnsZ : columnsX;
            int at = random.nextInt(count);
            float length = between(GoreTuning.VINE_MIN, GoreTuning.VINE_MAX) * (head ? 0.4F : 1.0F);
            float curl = between(-0.15F, 0.3F);
            if (side == hidden) continue;
            float from = (side.isAlongZ() ? z0 : x0) + at * CELL;
            strip(side, from, from + CELL, Math.max(0.0F, skinEndAt(side, at) - 1.0F), 0.2F, 0.18F, 4, (length + 1.0F) / 4.0F, 0.1F, curl, Look.BREAK, GoreMaterial.VINE);
        }
    }

    /** Wood torn along its grain: every column a splinter of its own length, a few far longer. */
    private void splinterWood() {
        for (int i = 0; i < columnsX; i++) {
            for (int k = 0; k < columnsZ; k++) {
                float extra = between(-GoreTuning.SPLINTER_JAG, GoreTuning.SPLINTER_JAG);
                if (random.nextFloat() < GoreTuning.LONG_SPLINTERS) extra += between(1.0F, GoreTuning.LONG_SPLINTER);
                columns[i][k] = Math.max(CELL, length + Math.round(extra * 4.0F) / 4.0F);
                matters[i][k] = isRing(i, k) ? Matter.SKIN : Matter.MUSCLE;
            }
        }
    }

    /** A creeper's leafy skin torn, a thin wall round the powder it is full of: a heap of loose grains, sunk where some has run out. */
    private void tearHusk() {
        tearRing(GoreTuning.HUSK_JAG);
        for (int i = 1; i < columnsX - 1; i++) {
            for (int k = 1; k < columnsZ - 1; k++) {
                // Higher in the middle.
                float edge = Math.min(Math.min(i, columnsX - 1 - i), Math.min(k, columnsZ - 1 - k));
                columns[i][k] = Math.max(CELL, length - GoreTuning.POWDER_SUNK + snap(Math.min(edge, 3.0F) * CELL / 2 + between(-0.3F, 0.3F)));
                matters[i][k] = Matter.HOLE;
            }
        }
    }

    // --- Columns: skin around, flesh inside ---

    /** Whether column {@code i}, {@code k} is where the spine ran (the head's neck only). */
    private boolean isSpineHole(int i, int k) {
        if (!spineHole) return false;
        float cx = x0 + (i + 0.5F) * CELL;
        float cz = z0 + (k + 0.5F) * CELL;
        return cx > SPINE_HOLE_MIN_X && cx < SPINE_HOLE_MAX_X && cz > SPINE_HOLE_MIN_Z && cz < SPINE_HOLE_MAX_Z;
    }

    /** The ring's columns in order around the limb. */
    private List<int[]> ringOrder() {
        List<int[]> ring = new ArrayList<>();
        for (int i = 0; i < columnsX; i++) ring.add(new int[] {i, 0});
        for (int k = 1; k < columnsZ; k++) ring.add(new int[] {columnsX - 1, k});
        for (int i = columnsX - 2; i >= 0; i--) ring.add(new int[] {i, columnsZ - 1});
        for (int k = columnsZ - 2; k >= 1; k--) ring.add(new int[] {0, k});
        return ring;
    }

    /** Whether there are columns inside the ring (a limb at least a pixel and a half across each way). */
    private boolean hasInside() {
        return columnsX > 2 && columnsZ > 2;
    }

    private boolean isRing(int i, int k) {
        return i == 0 || k == 0 || i == columnsX - 1 || k == columnsZ - 1;
    }

    /** Column {@code i}, {@code k}'s height, or -1 outside the limb. */
    private float columnAt(int i, int k) {
        return i < 0 || k < 0 || i >= columnsX || k >= columnsZ ? -1.0F : columns[i][k];
    }

    /** How dark the top of a column is, sunk between its neighbours: 1 in the open. */
    private float openness(int i, int k) {
        float over = 0.0F;
        for (int di = -1; di <= 1; di++) {
            for (int dk = -1; dk <= 1; dk++) over += Math.max(0.0F, columnAt(i + di, k + dk) - columns[i][k]);
        }
        return 1.0F - Math.min(GoreTuning.DEPTH_SHADE_MAX, over / 8.0F * GoreTuning.DEPTH_SHADE);
    }

    /** The ends of the columns of row {@code i} (up to {@code nextRow}, alike), those side by side that look the same in one face. */
    private void ends(int i, int nextRow) {
        float xa = x0 + i * CELL;
        float xb = x0 + nextRow * CELL;
        for (int k = 0; k < columnsZ; ) {
            float end = columns[i][k];
            Matter matter = matters[i][k];
            float shade = openness(i, k);
            int to = k + 1;
            while (to < columnsZ && to < k + RUN && columns[i][to] == end && matters[i][to] == matter && grains[i][to] == grains[i][k]
                    && Math.abs(openness(i, to) - shade) < SAME_SHADE) to++;
            float za = z0 + k * CELL;
            float zb = z0 + to * CELL;
            grain = grains[i][k];
            if (!kind.isSoft()) {
                GoreMaterial broken = fresh(matter);
                // Out to its sides where they show: those stand off the skin a little.
                boolean lowerBefore = false;
                boolean lowerAfter = false;
                for (int p = k; p < to; p++) {
                    lowerBefore |= columnAt(i - 1, p) < end;
                    lowerAfter |= columnAt(nextRow, p) < end;
                }
                boxFace(Side.END, lowerBefore ? xa - OVER : xa, lowerAfter ? xb + OVER : xb, end, end + OVER,
                        columnAt(i, k - 1) < end ? za - OVER : za, columnAt(i, to) < end ? zb + OVER : zb, matter == Matter.EMBER ? Look.GLOW : Look.BREAK, broken, null, matter == Matter.EMBER ? 1.0F : shade);
            } else if (gore) {
                float lit = matter == Matter.GROOVE ? shade * 0.75F : matter == Matter.MUSCLE ? shade * GoreTuning.MUSCLE_SHADE : shade;
                boxFace(Side.END, xa, xb, end, end, za, zb, Look.GORE, endOf(matter), null, lit);
            } else {
                boxFace(Side.END, xa, xb, end, end, za, zb, Look.PLAIN, null, null, matter == Matter.GROOVE || matter == Matter.HOLE ? shade * 0.75F : shade);
            }
            k = to;
        }
    }

    private static GoreMaterial endOf(Matter matter) {
        return switch (matter) {
            case SKIN -> GoreMaterial.DERMIS;
            case FAT -> GoreMaterial.FAT;
            case MUSCLE -> GoreMaterial.MUSCLE_END;
            case GROOVE -> GoreMaterial.FLESH_DARK;
            case LIP -> GoreMaterial.CARTILAGE;
            case HOLE, EMBER -> GoreMaterial.CAVITY;
        };
    }

    private static GoreMaterial sideOf(Matter matter) {
        return matter == Matter.MUSCLE ? GoreMaterial.MUSCLE : endOf(matter);
    }

    /** The outside of the limb from the half pixel {@code along} of {@code side} up to {@code next}: its skin, soaked and raw towards the tear, or cracked. */
    private void outer(Side side, int along, int next) {
        if (side == hidden) return;
        int[] cell = ringCell(side, along);
        float end = columns[cell[0]][cell[1]];
        float xa = x0 + cell[0] * CELL;
        float za = z0 + cell[1] * CELL;
        float xb = side.isAlongZ() ? xa + CELL : x0 + next * CELL;
        float zb = side.isAlongZ() ? z0 + next * CELL : za + CELL;
        if (!kind.isSoft()) {
            cracked(side, xa, xb, end, za, zb, along);
            return;
        }
        float raw = gore ? Math.min(GoreTuning.WOUND_EDGE * 2.0F * chipped[side.ordinal()][along], end) : 0.0F;
        outside(side, xa, xb, 0.0F, end - raw, end, za, zb, Look.SKIN, along);
        if (raw > 0) boxFace(side, xa, xb, end - raw, end, za, zb, Look.GORE, GoreMaterial.WOUND_EDGE, null, 1.0F);
    }

    /**
     * What shows on {@code side} of the columns of the row {@code deep} (counted across that side) past their
     * shorter neighbours, darker towards its foot; the same steps side by side in one face.
     */
    private void steps(Side side, int deep) {
        boolean alongZ = side.isAlongZ();
        int count = alongZ ? columnsZ : columnsX;
        int out = side == Side.X_MIN || side == Side.Z_MIN ? -1 : 1;
        for (int p = 0; p < count; ) {
            int i = alongZ ? deep : p;
            int k = alongZ ? p : deep;
            float end = columns[i][k];
            float neighbour = alongZ ? columnAt(i + out, k) : columnAt(i, k + out);
            Matter matter = matters[i][k];
            int to = p + 1;
            if (neighbour < 0 || end <= neighbour) {
                p = to;
                continue;
            }
            while (to < count && to < p + RUN) {
                int ni = alongZ ? deep : to;
                int nk = alongZ ? to : deep;
                if (columns[ni][nk] != end || matters[ni][nk] != matter || grains[ni][nk] != grains[i][k]
                        || (alongZ ? columnAt(ni + out, nk) : columnAt(ni, nk + out)) != neighbour) break;
                to++;
            }
            grain = grains[i][k];
            float xa = x0 + i * CELL;
            float za = z0 + k * CELL;
            step(side, neighbour, xa, alongZ ? xa + CELL : x0 + to * CELL, za, alongZ ? z0 + to * CELL : za + CELL, end, matter);
            p = to;
        }
    }

    private void step(Side side, float neighbour, float xa, float xb, float za, float zb, float end, Matter matter) {
        if (!kind.isSoft()) {
            boxFace(side, xa - OVER, xb + OVER, neighbour, end + OVER, za - OVER, zb + OVER, Look.BREAK, insideOf(matter), null, 0.8F);
            return;
        }
        Look look = gore ? Look.GORE : Look.PLAIN;
        GoreMaterial material = gore ? sideOf(matter) : null;
        float shade = !gore ? INSIDE_SHADE : matter == Matter.LIP ? 0.95F : GoreTuning.MUSCLE_SHADE;
        float foot = Math.min(end, neighbour + CELL);
        if (end - neighbour > CELL * 1.5F) {
            boxFace(side, xa, xb, neighbour, foot, za, zb, look, material, null, shade * GoreTuning.FOOT_SHADE);
            boxFace(side, xa, xb, foot, end, za, zb, look, material, null, shade);
        } else {
            boxFace(side, xa, xb, neighbour, end, za, zb, look, material, null, shade * (1.0F + GoreTuning.FOOT_SHADE) / 2.0F);
        }
    }

    /**
     * The skin, or the cloth, from {@code ta} to {@code tb} on the outside of the limb, whose edge is at
     * {@code edge}: cut where the blood soaks it, along the texels. Laid by {@link #layPatches}.
     */
    private void outside(Side side, float xa, float xb, float ta, float tb, float edge, float za, float zb, Look look, int along) {
        float deep = Math.round(edge - soaked[side.ordinal()][along]);
        float light = Math.round(edge - stained[side.ordinal()][along]);
        float[] cuts = {ta, Math.min(tb, Math.max(ta, light)), Math.min(tb, Math.max(ta, deep)), tb};
        int[] stains = {UNSTAINED, blood.soakedLight(), blood.soakedDeep()};
        for (int c = 0; c < 3; c++) {
            if (cuts[c + 1] > cuts[c]) patch(new Patch(side, xa, xb, cuts[c], cuts[c + 1], za, zb, look, gore ? stains[c] : UNSTAINED));
        }
    }

    /** A piece of the outside of the skin or the cloth, all of one stain. */
    private record Patch(Side side, float xa, float xb, float ta, float tb, float za, float zb, Look look, int stain) {

        /** Whether {@code next} goes on from this one, just as high and stained the same. */
        boolean goesOn(Patch next) {
            return side == next.side && look == next.look && stain == next.stain && ta == next.ta && tb == next.tb
                    && (side.isAlongZ() ? zb == next.za && xa == next.xa && xb == next.xb : xb == next.xa && za == next.za && zb == next.zb);
        }
    }

    /** Adds {@code next} to the outside, in one with the patch it goes on from, if any. */
    private void patch(Patch next) {
        for (int p = patches.size() - 1; p >= 0; p--) {
            Patch other = patches.get(p);
            if (!other.goesOn(next)) continue;
            patches.set(p, new Patch(other.side, other.xa, next.xb, other.ta, other.tb, other.za, next.zb, other.look, other.stain));
            return;
        }
        patches.add(next);
    }

    private void layPatches() {
        for (Patch patch : patches) {
            stain = patch.stain();
            boxFace(patch.side(), patch.xa(), patch.xb(), patch.ta(), patch.tb(), patch.za(), patch.zb(), patch.look(), null, null, 1.0F);
        }
        stain = UNSTAINED;
    }

    /** The outside of a bone or a stick, a crack or two running down it from the break. */
    private void cracked(Side side, float xa, float xb, float end, float za, float zb, int along) {
        int column = CRACK_COLUMNS[side.ordinal() % CRACK_COLUMNS.length];
        boolean crack = !coarse && kind != BodyKind.POWDER && along == column && cracks[side.ordinal()] > 0.0F;
        float from = crack ? Math.max(0.0F, end - cracks[side.ordinal()]) : end;
        outside(side, xa, xb, 0.0F, from, end, za, zb, Look.SKIN, along);
        // The broken wall chipped pale at its edge.
        float chip = Math.min(CELL, chipped[side.ordinal()][along]);
        boxFace(side, xa - OVER, xb + OVER, end - chip, end + OVER, za - OVER, zb + OVER, Look.BREAK, fresh(), null, 0.92F);
        if (crack) boxFace(side, xa, xb, from, end, za, zb, Look.SKIN, null, null, GoreTuning.CRACK_SHADE);
    }

    /** What a broken bone or stick shows, fresh. */
    private GoreMaterial fresh() {
        return switch (kind) {
            case BONE -> GoreMaterial.BONE_DRY;
            case IRON -> GoreMaterial.IRON_RAW;
            case POWDER -> GoreMaterial.LEAF;
            default -> GoreMaterial.WOOD_RAW;
        };
    }

    /** The same of what is made of {@code matter}: hollow, a bone shows its marrow, a creeper its powder; iron, its dark, its core and its ember. */
    private GoreMaterial fresh(Matter matter) {
        if (kind == BodyKind.IRON) {
            return switch (matter) {
                case HOLE -> GoreMaterial.IRON_HOLLOW;
                case EMBER -> GoreMaterial.EMBER;
                case MUSCLE -> GoreMaterial.IRON_CAST;
                default -> GoreMaterial.IRON_RAW;
            };
        }
        if (matter != Matter.HOLE) return fresh();
        return kind == BodyKind.POWDER ? GoreMaterial.POWDER : GoreMaterial.MARROW_DRY;
    }

    /** What shows on the inner sides of a column of {@code matter}: a plate's are as dark as the hollow behind it. */
    private GoreMaterial insideOf(Matter matter) {
        return switch (kind) {
            case IRON -> fresh(matter == Matter.SKIN ? Matter.HOLE : matter);
            case POWDER -> fresh(matter);
            default -> fresh();
        };
    }

    /** How far the blood soaks the skin and the cloth, back from the tear: a wavy front, a few runs further along. */
    private void soak() {
        for (Side side : AROUND) {
            float[] front = smoothNoise(soaked[side.ordinal()].length, 1);
            for (int p = 0; p < front.length; p++) {
                float deep = snap(GoreTuning.SOAK * (0.6F + 0.5F * front[p]));
                float light = deep + CELL * (1 + random.nextInt(3));
                if (!head && random.nextFloat() < GoreTuning.SOAK_RUNS) light += snap(between(1.0F, GoreTuning.SOAK_RUN));
                // Mostly texel by texel: two half pixels alike.
                boolean alike = p % 2 == 1 && random.nextFloat() < 0.8F;
                soaked[side.ordinal()][p] = alike ? soaked[side.ordinal()][p - 1] : deep;
                stained[side.ordinal()][p] = alike ? stained[side.ordinal()][p - 1] : light;
            }
        }
    }

    /** Flaps of skin torn loose, curling out from the edge, their raw side showing. */
    private void flaps() {
        for (int f = 0; f < GoreTuning.SKIN_FLAPS; f++) {
            Side side = AROUND[random.nextInt(AROUND.length)];
            int count = side.isAlongZ() ? columnsZ : columnsX;
            int width = Math.min(count, 2 + random.nextInt(3));
            int start = random.nextInt(count - width + 1);
            int segments = 2 + random.nextInt(2);
            float step = between(GoreTuning.FLAP_MIN, GoreTuning.FLAP_MAX) / segments;
            float lean = between(0.1F, 0.4F);
            float curl = between(0.25F, 0.65F);
            if (side == hidden) continue;
            float root = Float.MAX_VALUE;
            for (int p = start; p < start + width; p++) {
                if (flapped[side.ordinal()][p]) root = -1.0F;
                root = Math.min(root, skinEndAt(side, p));
            }
            if (root < CELL) continue;
            for (int p = start; p < start + width; p++) {
                flapped[side.ordinal()][p] = true;
                // Its foot stays whole: the edge it hangs from.
                int[] cell = ringCell(side, p);
                columns[cell[0]][cell[1]] = root;
            }
            float from = (side.isAlongZ() ? z0 : x0) + start * CELL;
            stain = gore ? blood.soakedLight() : UNSTAINED;
            if (coarse) {
                // One piece, the way it goes on the whole.
                lean += curl * (segments - 1) / 2.0F;
                step *= segments;
                segments = 1;
            }
            strip(side, from, from + width * CELL, root, 0.0F, SHELL, segments, step, lean, curl, Look.SKIN, gore ? GoreMaterial.DERMIS : null);
            stain = UNSTAINED;
        }
    }

    // --- The outer layer: a thin shell torn on its own ---

    private void sleeve() {
        float[] alongX = cuts(x0, groupsX, 0);
        float[] alongZ = cuts(z0, groupsZ, SHELL);
        shellSide(Side.X_MIN, alongZ, x0 - SHELL, x0);
        shellSide(Side.X_MAX, alongZ, x1, x1 + SHELL);
        shellSide(Side.Z_MIN, alongX, z0 - SHELL, z0);
        shellSide(Side.Z_MAX, alongX, z1, z1 + SHELL);
        face(Side.BASE, x0 - SHELL, x1 + SHELL, -SHELL, -SHELL, z0 - SHELL, z1 + SHELL, Look.SLEEVE, null, null, 1.0F);
    }

    /** Where the columns of {@code groups} begin and end from {@code from}, the two end pieces reaching {@code overhang} further (the shell's corners). */
    private static float[] cuts(float from, int[] groups, float overhang) {
        float[] cuts = new float[groups.length];
        for (int i = 0; i < cuts.length; i++) cuts[i] = from + groups[i] * CELL;
        cuts[0] -= overhang;
        cuts[cuts.length - 1] += overhang;
        return cuts;
    }

    /**
     * One side of the shell, in pieces between {@code cuts} (along z for the x sides, along x for the z
     * sides), the shell lying between {@code a} and {@code b} across; a tatter or two hanging from it.
     */
    private void shellSide(Side side, float[] cuts, float a, float b) {
        if (side == hidden) return;
        boolean alongZ = side.isAlongZ();
        int pieces = cuts.length - 1;
        int[] groups = alongZ ? groupsZ : groupsX;
        float[] noise = smoothNoise(alongZ ? columnsZ : columnsX, 1);
        float[] skinEnds = new float[pieces];
        float[] ends = new float[pieces];
        for (int p = 0; p < pieces; p++) {
            skinEnds[p] = skinEndAt(side, groups[p]);
            ends[p] = Math.max(CELL, skinEnds[p] + Math.round(noise[groups[p]] * GoreTuning.SLEEVE_JAG * 4) / 4.0F);
            if (flapped[side.ordinal()][groups[p]]) ends[p] = Math.min(ends[p], Math.max(CELL, skinEnds[p] - SHELL));
        }
        shellEnds[side.ordinal()] = ends;
        Direction outer = facing(side);
        Side before = alongZ ? Side.Z_MIN : Side.X_MIN;
        Side after = alongZ ? Side.Z_MAX : Side.X_MAX;
        for (int p = 0; p < pieces; p++) {
            float xa = alongZ ? a : cuts[p];
            float xb = alongZ ? b : cuts[p + 1];
            float za = alongZ ? cuts[p] : a;
            float zb = alongZ ? cuts[p + 1] : b;
            float end = ends[p];
            float previous = p > 0 ? ends[p - 1] : cornerEnd(side, before);
            float next = p < pieces - 1 ? ends[p + 1] : cornerEnd(side, after);
            outside(side, xa, xb, -SHELL, end, end, za, zb, Look.SLEEVE, groups[p]);
            stain = gore ? GoreTuning.STAIN_DEEP : UNSTAINED;
            boxFace(Side.END, xa, xb, end, end, za, zb, Look.SLEEVE_EDGE, null, outer, 1.0F);
            boxFace(opposite(side), xa, xb, Math.min(skinEnds[p], end), end, za, zb, Look.SLEEVE_EDGE, null, outer, INSIDE_SHADE);
            stain = UNSTAINED;
            // The x sides' end pieces make the shell's corners: their ends are the outside, the cloth's own texels.
            boolean corner = alongZ && p == 0;
            if (corner) outside(before, xa, xb, -SHELL, end, end, za, zb, Look.SLEEVE, side == Side.X_MIN ? 0 : columnsX - 1);
            else if (end > previous && before != hidden) boxFace(before, xa, xb, previous, end, za, zb, Look.SLEEVE_EDGE, null, outer, INSIDE_SHADE);
            corner = alongZ && p == pieces - 1;
            if (corner) outside(after, xa, xb, -SHELL, end, end, za, zb, Look.SLEEVE, side == Side.X_MIN ? 0 : columnsX - 1);
            else if (end > next && after != hidden) boxFace(after, xa, xb, next, end, za, zb, Look.SLEEVE_EDGE, null, outer, INSIDE_SHADE);
        }
        if (random.nextFloat() < GoreTuning.TATTERS) tatter(side, cuts, ends);
    }

    /** Where the shell's corner ends that the z side {@code side} shares with {@code xSide} (made before it); -{@link #SHELL} if there is none. */
    private float cornerEnd(Side side, Side xSide) {
        float[] ends = side.isAlongZ() ? null : shellEnds[xSide.ordinal()];
        return ends == null ? -SHELL : ends[side == Side.Z_MIN ? 0 : ends.length - 1];
    }

    /** A strip of cloth hanging from the shell's edge. */
    private void tatter(Side side, float[] cuts, float[] ends) {
        int width = 1 + random.nextInt(2);
        int start = 1 + random.nextInt(Math.max(1, (side.isAlongZ() ? columnsZ : columnsX) - 1 - width));
        if (coarse) {
            // As wide as it is, at the nearest piece.
            start = Mth.clamp(start / 2, 1, Math.max(1, ends.length - 2));
            width = 1;
        }
        if (start + width > ends.length - 1) return;
        float root = Float.MAX_VALUE;
        for (int p = start; p < start + width; p++) root = Math.min(root, ends[p]);
        int segments = 3;
        float step = between(GoreTuning.TATTER_MIN, GoreTuning.TATTER_MAX) / segments;
        stain = gore ? GoreTuning.STAIN_DEEP : UNSTAINED;
        // Just off the shell's own face: the two would flicker where they overlap.
        strip(side, cuts[start], cuts[start + width], root - 0.02F, SHELL + 0.02F, 0.12F, segments, step, between(0.0F, 0.25F), between(-0.12F, 0.25F),
                Look.SLEEVE, null);
        stain = UNSTAINED;
    }

    private int[] ringCell(Side side, int along) {
        return switch (side) {
            case X_MIN -> new int[] {0, along};
            case X_MAX -> new int[] {columnsX - 1, along};
            case Z_MIN -> new int[] {along, 0};
            default -> new int[] {along, columnsZ - 1};
        };
    }

    /** The skin's edge at the half pixel {@code along} of {@code side}. */
    private float skinEndAt(Side side, int along) {
        int[] cell = ringCell(side, Mth.clamp(along, 0, (side.isAlongZ() ? columnsZ : columnsX) - 1));
        return columns[cell[0]][cell[1]];
    }

    // --- Bone, joint, strands, lumps (gore only) ---

    /** How big the joint is against a limb 4 pixels across (an enderman's is half that). */
    private float jointSize() {
        return Math.min(1.0F, Math.min(x1 - x0, z1 - z0) / 4.0F) * (limb.isArm() ? 0.85F : 1.0F);
    }

    /**
     * The bone, a little off the middle, snapped: a wall of hard bone round its marrow, broken at a slant
     * into points, a splinter beside it; sticking out past the flesh. Returns where it ends.
     */
    private float bone() {
        float side = boneSide;
        float xa = boneX;
        float za = boneZ;
        float[] flesh = fleshAround(xa, xa + side, za, za + side);
        float end = Math.max(flesh[1] + CELL, length + between(GoreTuning.BONE_OUT_MIN, GoreTuning.BONE_OUT_MAX));
        int cells = Math.max(3, Math.round(side / BONE_CELL));
        float cell = side / cells;
        float slantX = between(-1.0F, 1.0F) * GoreTuning.BONE_SLANT;
        float slantZ = between(-1.0F, 1.0F) * GoreTuning.BONE_SLANT;
        float[][] wall = new float[cells][cells];
        for (int i = 0; i < cells; i++) {
            for (int k = 0; k < cells; k++) {
                boolean marrow = i > 0 && k > 0 && i < cells - 1 && k < cells - 1;
                float slant = slantX * (2.0F * i / (cells - 1) - 1.0F) + slantZ * (2.0F * k / (cells - 1) - 1.0F);
                wall[i][k] = marrow ? end - GoreTuning.MARROW_DEPTH - between(0.0F, 0.25F) : end + slant + between(-0.25F, 0.25F);
            }
        }
        int point = random.nextInt(4);
        wall[point % 2 * (cells - 1)][point / 2 * (cells - 1)] += between(0.35F, 0.7F);
        float base = flesh[0] - CELL;
        // Its foot, darker, in the shadow of the flesh.
        float foot = flesh[1] + CELL / 2;
        for (float[] row : wall) for (float top : row) foot = Math.min(foot, top);
        grain = random.nextInt(8);
        for (Side around : AROUND) boxFace(around, xa, xa + side, base, foot, za, za + side, Look.GORE, GoreMaterial.BONE, null, 0.8F);
        // Coarse, its marrow in one.
        int[] lines = coarse ? new int[] {0, 1, cells - 1, cells} : IntStream.rangeClosed(0, cells).toArray();
        int count = lines.length - 1;
        for (int i = 0; i < count; i++) {
            for (int k = 0; k < count; k++) {
                boolean marrow = i > 0 && k > 0 && i < count - 1 && k < count - 1;
                float bxa = xa + lines[i] * cell;
                float bxb = xa + lines[i + 1] * cell;
                float bza = za + lines[k] * cell;
                float bzb = za + lines[k + 1] * cell;
                float top = wall[lines[i]][lines[k]];
                boxFace(Side.END, bxa, bxb, top, top, bza, bzb, Look.GORE, marrow ? GoreMaterial.MARROW_CORE : GoreMaterial.BONE_BREAK, null,
                        marrow ? 0.85F : 1.0F);
                for (Side around : AROUND) {
                    int ni = i + (around == Side.X_MIN ? -1 : around == Side.X_MAX ? 1 : 0);
                    int nk = k + (around == Side.Z_MIN ? -1 : around == Side.Z_MAX ? 1 : 0);
                    boolean out = ni < 0 || nk < 0 || ni >= count || nk >= count;
                    float from = out ? foot : wall[lines[ni]][lines[nk]];
                    if (top <= from) continue;
                    boxFace(around, bxa, bxb, from, top, bza, bzb, Look.GORE, out ? GoreMaterial.BONE : GoreMaterial.BONE_BREAK, null, out ? 1.0F : 0.8F);
                }
            }
        }
        float splinter = CELL * 0.6F;
        float sx = random.nextBoolean() ? xa + side + 0.05F : xa - splinter - 0.05F;
        float sz = za + between(0.0F, side - splinter);
        box(sx, sx + splinter, end - 1.6F, end - between(0.2F, 0.7F), sz, sz + splinter, GoreMaterial.BONE, GoreMaterial.BONE_BREAK, 0.92F);
        return end;
    }

    /** The lowest and the highest column under the box {@code xa}-{@code xb}, {@code za}-{@code zb}. */
    private float[] fleshAround(float xa, float xb, float za, float zb) {
        float lowest = Float.MAX_VALUE;
        float highest = 0.0F;
        for (int i = 0; i < columnsX; i++) {
            for (int k = 0; k < columnsZ; k++) {
                float cx = x0 + (i + 0.5F) * CELL;
                float cz = z0 + (k + 0.5F) * CELL;
                if (cx < xa - CELL || cx > xb + CELL || cz < za - CELL || cz > zb + CELL) continue;
                lowest = Math.min(lowest, columns[i][k]);
                highest = Math.max(highest, columns[i][k]);
            }
        }
        return new float[] {lowest, highest};
    }

    /**
     * Out of its joint: on the piece torn off, the neck of the bone and its ball, smooth with cartilage, a
     * collar of torn ligament round the neck; on the body, its socket ({@link #socket}) has nothing to add.
     * Returns how far it goes.
     */
    private float joint() {
        if (part == TornMesh.Part.STUMP) return length;
        float size = jointSize();
        // Off the half-pixel grid, like the bone.
        float cx = (x0 + x1) / 2.0F + 0.07F;
        float cz = (z0 + z1) / 2.0F + 0.07F;
        float neck = 0.6F * size;
        float[] flesh = fleshAround(cx - neck, cx + neck, cz - neck, cz + neck);
        float ball = Math.max(flesh[1] + 0.3F, length + GoreTuning.JOINT_NECK * size);
        grain = random.nextInt(8);
        box(cx - neck, cx + neck, flesh[0] - CELL, ball + 0.3F * size, cz - neck, cz + neck, GoreMaterial.BONE, GoreMaterial.BONE, 0.9F);
        float collar = neck + 0.16F;
        box(cx - collar, cx + collar, ball - 0.42F * size, ball + 0.02F, cz - collar, cz + collar, GoreMaterial.TENDON, GoreMaterial.SINEW, 0.85F);
        ball(cx, ball, cz, GoreTuning.JOINT_BALL * size);
        return ball;
    }

    /** The joint's ball, {@code radius} across from its middle, out of small blocks like the rest: smooth cartilage, lit as the round thing it is. */
    private void ball(float cx, float from, float cz, float radius) {
        int blocks = coarse ? GoreTuning.BALL_BLOCKS - 2 : GoreTuning.BALL_BLOCKS;
        float cell = 2.0F * radius / blocks;
        for (int i = 0; i < blocks; i++) {
            for (int j = 0; j < blocks; j++) {
                for (int k = 0; k < blocks; k++) {
                    if (!inBall(blocks, i, j, k)) continue;
                    float xa = cx - radius + i * cell;
                    float ta = from + j * cell;
                    float za = cz - radius + k * cell;
                    float middle = (blocks - 1) / 2.0F;
                    smooth = new Vector3f(i - middle, downward ? j - middle : middle - j, k - middle).normalize();
                    GoreMaterial material = GoreMaterial.CARTILAGE;
                    float shade = 0.8F + 0.2F * j / (blocks - 1);
                    if (!inBall(blocks, i, j + 1, k)) boxFace(Side.END, xa, xa + cell, ta, ta + cell, za, za + cell, Look.GORE, material, null, shade);
                    if (!inBall(blocks, i, j - 1, k)) boxFace(Side.BASE, xa, xa + cell, ta, ta + cell, za, za + cell, Look.GORE, material, null, shade);
                    for (Side side : AROUND) {
                        int ni = i + (side == Side.X_MIN ? -1 : side == Side.X_MAX ? 1 : 0);
                        int nk = k + (side == Side.Z_MIN ? -1 : side == Side.Z_MAX ? 1 : 0);
                        if (!inBall(blocks, ni, j, nk)) boxFace(side, xa, xa + cell, ta, ta + cell, za, za + cell, Look.GORE, material, null, shade);
                    }
                }
            }
        }
        smooth = null;
    }

    private static boolean inBall(int blocks, int i, int j, int k) {
        float middle = (blocks - 1) / 2.0F;
        float distance = (i - middle) * (i - middle) + (j - middle) * (j - middle) + (k - middle) * (k - middle);
        return distance <= (middle + 0.35F) * (middle + 0.35F);
    }

    /** The head: a mob's model of it, or the vanilla head's box and its hat layer, every face in the player's skin. */
    private void headCube() {
        if (headModel != null) {
            mesh.quads(TornMesh.Layer.SKIN).addAll(headModel);
            return;
        }
        cube(skin, TornMesh.Layer.SKIN);
        if (sleeve != null) cube(sleeve, TornMesh.Layer.SLEEVE);
    }

    private void cube(SkinMap box, TornMesh.Layer layer) {
        for (Direction direction : Direction.values()) {
            float[][] corners = GoreFaces.corners(direction, box.minX(), box.maxX(), box.minY(), box.maxY(), box.minZ(), box.maxZ());
            GoreFaces.skinUv(corners, box, direction, Float.NaN);
            Vector3f normal = new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
            mesh.quads(layer).add(new TornMesh.Quad(corners, normal, GoreFaces.grey(1.0F)));
        }
    }

    /** The windpipe, at the front of the neck, its rings of cartilage (sticking out past the flesh under a head); returns where it ends. */
    private float windpipe() {
        // A quarter off the half-pixel grid on every side, like the bone: no face in a column's plane.
        float xa = -WINDPIPE_HALF;
        float za = z0 + CELL * 0.5F;
        float around = Float.MAX_VALUE;
        for (int i = 0; i < columnsX; i++) {
            float cx = x0 + (i + 0.5F) * CELL;
            // Every column it crosses: its base stays under them all.
            if (cx > xa - CELL / 2 && cx < xa + 1.5F + CELL / 2) {
                for (int k = 0; k <= Math.min(2, columnsZ - 1); k++) around = Math.min(around, columns[i][k]);
            }
        }
        // Flush with the collar on the torso, sticking out a little under the head.
        float end = part == TornMesh.Part.STUMP ? length - CELL / 2 - CELL / 4 : length + between(0.1F, 0.4F);
        box(xa, xa + 1.5F, around - CELL - CELL / 4, end, za, za + 1.0F, GoreMaterial.DISC, GoreMaterial.DISC, 1.0F);
        // Its open end: a ring, dark inside.
        float rim = CELL / 2;
        boxFace(Side.END, xa + rim, xa + 1.5F - rim, end, end + OVER, za + rim, za + 1.0F - rim, Look.GORE, GoreMaterial.CAVITY, null, 1.0F);
        return end;
    }

    /** Short strands standing out of the flesh, each fraying into a thinner, darker end. */
    private void sinews() {
        for (int s = 0; s < GoreTuning.SINEWS; s++) {
            int i = 1 + random.nextInt(columnsX - 2);
            int k = 1 + random.nextInt(columnsZ - 2);
            float xa = x0 + i * CELL + 0.0625F;
            float za = z0 + k * CELL + 0.0625F;
            float end = columns[i][k] + between(GoreTuning.SINEW_OUT_MIN, GoreTuning.SINEW_OUT_MAX);
            box(xa, xa + 0.375F, columns[i][k] - CELL, end, za, za + 0.375F, GoreMaterial.SINEW, GoreMaterial.SINEW, 0.9F);
            float frayed = end + between(0.5F, 1.0F);
            if (!coarse) box(xa + 0.0625F, xa + 0.25F, end - 0.25F, frayed, za + 0.125F, za + 0.3125F, GoreMaterial.SINEW, GoreMaterial.CLOT, 0.8F);
        }
    }

    /** What hangs and sways: tendons round the bone, an artery and a vein, a sheet of torn tissue, a string of fat. */
    private void strands(float boneEnd) {
        float size = Math.min(1.0F, Math.min(x1 - x0, z1 - z0) / 4.0F);
        for (int s = 0; s < GoreTuning.TENDONS; s++) strand(GoreMaterial.TENDON, between(1.6F, 3.4F) * size, 0.42F, 0.3F, 0);
        strand(GoreMaterial.VESSEL, between(1.4F, 2.8F) * size, 0.36F, 0.36F, 1);
        if (random.nextFloat() < 0.35F) strand(GoreMaterial.VESSEL, between(1.2F, 2.2F) * size, 0.3F, 0.3F, 9);
        if (random.nextFloat() < 0.4F) strand(GoreMaterial.MEMBRANE, between(1.4F, 2.4F) * size, between(1.2F, 1.8F) * size, 0.0F, 0);
        if (random.nextFloat() < 0.25F) strand(GoreMaterial.FAT_STRAND, between(1.0F, 1.8F) * size, 0.5F, 0.4F, 2);
        // The ligament that held the ball in its socket.
        if (outOfJoint) {
            float from = part == TornMesh.Part.STUMP ? length - GoreTuning.SOCKET_DEPTH : boneEnd + 1.8F * GoreTuning.JOINT_BALL * jointSize();
            Vector3f root = new Vector3f((x0 + x1) / 2.0F, y(from), (z0 + z1) / 2.0F);
            mesh.strands().add(new TornMesh.Strand(root, new Vector3f(0.0F, downward ? 1.0F : -1.0F, 0.0F), between(2.2F, 3.0F) * size, 0.5F, 0.35F,
                    GoreMaterial.TENDON, 6, random.nextFloat() * Mth.TWO_PI));
        }
    }

    private void strand(GoreMaterial material, float strandLength, float width, float depth, float u) {
        int i = 1 + random.nextInt(columnsX - 2);
        int k = 1 + random.nextInt(columnsZ - 2);
        float cx = x0 + (i + 0.5F) * CELL;
        float cz = z0 + (k + 0.5F) * CELL;
        // Leaning out of the wound, away from its middle.
        Vector3f out = new Vector3f((cx - (x0 + x1) / 2.0F) * 0.35F, downward ? 1.0F : -1.0F, (cz - (z0 + z1) / 2.0F) * 0.35F).normalize();
        float start = material == GoreMaterial.TENDON ? random.nextInt(8) : u;
        mesh.strands().add(new TornMesh.Strand(new Vector3f(cx, y(columns[i][k] - 0.2F), cz), out, strandLength, width, depth, material, start,
                random.nextFloat() * Mth.TWO_PI));
    }

    /** Lumps of flesh and fat stuck on the torn edge, pushed out to overhang it. */
    private void chunks(float boneEnd) {
        List<int[]> ring = ringOrder();
        for (int c = 0; c < GoreTuning.CHUNKS; c++) {
            int[] cell = ring.get(random.nextInt(ring.size()));
            boolean xEdge = cell[0] == 0 || cell[0] == columnsX - 1;
            boolean zEdge = cell[1] == 0 || cell[1] == columnsZ - 1;
            if (hidden != null && xEdge && (hidden == Side.X_MAX) == (cell[0] == columnsX - 1)) continue;
            float size = between(GoreTuning.CHUNK_MIN, GoreTuning.CHUNK_MAX);
            float cx = x0 + (cell[0] + 0.5F) * CELL;
            float cz = z0 + (cell[1] + 0.5F) * CELL;
            float out = size * 0.35F;
            if (xEdge) cx += Math.signum(cx - (x0 + x1) / 2) * out;
            if (zEdge) cz += Math.signum(cz) * out;
            float from = Math.min(columns[cell[0]][cell[1]], boneEnd) - size * 0.4F;
            grain = random.nextInt(32);
            GoreMaterial sides = random.nextFloat() < 0.7F ? GoreMaterial.MUSCLE : GoreMaterial.FAT;
            GoreMaterial end = sides == GoreMaterial.FAT ? GoreMaterial.FAT : GoreMaterial.MUSCLE_END;
            // A lump, and a smaller one grown out of it: not a plain cube.
            box(cx - size / 2, cx + size / 2, from, from + size, cz - size / 2, cz + size / 2, sides, end, 0.95F);
            float small = size * 0.62F;
            float sx = cx + between(-0.3F, 0.3F) * size;
            float sz = cz + between(-0.3F, 0.3F) * size;
            if (!coarse) box(sx - small / 2, sx + small / 2, from + size * 0.55F, from + size * 0.55F + small, sz - small / 2, sz + small / 2, sides, end, 0.88F);
        }
    }
}
