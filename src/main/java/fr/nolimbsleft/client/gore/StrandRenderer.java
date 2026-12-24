package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.render.DrawTarget;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws what hangs out of a torn end ({@link TornMesh.Strand}: tendons, vessels, sheets of tissue) as a
 * few jointed pieces that leave the wound the way they were torn, then give in to their weight, trail
 * behind the body's motion and never quite hold still. A function of the frame's time and motion alone:
 * nothing is kept from one frame to the next.
 */
final class StrandRenderer {

    /**
     * What moves the strands, in the piece's own space: {@code down} (a unit vector), {@code drag} (added to
     * it: they trail that way), {@code time} (ticks), and the ground they come to lie on, if any: the
     * points {@code p} (model pixels) with {@code down.dot(p) = ground}; not a number for none.
     */
    record Sway(Vector3fc down, Vector3fc drag, float time, float ground) {}

    private static final int PIECES = 4;
    /** Its end is this share of its width. */
    private static final float TAPER = 0.55F;
    private static final float WET_LIFT = 1.2F;
    private static final float[][] AROUND = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private StrandRenderer() {}

    static void draw(DrawTarget target, PoseStack poseStack, BloodLook blood, List<TornMesh.Strand> strands, @Nullable Sway sway, int tint, int light, int overlay) {
        draw(target, poseStack, blood, strands, sway, 1.0F, tint, light, overlay);
    }

    /** The same, only {@code out} (0 to 1) of their length out of the wound yet. */
    static void draw(DrawTarget target, PoseStack poseStack, BloodLook blood, List<TornMesh.Strand> strands, @Nullable Sway sway, float out, int tint, int light,
                     int overlay) {
        if (strands.isEmpty() || sway == null || out <= 0.0F) return;
        target.draw(poseStack, RenderType.entityCutoutNoCull(blood.gore()), (pose, buffer) -> {
            List<TornMesh.Quad> quads = new ArrayList<>(strands.size() * (PIECES * 4 + 1));
            add(quads, strands, sway, out);
            GoreQuads.emit(quads, pose, buffer, light, overlay, tint);
        });
    }

    /** Adds {@code strands} to {@code into}, as quads of the gore texture in the piece's space. */
    static void add(List<TornMesh.Quad> into, List<TornMesh.Strand> strands, Sway sway, float out) {
        for (TornMesh.Strand strand : strands) add(into, strand, sway, out);
    }

    private static void add(List<TornMesh.Quad> into, TornMesh.Strand strand, Sway sway, float out) {
        float step = strand.length() * out / PIECES;
        float idle = GoreTuning.STRAND_IDLE;
        float swingX = idle * Mth.sin(sway.time() * 0.11F + strand.phase());
        float swingZ = idle * Mth.sin(sway.time() * 0.083F + strand.phase() * 2.3F);
        Vector3f at = new Vector3f(strand.root());
        Vector3f direction = new Vector3f();
        Vector3f[] before = ring(strand, at, new Vector3f(strand.out()), 1.0F);
        GoreMaterial material = strand.material();
        float texelsWide = Math.min(Math.max(1.0F, strand.width() * GoreTuning.GORE_TEXELS_PER_PIXEL), material.width() - strand.u());
        float u0 = (material.u() + strand.u()) / GoreMaterial.TEXTURE_SIZE;
        float u1 = u0 + texelsWide / GoreMaterial.TEXTURE_SIZE;
        // Its end is the tile's bottom, as long as its own texels go.
        float texelsLong = Math.min(material.height(), strand.length() * GoreTuning.GORE_TEXELS_PER_PIXEL * 2.0F);
        for (int i = 0; i < PIECES; i++) {
            float give = (i + 1.0F) / PIECES;
            direction.set(strand.out()).mul(1.0F - 0.85F * give)
                    .add(sway.down().x() * give * 0.9F, sway.down().y() * give * 0.9F, sway.down().z() * give * 0.9F)
                    .add(sway.drag().x() * give, sway.drag().y() * give, sway.drag().z() * give)
                    .add(swingX * give, 0.0F, swingZ * give).normalize();
            at.add(direction.x * step, direction.y * step, direction.z * step);
            if (!Float.isNaN(sway.ground())) {
                float below = at.dot(sway.down()) - (sway.ground() - strand.depth() / 2.0F - GoreTuning.STRAND_LIFT);
                if (below > 0.0F) at.sub(sway.down().x() * below, sway.down().y() * below, sway.down().z() * below);
            }
            Vector3f[] after = ring(strand, at, direction, Mth.lerp(give, 1.0F, TAPER));
            float v0 = (material.v() + material.height() - texelsLong * (1.0F - (float) i / PIECES)) / GoreMaterial.TEXTURE_SIZE;
            float v1 = (material.v() + material.height() - texelsLong * (1.0F - give)) / GoreMaterial.TEXTURE_SIZE;
            int color = GoreFaces.grey(0.8F + 0.2F * give);
            if (strand.depth() == 0.0F) {
                quad(into, before[0], before[1], after[1], after[0], u0, u1, v0, v1, color);
            } else {
                for (int face = 0; face < 4; face++) {
                    int next = (face + 1) % 4;
                    quad(into, before[face], before[next], after[next], after[face], u0, u1, v0, v1, color);
                }
                if (i == PIECES - 1) quad(into, after[0], after[1], after[2], after[3], u0, u1, v1 - 1.0F / GoreMaterial.TEXTURE_SIZE, v1, color);
            }
            before = after;
        }
    }

    /** The strand's four corners round {@code at}, across {@code direction}, {@code share} of its width; a sheet's two sides first. */
    private static Vector3f[] ring(TornMesh.Strand strand, Vector3f at, Vector3f direction, float share) {
        Vector3f across = new Vector3f(Mth.cos(strand.phase()), 0.0F, Mth.sin(strand.phase()));
        across.sub(new Vector3f(direction).mul(across.dot(direction)));
        if (across.lengthSquared() < 1.0E-4F) across.set(0.0F, 0.0F, 1.0F);
        across.normalize();
        Vector3f thick = new Vector3f(direction).cross(across).normalize().mul(strand.depth() / 2.0F * share);
        across.mul(strand.width() / 2.0F * share);
        Vector3f[] ring = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            ring[i] = new Vector3f(at).add(across.x * AROUND[i][0] + thick.x * AROUND[i][1], across.y * AROUND[i][0] + thick.y * AROUND[i][1],
                    across.z * AROUND[i][0] + thick.z * AROUND[i][1]);
        }
        return ring;
    }

    private static void quad(List<TornMesh.Quad> into, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float u1, float v0, float v1, int color) {
        Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
        if (normal.lengthSquared() < 1.0E-10F) normal.set(0.0F, -1.0F, 0.0F);
        normal.normalize().add(0.0F, -WET_LIFT, 0.0F).normalize();
        into.add(new TornMesh.Quad(new float[][] {{a.x, a.y, a.z, u0, v0}, {b.x, b.y, b.z, u1, v0}, {c.x, c.y, c.z, u1, v1}, {d.x, d.y, d.z, u0, v1}},
                normal, color));
    }
}
