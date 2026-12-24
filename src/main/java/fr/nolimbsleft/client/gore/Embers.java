package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.render.DrawTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/**
 * What glows in the broken core of an iron golem ({@link TornMesh.Layer#GLOW}): it pulses slowly in the dark while the golem
 * lives; in what is torn off it, and once its head is off, it has gone out.
 */
final class Embers {

    private static final int BLOCK_LIGHT = 0xFF;

    private Embers() {}

    /** Draws {@code mesh}'s, {@code alive} or out. */
    static void draw(DrawTarget target, PoseStack poseStack, TornMesh mesh, boolean alive, int light, int overlay) {
        if (mesh.quads(TornMesh.Layer.GLOW).isEmpty()) return;
        ClientLevel level = Minecraft.getInstance().level;
        float colour = GoreTuning.EMBER_OUT;
        if (alive && level != null) {
            colour = 0.85F + 0.15F * Mth.sin(Mth.TWO_PI * StumpRenderer.time(level) / GoreTuning.EMBER_PERIOD);
            light = light & ~BLOCK_LIGHT | Math.max(light & BLOCK_LIGHT, GoreTuning.EMBER_LIGHT << 4);
        }
        GoreQuads.draw(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), mesh.quads(TornMesh.Layer.GLOW), GoreQuads.Bend.NONE,
                GoreFaces.grey(colour), light, overlay);
    }
}
