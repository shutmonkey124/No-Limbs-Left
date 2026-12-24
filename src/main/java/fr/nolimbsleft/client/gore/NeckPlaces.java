package fr.nolimbsleft.client.gore;

import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Where a body's neck is and how tall its head, in the pixels of a player's model as big as it: a
 * player's, or a mob's as it was last drawn ({@link #record}): an enderman's neck is far above a player's, a
 * baby's below, an illager's head taller.
 */
public final class NeckPlaces {

    /**
     * @param y   the head's pivot (y down; a player's: 0)
     * @param top the top of the head, from there
     * @param crown the top of all it has on, its hat too
     */
    public record Neck(float y, float top, float crown) {}

    public static final Neck PLAYER = new Neck(0.0F, -8.0F, -8.0F);
    private static final int MAX_KEPT = 128;
    private static final Map<UUID, Neck> MOBS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Neck> eldest) {
            return size() > MAX_KEPT;
        }
    };

    private NeckPlaces() {}

    /** {@code owner}, a mob, was posed by vanilla with its neck at {@code y}, its head {@code top} high, {@code crown} with its hat. */
    public static void record(UUID owner, float y, float top, float crown) {
        Neck neck = MOBS.get(owner);
        if (neck == null || neck.y() != y || neck.top() != top || neck.crown() != crown) MOBS.put(owner, new Neck(y, top, crown));
    }

    public static Neck of(@Nullable LivingEntity body) {
        return body == null ? PLAYER : MOBS.getOrDefault(body.getUUID(), PLAYER);
    }
}
