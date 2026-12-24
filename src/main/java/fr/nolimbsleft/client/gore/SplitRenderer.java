package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Draws a body being split in half: its head and torso, which the model's own draw leaves out this frame
 * (the generations' {@code GrabPose.hideSplit} and {@code MobModels.draw}), cut and bent apart
 * ({@link SplitMesh}), in its texture, and the cut in the gore texture. Its limbs are the model's own, posed
 * with their half by the grab, and the stumps of those it lost go with their half too. Once the halves are free of each other they
 * fall on their own, drawn in the world in place of the body ({@link SplitRemains}). Called by each generation's {@code Stumps} once
 * the model is posed.
 */
public final class SplitRenderer {

    /**
     * What a body's halves are drawn from: its model's root (null if the parts hang from nothing that
     * moves), the parts of its head and of its torso to cut (the first of each its main box), the limbs
     * that go with the halves (with their outer layers), the stumps of those it lost, its texture, what it
     * is made of, gore, light.
     */
    public record Body(@Nullable ModelPart root, List<ModelPart> head, List<ModelPart> torso, List<LimbPart> limbs, Stumps stumps,
                       ResourceLocation texture, BodyKind kind, boolean gore, int light, int overlay) {}

    /**
     * What the stumps of a split body's lost limbs are cut from ({@link TornMesh}, as {@link StumpRenderer}
     * draws them): its model's limb parts (posed with their half by the grab), which it has, its look,
     * which outer layers it shows, its stumps' variant.
     */
    public record Stumps(Function<Limb, ModelPart> parts, Predicate<Limb> present, BodyShape shape, Predicate<Limb> showsOuterLayer,
                         int seed) {}

    /**
     * A model drawn over a split body, posed like it (its armour, its outer clothes, its eyes, its cape):
     * its root (null if its parts hang from nothing that moves), the parts of its head and of its torso, the limbs
     * the body still has (each with its outer layer).
     */
    public record Layer(@Nullable ModelPart root, List<ModelPart> head, List<ModelPart> torso, List<LimbPart> limbs) {}

    /** A part of {@code limb}: its own or its outer layer's. */
    public record LimbPart(Limb limb, ModelPart part) {}

    private SplitRenderer() {}

    /**
     * Draws {@code body} split as {@code split} says; once its halves are free of each other, lets go of those of {@code entity}
     * instead (null: an entity this client does not know).
     */
    public static void draw(Body body, SplitPose split, @Nullable Entity entity, PoseStack poseStack, DrawTarget target) {
        if (split.isFree() && entity instanceof LivingEntity living && (SplitRemains.hides(entity) || SplitRemains.letGo(living, body))) return;
        draw(SplitMesh.of(body, split), body.texture(), body.light(), body.overlay(), poseStack, target);
    }

    /**
     * The head and torso of {@code layer}, which its model's own draw has just left out, cut and bent with
     * the body into the same {@code buffer}; once they are free, the layer is kept with the halves of {@code entity},
     * drawn with {@code type} (null: it cannot be drawn on its own, and goes).
     */
    public static void drawLayer(Layer layer, SplitPose split, @Nullable Entity entity, @Nullable RenderType type, PoseStack poseStack,
                                 VertexConsumer buffer, int light, int overlay, int color) {
        GoreQuads.emit(SplitMesh.layer(layer, split).skin, poseStack.last(), buffer, light, overlay, color);
        if (split.isFree() && entity != null && type != null) SplitRemains.keepLayer(entity, layer, split, type, color);
    }

    /** Draws {@code mesh} in model space, as {@code poseStack} places it. */
    static void draw(SplitMesh mesh, ResourceLocation texture, int light, int overlay, PoseStack poseStack, DrawTarget target) {
        GoreQuads.draw(target, poseStack, RenderType.entityTranslucent(texture), mesh.skin, light, overlay);
        RenderType cut = mesh.gore ? RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE) : RenderType.entityTranslucent(texture);
        GoreQuads.draw(target, poseStack, cut, mesh.cut, light, overlay);
        GoreQuads.drawClosed(target, poseStack, cut, mesh.relief, light, overlay);
        GoreQuads.draw(target, poseStack, RenderType.entityCutoutNoCull(GoreMaterial.TEXTURE), mesh.loose, light, overlay);
    }
}
