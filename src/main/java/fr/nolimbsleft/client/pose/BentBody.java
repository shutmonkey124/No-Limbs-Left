package fr.nolimbsleft.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * One draw of a model of a bent body ({@link BodyBends}): the body's own, a player's or a mob's, or what
 * it wears. Its bent parts are hidden from vanilla's draw ({@link #hide}), then drawn folded and shown
 * again ({@link #draw}): the models are shared. Called where each generation draws every model
 * ({@code AgeableListModelMixin} and {@code HierarchicalModelMixin}, {@code ModelFeatureRendererMixin}).
 */
public final class BentBody {

    private record Bent(ModelPart part, Fold fold) {}

    private final List<Bent> hidden = new ArrayList<>();

    private BentBody() {}

    /**
     * Hides the parts of a model bent by {@code bends}: its limbs {@code parts} and the layers beside them
     * ({@code outerLayers}: the limb itself if it has none apart), and its {@code torso} parts (null: none).
     * Hidden ones already stay so. Null if nothing is bent: vanilla draws it all.
     */
    @Nullable
    public static BentBody hide(@Nullable BodyBends bends, Function<Limb, ModelPart> parts, Function<Limb, ModelPart> outerLayers, ModelPart... torso) {
        if (bends == null) return null;
        BentBody body = new BentBody();
        for (Limb limb : Limb.LIMBS) {
            Fold fold = bends.limb(limb);
            if (fold == null) continue;
            body.hide(parts.apply(limb), fold);
            body.hide(outerLayers.apply(limb), fold);
        }
        if (bends.waist() != null) for (ModelPart part : torso) body.hide(part, bends.waist());
        return body.hidden.isEmpty() ? null : body;
    }

    private void hide(@Nullable ModelPart part, Fold fold) {
        if (part == null || !part.visible) return;
        part.visible = false;
        hidden.add(new Bent(part, fold));
    }

    /** Shows the hidden parts again and draws them bent, hanging from {@code root} (null: from nothing that moves). */
    public void draw(@Nullable ModelPart root, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        poseStack.pushPose();
        if (root != null) root.translateAndRotate(poseStack);
        for (Bent bent : hidden) {
            bent.part().visible = true;
            LimbJoint.drawPart(bent.part(), bent.fold(), poseStack, buffer, light, overlay, color);
        }
        poseStack.popPose();
    }
}
