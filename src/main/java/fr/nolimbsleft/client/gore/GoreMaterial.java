package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.NoLimbsLeft;
import net.minecraft.resources.ResourceLocation;

/**
 * The tiles of the mod's gore texture, {@code textures/entity/gore.png} (128 by 128 texels), made by
 * {@code tools/gore_textures.py}: keep both in step.
 */
public enum GoreMaterial {
    FLESH(0, 0, 32, 16),
    FLESH_DARK(32, 0, 32, 16),
    FAT(0, 16, 16, 16),
    SINEW(16, 16, 16, 16),
    BONE(32, 16, 16, 16),
    MARROW(48, 16, 16, 16),
    BLOOD(0, 32, 16, 16),
    CLOT(16, 32, 16, 16),
    WOUND_EDGE(32, 32, 16, 16),
    VERTEBRA(48, 32, 16, 16),
    DISC(0, 48, 16, 16),
    CAVITY(16, 48, 16, 16),
    /** The thickness of torn skin, and its underside. */
    DERMIS(32, 48, 16, 16),
    CARTILAGE(48, 48, 16, 16),
    // Fibres down the tile, its bottom the torn end: for what runs along a limb, or hangs or is stretched from it.
    MUSCLE(64, 0, 32, 32),
    TENDON(96, 0, 16, 32),
    /** A torn sheet of skin or tissue, with holes. */
    MEMBRANE(112, 0, 16, 32),
    /** Muscle torn across. */
    MUSCLE_END(64, 32, 32, 16),
    BONE_BREAK(96, 32, 16, 16),
    MARROW_CORE(112, 32, 16, 16),
    /** Arteries on its left half, veins on its right. */
    VESSEL(64, 48, 16, 32),
    FAT_STRAND(80, 48, 16, 32),
    // Bodies of bone or wood, broken: nothing red, shown without gore too.
    BONE_DRY(96, 48, 16, 16),
    MARROW_DRY(112, 48, 16, 16),
    WOOD_RAW(96, 64, 16, 32),
    /** A creeper's: the powder in it, the thickness of its leafy skin, and the stalks through its neck. */
    POWDER(112, 112, 16, 16),
    LEAF(96, 112, 16, 16),
    STALK(112, 80, 16, 32),
    // What a split body holds.
    BRAIN(0, 64, 16, 16),
    GUT(16, 64, 16, 16),
    LUNG(32, 64, 16, 16),
    // An iron golem, torn: its plates' edges, its cast core, the dark between them, the core's ember, its vines.
    IRON_RAW(0, 96, 32, 16),
    IRON_CAST(32, 96, 16, 16),
    IRON_HOLLOW(48, 96, 16, 16),
    EMBER(64, 96, 16, 16),
    VINE(80, 96, 16, 32);

    public static final ResourceLocation TEXTURE = NoLimbsLeft.id("textures/entity/gore.png");
    public static final float TEXTURE_SIZE = 128.0F;

    private final int u;
    private final int v;
    private final int width;
    private final int height;

    GoreMaterial(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    /** Whether its texels run on from face to face, along a bundle of muscle, a tendon or a bone. */
    boolean hasGrain() {
        return switch (this) {
            case MUSCLE, MUSCLE_END, TENDON, BONE, BONE_BREAK, FAT, DERMIS, CARTILAGE, BONE_DRY, WOOD_RAW, IRON_RAW, VINE, STALK -> true;
            default -> false;
        };
    }

    /** Left edge of the tile, texels. */
    public int u() {
        return u;
    }

    public int v() {
        return v;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }
}
