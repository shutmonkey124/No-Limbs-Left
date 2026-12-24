package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.limb.BodyKind;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The inside of a body split in half, as one half shows it: not a flat cut but a relief, in cells half a
 * pixel across like the torn limbs' ({@link TornMesh}), drawn after two plans seen from the side
 * ({@link #HEAD}, {@link #TORSO}): the rim of fat under the skin, the skull's shell, splintered, around
 * the folds of the brain, the hollow of the nose and mouth, teeth and tongue; the breastbone, the ribs
 * against the back of the hollow chest, their broken ends sticking out, the lungs, the heart on the left,
 * the liver on the right, the guts, the spine with its discs and cord, the pelvis. Each cell lies on the
 * tear's surface, which both halves share, or as deep under it as what it is made of. Without gore, or for
 * a body that does not bleed, the same shape, hollow, in the body's own texels: no flesh, no red.
 *
 * <p>Flat, before the bend: {@link SplitMesh} places it each frame. Cached.
 */
final class SplitRelief {

    /**
     * A quad of the relief: corners of {tear (x of the tear's surface there, model pixels), depth (into the
     * half), y, z, u, v, row (the height whose tear it follows)}, its normal with x out of the half, its colour (ARGB).
     */
    record Facet(float[][] corners, float normalOut, float normalY, float normalZ, int color) {}

    /** The extent of a head's or a torso's box (model pixels). */
    record Box(float minY, float maxY, float minZ, float maxZ) {

        /** Rounded, so that a box placed again a hair off is the same. */
        Box rounded() {
            return new Box(round(minY), round(maxY), round(minZ), round(maxZ));
        }

        private static float round(float x) {
            return Math.round(x * 32.0F) / 32.0F;
        }
    }

    /** The head from its left, the face to the left of the plan, a cell per letter ({@link #stuff}). */
    private static final String[] HEAD = {
            "################",
            "#BBBBBBBBBBBBBB#",
            "#BbbbgbbbgbbbbB#",
            "#BbgbbbgbbbgbbB#",
            "#BbbbgbbbgbbbbB#",
            "#BBbgbbgbbgbbgB#",
            "#mBBbbgbbbgbbbB#",
            "#ommmBbbbgcccbB#",
            "#oommmBBbbccccB#",
            "mmooommmBBccBBm#",
            "#mBBBmmmmmVvmmm#",
            "mTooooomo.Vvmmm#",
            "#oottttommVvmmm#",
            "mTmttttm.oVvmmm#",
            "#mmttttmm.Vvmmm#",
            "##mmmmmmmoVvmm##"
    };
    /** The torso the same way: H, the heart on the left half and lung on the right; L, liver on the right half and stomach on the left. */
    private static final String[] TORSO = {
            "#mmomVv#",
            "#BmomVv#",
            "#moomDm#",
            "#RRRRVv#",
            "#mlloVm#",
            "#mlllDv#",
            "#RRRRVv#",
            "#mHHlVm#",
            "#HHHlDv#",
            "#RRRRVv#",
            "#HHllVm#",
            "#mlloDv#",
            "#RRRRVv#",
            "#mLLLVm#",
            "#LLLLDv#",
            "#mLLiVv#",
            "#iijiVm#",
            "#jiijDv#",
            "#iijiVv#",
            "#ijiiVm#",
            "#iijiDv#",
            "#miijVv#",
            "#PmmmmP#",
            "#PPmmPP#"
    };
    private static final int MAX_CACHED = 12;

    private record Key(Box box, boolean head, boolean left, int seed, boolean gore, BodyKind kind, float u, float v) {}

    private static final Map<Key, List<Facet>> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, List<Facet>> eldest) {
            return size() > MAX_CACHED;
        }
    };

    /** What a cell is made of: its tile, tint, brightness without gore, and how deep it lies (how much more or less, cell by cell). */
    private record Stuff(GoreMaterial material, int tint, float shade, float depth, float jitter, boolean bone) {}

    private static final int WHITE = 0xFFFFFF;
    /** Over the dry bone's chalk: living bone. */
    private static final int IVORY = 0xF6E8C8;
    private static final int FAT = 0xB4705A;
    private static final int VERTEBRA = 0xDCC8AC;
    private static final int DISC = 0xA87068;
    private static final int CORD = 0x9A5048;
    /** Bone with blood on it, and the share of its cells that are. */
    private static final int BLOODY = 0xB04A40;
    private static final float BLOODIED = 0.4F;
    private static final int BRAIN = 0xC07A74;
    private static final int GROOVE = 0x6E3434;
    /** Over the tiles of the organs: blood on them, so that the bone stays the palest. */
    private static final int ORGAN = 0xD0928A;
    private static final int LUNG = 0x9A4A48;
    private static final int LIVER = 0x86403A;
    private static final int TONGUE = 0xE08A82;

    private final SplitPose pose;
    private final float side;
    private final boolean gore;
    private final BodyKind kind;
    private final float[] ownUv;
    private final List<Facet> facets = new ArrayList<>();

    private SplitRelief(SplitPose pose, float side, boolean gore, BodyKind kind, float[] ownUv) {
        this.pose = pose;
        this.side = side;
        this.gore = gore;
        this.kind = kind;
        this.ownUv = ownUv;
    }

    /**
     * The inside of the half {@code side} of the head (or torso) of box {@code box}, torn as {@code pose}
     * says; {@code ownUv} the texel of the body's texture it shows without gore.
     */
    static List<Facet> of(Box box, boolean head, float side, SplitPose pose, boolean gore, BodyKind kind, float @Nullable [] ownUv) {
        float[] uv = ownUv == null ? new float[2] : ownUv;
        Box rounded = box.rounded();
        Key key = new Key(rounded, head, side > 0.0F, pose.seed(), gore, kind, uv[0], uv[1]);
        List<Facet> facets = CACHE.get(key);
        if (facets == null) {
            SplitRelief relief = new SplitRelief(pose, side, gore, kind, uv);
            relief.build(rounded, head);
            facets = List.copyOf(relief.facets);
            CACHE.put(key, facets);
        }
        return facets;
    }

    private Stuff stuff(char c) {
        boolean left = side > 0.0F;
        if (kind == BodyKind.WOOD) return new Stuff(GoreMaterial.FLESH, WHITE, 0.55F, 0.12F, 0.1F, true);
        // Without flesh, what is soft is not there.
        if (!gore && "bgctlHLij".indexOf(c) >= 0) c = '.';
        return switch (c) {
            case '#' -> new Stuff(GoreMaterial.FAT, FAT, 0.62F, 0.05F, 0.0F, false);
            case 'B' -> new Stuff(GoreMaterial.BONE_DRY, IVORY, 0.85F, 0.06F, 0.1F, true);
            case 'S', 'P' -> new Stuff(GoreMaterial.BONE, WHITE, 0.85F, 0.06F, 0.1F, true);
            case 'R' -> new Stuff(GoreMaterial.BONE_DRY, IVORY, 0.85F, 0.85F, 0.1F, true);
            case 'T' -> new Stuff(GoreMaterial.DISC, WHITE, 0.95F, 0.0F, 0.0F, false);
            case 'V' -> new Stuff(GoreMaterial.VERTEBRA, VERTEBRA, 0.8F, 0.08F, 0.12F, true);
            case 'D' -> new Stuff(GoreMaterial.DISC, DISC, 0.6F, 0.25F, 0.0F, false);
            case 'v' -> new Stuff(GoreMaterial.DISC, CORD, 0.45F, 0.5F, 0.0F, false);
            case 'b' -> new Stuff(GoreMaterial.BRAIN, ORGAN, 0.3F, 0.3F, 0.08F, false);
            case 'g' -> new Stuff(GoreMaterial.BRAIN, GROOVE, 0.3F, 0.6F, 0.06F, false);
            case 'c' -> new Stuff(GoreMaterial.FLESH, BRAIN, 0.3F, 0.45F, 0.2F, false);
            case 't' -> new Stuff(GoreMaterial.WOUND_EDGE, TONGUE, 0.3F, 0.1F, 0.1F, false);
            case 'l' -> new Stuff(GoreMaterial.LUNG, ORGAN, 0.3F, 1.0F, 0.15F, false);
            case 'H' -> left ? new Stuff(GoreMaterial.WOUND_EDGE, WHITE, 0.3F, 0.15F, 0.2F, false) : new Stuff(GoreMaterial.LUNG, ORGAN, 0.3F, 0.95F, 0.15F, false);
            case 'L' -> left ? new Stuff(GoreMaterial.SINEW, LUNG, 0.3F, 0.45F, 0.2F, false) : new Stuff(GoreMaterial.FLESH_DARK, LIVER, 0.3F, 0.1F, 0.15F, false);
            case 'i' -> new Stuff(GoreMaterial.GUT, ORGAN, 0.3F, 0.15F, 0.15F, false);
            case 'j' -> new Stuff(GoreMaterial.GUT, GROOVE, 0.3F, 0.65F, 0.1F, false);
            case 'o' -> new Stuff(GoreMaterial.CAVITY, WHITE, 0.25F, 1.35F, 0.2F, false);
            case '.' -> new Stuff(gore ? GoreMaterial.CLOT : GoreMaterial.CAVITY, WHITE, 0.25F, 1.1F, 0.2F, false);
            default -> new Stuff(GoreMaterial.FLESH, WHITE, 0.42F, 0.25F, 0.1F, false);
        };
    }

    /** One cell: what it is made of, where the tear runs there, how deep it lies, the row whose tear it follows, its texel. */
    private record Cell(Stuff stuff, float tear, float depth, float row, float[] uv, int color) {
        float x(float side) {
            return side * tear + depth;
        }
    }

    private void build(Box box, boolean head) {
        String[] plan = head ? HEAD : TORSO;
        int rows = Math.max(1, Math.round((box.maxY() - box.minY()) / SplitTuning.CELL));
        int columns = Math.max(2, Math.round((box.maxZ() - box.minZ()) / SplitTuning.CELL));
        float height = (box.maxY() - box.minY()) / rows;
        float depth = (box.maxZ() - box.minZ()) / columns;
        Cell[][] cells = new Cell[rows][columns];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                char letter = plan[Math.min(plan.length - 1, r * plan.length / rows)].charAt(Math.min(plan[0].length() - 1, c * plan[0].length() / columns));
                // A skeleton is hollow: only its bones.
                if (kind == BodyKind.BONE && "#BSPRTVD".indexOf(letter) < 0) continue;
                cells[r][c] = cell(letter, r, c, rows, columns, box.minY() + (r + 0.5F) * height, box.minZ() + (c + 0.5F) * depth, head);
            }
        }
        for (int r = 0; r < rows; r++) {
            float y0 = box.minY() + r * height;
            for (int c = 0; c < columns; c++) {
                float z0 = box.minZ() + c * depth;
                Cell cell = cells[r][c];
                if (cell == null) continue;
                facet(cell, cell, cell, new float[][] {{y0, z0}, {y0 + height, z0}, {y0 + height, z0 + depth}, {y0, z0 + depth}}, 0, 1.0F, 0.0F, 0.0F);
                if (r + 1 < rows) step(cell, cells[r + 1][c], new float[][] {{y0 + height, z0}, {y0 + height, z0 + depth}}, 1.0F, 0.0F);
                if (c + 1 < columns) step(cell, cells[r][c + 1], new float[][] {{y0, z0 + depth}, {y0 + height, z0 + depth}}, 0.0F, 1.0F);
            }
        }
        for (int r = 0; r < rows; r++) {
            String line = plan[Math.min(plan.length - 1, r * plan.length / rows)];
            float y0 = box.minY() + r * height;
            // The ribs: broken off the breastbone and the spine, the longer end on one half or the other.
            if (!head && line.charAt(1) == 'R') {
                float half = SplitPose.noise(pose.seed() + 31, r) * side;
                stick(cells[r][1], y0 + 0.05F, y0 + height + 0.1F, box.minZ() + depth, box.minZ() + 2.1F * depth, half, r);
                stick(cells[r][columns - 4], y0, y0 + height + 0.05F, box.maxZ() - 4.0F * depth, box.maxZ() - 3.1F * depth, -half, r + 100);
            }
            for (int c = 1; c < columns - 1; c++) {
                if (cells[r][c] == null || !cells[r][c].stuff.bone() || SplitPose.noise(pose.seed() + 32 + r, c + (head ? 0 : 50)) < 1.0F - 2.0F * SplitTuning.SPLINTERS) continue;
                float out = SplitTuning.SPLINTER_OUT * (0.4F + 0.6F * Math.abs(SplitPose.noise(pose.seed() + 33 + r, c)));
                if (SplitPose.noise(pose.seed() + 34 + r, c) * side > 0.0F && cells[r][c].depth < 0.4F) {
                    box(cells[r][c], y0, y0 + height, box.minZ() + (c + 0.15F) * depth, box.minZ() + (c + 0.85F) * depth, out);
                }
            }
        }
    }

    /** A broken rib's end, sticking out of the cut; {@code half} (-1 to 1): the longer on the half where it is positive. */
    private void stick(@Nullable Cell cell, float y0, float y1, float z0, float z1, float half, int pick) {
        if (kind == BodyKind.WOOD || cell == null) return;
        float out = half > 0.0F ? Mth.lerp(half, SplitTuning.RIB_OUT_MIN, SplitTuning.RIB_OUT_MAX) : 0.1F;
        box(cell, y0, y1, z0, z1, out);
        // Its tip splintered: thinner, a little further.
        if (half > 0.35F) box(cell, y0 + 0.1F * (1 + (pick & 1)), y0 + 0.1F * (3 + (pick & 1)), z0 + 0.12F, z1 - 0.15F, out + 0.3F);
    }

    private Cell cell(char letter, int r, int c, int rows, int columns, float y, float z, boolean head) {
        Stuff stuff = stuff(letter);
        int seed = pose.seed();
        boolean rim = c == 0 || c == columns - 1 || head && r == 0;
        int pick = r * 64 + c + (head ? 0 : 4096);
        // What varies does so in patches of a pixel, not cell by cell: it reads as stuff, not as noise.
        int patch = r / 2 * 64 + c / 2 + (head ? 0 : 4096);
        float tear;
        if (head && r == 0 && c > 0 && c < columns - 1) tear = pose.crownEdge(z);
        else if (rim) tear = pose.skinEdge(y);
        else if (kind == BodyKind.WOOD) tear = pose.wander(y) + 0.5F * SplitPose.noise(seed + 40, c);
        else if (stuff.bone()) tear = pose.wander(y) + 0.3F * SplitPose.noise(seed + 41, (r / 2) * 64 + c / 2);
        else tear = pose.wander(y) + 0.12F * SplitPose.noise(seed + 42, (r / 2) * 64 + c / 2);
        // Depths in steps: what lies side by side is mostly level.
        float depth = Math.max(0.04F, stuff.depth() + stuff.jitter() * Math.round(2.0F * SplitPose.noise(seed + 43 + (side > 0.0F ? 1 : 0), patch)) / 2.0F);
        float shade = Math.max(SplitTuning.DARKEST, 1.0F - SplitTuning.DEPTH_SHADE * depth);
        float[] uv;
        int color;
        if (gore) {
            GoreMaterial material = stuff.material();
            // Bone, sinew and flesh have a grain down their tile: along the body.
            float u = material.u() + Math.floorMod(c + seed, material.width());
            float v = material.v() + Math.floorMod(r + (seed >> 4), material.height());
            uv = new float[] {(u + 0.02F) / GoreMaterial.TEXTURE_SIZE, (v + 0.02F) / GoreMaterial.TEXTURE_SIZE,
                    (u + 0.98F) / GoreMaterial.TEXTURE_SIZE, (v + 0.98F) / GoreMaterial.TEXTURE_SIZE};
            // The skull's shell and the ribs stay pale: they are what the eye reads the rest by.
            boolean bloody = stuff.bone() && letter != 'B' && letter != 'R' && SplitPose.noise(seed + 45, patch) < 2.0F * BLOODIED - 1.0F;
            color = tinted(bloody ? BLOODY : stuff.tint(), shade);
        } else {
            uv = new float[] {ownUv[0], ownUv[1], ownUv[0], ownUv[1]};
            float grain = kind == BodyKind.WOOD ? 0.12F * SplitPose.noise(seed + 44, c) : 0.06F * SplitPose.noise(seed + 44, pick);
            color = GoreFaces.grey((stuff.shade() + grain) * shade);
        }
        return new Cell(stuff, tear, depth, y, uv, color);
    }

    private static int tinted(int tint, float shade) {
        int r = Math.round((tint >> 16 & 0xFF) * shade);
        int g = Math.round((tint >> 8 & 0xFF) * shade);
        int b = Math.round((tint & 0xFF) * shade);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** The wall between two cells side by side, at the heights and depths {@code edge} (its two ends), in what stands out more. */
    private void step(Cell a, @Nullable Cell b, float[][] edge, float alongY, float alongZ) {
        if (b == null) return;
        float difference = a.x(side) - b.x(side);
        if (Math.abs(difference) < 0.02F) return;
        // Smaller x (times the side) stands out further: its wall looks towards the other cell.
        Cell proud = difference < 0.0F ? a : b;
        float sign = difference < 0.0F ? 1.0F : -1.0F;
        facet(proud, a, b, new float[][] {edge[0], edge[1], edge[1], edge[0]}, 2, 0.0F, sign * alongY, sign * alongZ);
    }

    /** A quad in {@code look}'s texel: its first {@code split} corners (all if 0) on {@code a}'s surface, the rest on {@code b}'s. */
    private void facet(Cell look, Cell a, Cell b, float[][] at, int split, float out, float normalY, float normalZ) {
        float[][] corners = new float[4][];
        for (int i = 0; i < 4; i++) {
            Cell on = split == 0 || i < split ? a : b;
            corners[i] = new float[] {on.tear, on.depth, at[i][0], at[i][1], look.uv[i == 0 || i == 1 ? 0 : 2], look.uv[i == 0 || i == 3 ? 1 : 3], on.row};
        }
        facets.add(new Facet(corners, out, normalY, normalZ, look.color));
    }

    /** A piece of {@code cell}'s stuff sticking out of the cut by {@code out}: a box's five faces. */
    private void box(Cell cell, float y0, float y1, float z0, float z1, float out) {
        Cell end = new Cell(cell.stuff, cell.tear, -out, cell.row, cell.uv, gore ? tinted(cell.stuff.tint(), 1.0F) : GoreFaces.grey(cell.stuff.shade()));
        facet(end, end, end, new float[][] {{y0, z0}, {y1, z0}, {y1, z1}, {y0, z1}}, 0, 1.0F, 0.0F, 0.0F);
        facet(end, end, cell, new float[][] {{y0, z0}, {y0, z1}, {y0, z1}, {y0, z0}}, 2, 0.0F, -1.0F, 0.0F);
        facet(end, end, cell, new float[][] {{y1, z0}, {y1, z1}, {y1, z1}, {y1, z0}}, 2, 0.0F, 1.0F, 0.0F);
        facet(end, end, cell, new float[][] {{y0, z0}, {y1, z0}, {y1, z0}, {y0, z0}}, 2, 0.0F, 0.0F, -1.0F);
        facet(end, end, cell, new float[][] {{y0, z1}, {y1, z1}, {y1, z1}, {y0, z1}}, 2, 0.0F, 0.0F, 1.0F);
    }

    /** {@code facets} of the half {@code side} as {@code pose} opens and bends them, added to {@code into}: those the crack has not reached left out. */
    static void place(List<Facet> facets, float side, SplitPose pose, List<TornMesh.Quad> into) {
        Vector3f at = new Vector3f();
        for (Facet facet : facets) {
            float top = Float.MAX_VALUE;
            float bottom = -Float.MAX_VALUE;
            float middle = 0.0F;
            for (float[] c : facet.corners()) {
                top = Math.min(top, c[2]);
                bottom = Math.max(bottom, c[2]);
                middle += c[2] / 4.0F;
            }
            if (top >= pose.crack()) continue;
            float[][] corners = new float[4][];
            for (int i = 0; i < 4; i++) {
                float[] c = facet.corners()[i];
                pose.place(side, c[0] * pose.torn(c[6]) + side * c[1], Math.min(c[2], pose.crack()), c[3], at);
                corners[i] = new float[] {at.x, at.y, at.z, c[4], c[5]};
            }
            Vector3f normal = SplitPose.turned(pose.turn(side, middle), -side * facet.normalOut(), facet.normalY(), facet.normalZ(), new Vector3f());
            into.add(new TornMesh.Quad(corners, normal, facet.color()));
        }
    }
}
