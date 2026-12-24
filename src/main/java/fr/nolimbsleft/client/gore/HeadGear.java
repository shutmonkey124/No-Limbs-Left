package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.render.DrawTarget;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * What a head being torn off wears, drawn on it once it is off: the head parts of the models drawn over
 * its body's own (a helmet and its glint, a mob's outer layer), noted as the game draws them while
 * the neck still holds ({@link #record}, from where each generation draws its models), kept by the torn-off
 * head ({@link #take}, {@link Decapitations}), drawn with it by {@link HeadRenderer}.
 */
public final class HeadGear {

    /** One layer: its quads in the head's own pixels, their colour in them, and how its buffer takes them (a trim's texels are a sprite's). */
    public record Layer(RenderType renderType, List<TornMesh.Quad> quads, UnaryOperator<VertexConsumer> texels) {}

    private static final int MAX_LAYERS = 8;
    private static final Map<UUID, List<Layer>> WORN = new HashMap<>();

    private HeadGear() {}

    /**
     * {@code owner}'s head is being pulled: {@code parts} (the head, and its outer layer when beside it) of a
     * model over it are drawn with {@code renderType}, in {@code color}; their pixels {@code factor} times
     * smaller than the torn head's.
     */
    public static void record(UUID owner, RenderType renderType, List<ModelPart> parts, float factor, int color, UnaryOperator<VertexConsumer> texels) {
        List<Layer> layers = WORN.computeIfAbsent(owner, id -> new ArrayList<>());
        if (layers.size() >= MAX_LAYERS) return;
        for (Layer layer : layers) if (layer.renderType() == renderType && (layer.quads().isEmpty() || layer.quads().get(0).color() == color)) return;
        List<TornMesh.Quad> quads = new ArrayList<>();
        for (ModelPart part : parts) {
            if (!part.visible) continue;
            for (TornMesh.Quad quad : ModelShapes.quads(part)) {
                TornMesh.Quad scaled = factor == 1.0F ? quad : quad.scaled(factor);
                quads.add(new TornMesh.Quad(scaled.corners(), scaled.normal(), color));
            }
        }
        if (!quads.isEmpty()) layers.add(new Layer(renderType, quads, texels));
    }

    /** A new tear of {@code owner}'s head begins: what it wore before does not count. */
    public static void forget(UUID owner) {
        WORN.remove(owner);
    }

    /** What {@code owner}'s head, off now, wore. */
    static List<Layer> take(UUID owner) {
        List<Layer> layers = WORN.remove(owner);
        return layers == null ? List.of() : layers;
    }

    static void draw(DrawTarget target, PoseStack poseStack, List<Layer> layers, int light, int overlay) {
        for (Layer layer : layers) {
            target.draw(poseStack, layer.renderType(), (pose, buffer) -> GoreQuads.emit(layer.quads(), pose, layer.texels().apply(buffer), light, overlay, GoreQuads.UNTINTED));
        }
    }

    /** Leaving the world. */
    static void clear() {
        WORN.clear();
    }
}
