package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Draws the torn-off heads and their spines, in their body's texture and shape ({@link BodyLooks}), after
 * the world's entities ({@code ClientEvents}), in world - camera coordinates, from
 * {@link Decapitations#drawn}: each head as its {@link HeadPlacement} puts it, in the grabber's hand or
 * thrown (its {@link SeveredLimb} draws only its shadow), and each vertebra turned as its link of the
 * chain ({@link SpineMesh}). One placement for both, so the spine always hangs from the head as drawn.
 */
public final class HeadRenderer {

    private HeadRenderer() {}

    /** Draws into {@code target}, {@code view} placing world - {@code camera} coordinates, at {@code partialTick}. */
    public static void draw(DrawTarget target, PoseStack view, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        int overlay = OverlayTexture.NO_OVERLAY;
        for (Decapitations.DrawnHead head : Decapitations.drawn(partialTick)) {
            boolean gore = ClientConfig.gore() && head.kind().bleeds();
            BodyLooks.Look look = BodyLooks.of(head.owner());
            ResourceLocation skin = look.texture();
            int seed = head.owner().hashCode();
            HeadPlacement placement = head.placement();
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(placement.center()));
            TornMesh mesh = TornMesh.of(Limb.HEAD, look.shape(), seed, TornMesh.Part.SEVERED, gore);
            view.pushPose();
            Vec3 at = placement.center().subtract(camera);
            view.translate(at.x, at.y, at.z);
            Poses.rotate(view, placement.rotation());
            // Model space, as the living entity renderer turns it: x and y flipped, the player's scale.
            float scale = Limb.PIXEL * 16.0F * placement.scale();
            view.scale(-scale, -scale, scale);
            Vector3fc center = mesh.center();
            float skullCenter = head.kind() == BodyKind.FLESH ? placement.middle() : center.y();
            view.translate(-center.x() / 16.0F, -skullCenter / 16.0F, -center.z() / 16.0F);
            GoreQuads.draw(target, view, RenderType.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SKIN), light, overlay);
            GoreQuads.draw(target, view, RenderType.entityTranslucent(skin), mesh.quads(TornMesh.Layer.SLEEVE), light, overlay);
            if (head.kind() == BodyKind.CHITIN) SpiderGore.eyes(look.shape(), view, target, light, overlay);
            RenderType wound = RenderType.entityCutoutNoCull(BloodLook.of(head.kind()).gore());
            RenderType inside = gore || !head.kind().isSoft() ? wound : RenderType.entityTranslucent(skin);
            RenderType bones = SpineMesh.isInGoreTexture(gore, look.shape()) ? wound : RenderType.entityTranslucent(skin);
            if (gore) GoreQuads.drawClosed(target, view, wound, mesh.quads(TornMesh.Layer.GORE), light, overlay);
            GoreQuads.drawClosed(target, view, wound, mesh.quads(TornMesh.Layer.BREAK), light, overlay);
            Embers.draw(target, view, mesh, false, light, overlay);
            if (gore) StrandRenderer.draw(target, view, BloodLook.of(head.kind()), mesh.strands(), sway(head.placement().rotation(), StumpRenderer.time(level)), GoreQuads.UNTINTED, light, overlay);
            HeadGear.draw(target, view, head.gear(), light, overlay);
            if (head.tear() != null) GoreQuads.draw(target, view, inside, NeckTearRenderer.shredsUnderHead(head.tear(), look.shape(), seed, gore), light, overlay);
            view.popPose();
            if (head.tear() != null && head.hole() != null) threads(target, view, camera, head, look.shape(), seed, gore, inside, scale, light);
            Vec3[] nodes = head.nodes();
            for (int i = 0; i < nodes.length - 1; i++) {
                // Still in the body, past the hole the head pulls it out of: its spines would show through the back.
                if (head.inBody() && nodes[i].subtract(head.hole()).dot(nodes[0].subtract(head.hole())) < 0.0) continue;
                Vec3 middle = nodes[i].add(nodes[i + 1]).scale(0.5);
                view.pushPose();
                Vec3 v = middle.subtract(camera);
                view.translate(v.x, v.y, v.z);
                Poses.rotate(view, head.turns()[i]);
                view.scale(scale, scale, scale);
                GoreQuads.drawClosed(target, view, bones, SpineMesh.of(i, seed, gore, look.shape()),
                        LevelRenderer.getLightColor(level, BlockPos.containing(middle)), overlay);
                view.popPose();
            }
        }
    }

    /** What moves the strands hanging out of the neck of a head turned by {@code rotation}, in its own space: the world's down. */
    private static StrandRenderer.Sway sway(Quaternionfc rotation, float time) {
        Vector3f down = new Quaternionf(rotation).conjugate().transform(new Vector3f(0.0F, -1.0F, 0.0F)).mul(-1.0F, -1.0F, 1.0F);
        return new StrandRenderer.Sway(down, new Vector3f(), time, Float.NaN);
    }

    /** The threads between the spine and the hole it comes out of, in pixels of the body around the hole. */
    private static void threads(DrawTarget target, PoseStack view, Vec3 camera, Decapitations.DrawnHead head, BodyShape shape, int seed, boolean gore,
                                RenderType texture, float scale, int light) {
        Vector3f[] nodes = new Vector3f[head.nodes().length];
        for (int i = 0; i < nodes.length; i++) {
            Vec3 from = head.nodes()[i].subtract(head.hole()).scale(16.0 / scale);
            nodes[i] = new Vector3f((float) -from.x, (float) -from.y, (float) from.z);
        }
        TissueStrands.Paint paint = NeckTearRenderer.paint(gore, new NeckTearRenderer.NeckSkin(shape.head(), shape.neckWidth() / 2.0F), head.kind());
        view.pushPose();
        Vec3 at = head.hole().subtract(camera);
        view.translate(at.x, at.y, at.z);
        view.scale(-scale, -scale, scale);
        GoreQuads.draw(target, view, texture, SpineThreads.of(head.tear(), nodes, new Vector3f(), seed, paint), light, OverlayTexture.NO_OVERLAY);
        view.popPose();
    }
}
