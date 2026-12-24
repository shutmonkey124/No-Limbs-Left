package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.NoLimbsLeft;
import net.minecraft.resources.ResourceLocation;

/**
 * The pictures of the mod's blood on blocks and bodies, {@code textures/entity/blood_splatter.png} (128 by
 * 64 texels), made by {@code tools/gore_textures.py}: keep both in step.
 */
public enum BloodPicture {
    /** Round splats, thrown out in spikes. */
    SPLAT(4, 0, 0, 16, 16),
    SMEAR(3, 0, 16, 16, 16),
    /** Blood run down a body, under a wound. */
    BODY_RUN(2, 48, 16, 8, 16),
    /** Landed at a slant, or dragged: towards the right. */
    STREAK(1, 64, 0, 32, 16),
    STREAK_LOW(1, 64, 16, 32, 16),
    POOL(2, 0, 32, 32, 32),
    SPRAY(2, 64, 32, 16, 16),
    /** One drip down a wall, its heavy end at the bottom. */
    WALL_RUN(4, 96, 0, 8, 32);

    public static final ResourceLocation TEXTURE = NoLimbsLeft.id("textures/entity/blood_splatter.png");
    private static final float SHEET_WIDTH = 128.0F;
    private static final float SHEET_HEIGHT = 64.0F;

    private final int variants;
    private final int u;
    private final int v;
    private final int width;
    private final int height;

    /** {@code variants} pictures side by side. */
    BloodPicture(int variants, int u, int v, int width, int height) {
        this.variants = variants;
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    /** The texture coordinate {@code along} the width (0 to 1) of picture {@code variant} (any number). */
    public float u(int variant, float along) {
        return (u + width * (Math.floorMod(variant, variants) + along)) / SHEET_WIDTH;
    }

    public float v(float down) {
        return (v + height * down) / SHEET_HEIGHT;
    }
}
