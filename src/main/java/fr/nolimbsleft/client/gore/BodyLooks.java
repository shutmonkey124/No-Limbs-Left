package fr.nolimbsleft.client.gore;

import net.minecraft.resources.ResourceLocation;

import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

//? if >=26.1 {
/*import fr.nolimbsleft.client.render.mc26.PlayerSkins;
*///?} else {
import fr.nolimbsleft.client.render.mc1.PlayerSkins;
//?}

/**
 * What the parts torn off a body are drawn with: its texture and its {@link BodyShape}. A mob's
 * as it was last drawn ({@link #record}, every frame it is: a severed limb or head outlives the sight of
 * its body, and a zombie villager's or a drowned's texture is its own), and a player's or a mannequin's too; anyone
 * not seen yet, a player's skin (the default skin for their UUID if this client does not know them).
 */
public final class BodyLooks {

    public record Look(ResourceLocation texture, BodyShape shape) {}

    private static final int MAX_KEPT = 512;
    private static final Map<UUID, Look> SEEN = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Look> eldest) {
            return size() > MAX_KEPT;
        }
    };

    private BodyLooks() {}

    /** {@code owner} is drawn with {@code texture} and {@code shape} this frame. */
    public static void record(UUID owner, ResourceLocation texture, BodyShape shape) {
        Look look = SEEN.get(owner);
        if (look == null || !look.texture().equals(texture) || look.shape() != shape) SEEN.put(owner, new Look(texture, shape));
    }

    public static Look of(UUID owner) {
        Look seen = SEEN.get(owner);
        if (seen != null) return seen;
        return new Look(PlayerSkins.texture(owner), BodyShape.player(PlayerSkins.slim(owner)));
    }

    /** The shape of a body as it was last drawn; null if it never was. */
    @Nullable
    public static BodyShape drawnShape(UUID owner) {
        Look seen = SEEN.get(owner);
        return seen == null ? null : seen.shape();
    }

    /** Leaving the world. */
    public static void clear() {
        SEEN.clear();
    }
}
