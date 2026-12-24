package fr.nolimbsleft.client.limb;

import fr.nolimbsleft.client.corpse.Corpse;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Whether a player (or a mob that can lose its limbs) still has a limb: the single source of that fact
 * for the posing and the drawing, as the server last said ({@code network.LimbStatePayload}, received by
 * {@code NoLimbsLeftClient}). Kept by UUID, so that it survives the new entity a respawn or a change of
 * dimension makes. Anyone the server never named (every player on a server without the mod, mannequins)
 * has all four limbs; a mob the server forgets is sent whole again. A corpse kept on the ground
 * ({@link Corpses}) keeps the limbs it died with, whoever has its UUID now. Game thread only.
 */
public final class LimbPresence {

    private static final Map<UUID, Set<Limb>> MISSING = new HashMap<>();

    private LimbPresence() {}

    public static boolean isPresent(Entity player, Limb limb) {
        Corpse corpse = Corpses.of(player);
        if (corpse != null) return corpse.isPresent(limb);
        Set<Limb> missing = MISSING.get(player.getUUID());
        return missing == null || !missing.contains(limb);
    }

    /** The limbs {@code player} is missing, as the server last said. */
    public static Set<Limb> missing(Entity player) {
        return MISSING.getOrDefault(player.getUUID(), Set.of());
    }

    /** Everyone the server says is missing their head. */
    public static List<UUID> headless() {
        if (MISSING.isEmpty()) return List.of();
        List<UUID> headless = new ArrayList<>();
        MISSING.forEach((id, missing) -> {
            if (missing.contains(Limb.HEAD)) headless.add(id);
        });
        return headless;
    }

    /** What the server says {@code player} is missing now; returns the limbs missing that were not before. */
    public static Set<Limb> set(UUID player, Set<Limb> missing) {
        Set<Limb> before = MISSING.get(player);
        EnumSet<Limb> lost = missing.isEmpty() ? EnumSet.noneOf(Limb.class) : EnumSet.copyOf(missing);
        if (before != null) lost.removeAll(before);
        if (missing.isEmpty()) MISSING.remove(player);
        else MISSING.put(player, EnumSet.copyOf(missing));
        return lost;
    }

    /** The living body named {@code id} in this client's world, null if this client does not see it. */
    @Nullable
    public static LivingEntity body(ClientLevel level, UUID id) {
        //? if >=26.1 {
        /*return level.getEntity(id) instanceof LivingEntity living ? living : null;
        *///?} else {
        for (Entity entity : level.entitiesForRendering()) {
            // Not the corpse of an earlier life, drawn with the level's own.
            if (entity instanceof LivingEntity living && id.equals(entity.getUUID()) && level.getEntity(entity.getId()) == entity) return living;
        }
        return null;
        //?}
    }

    /** Leaving the server: what it said no longer holds. */
    public static void clear() {
        MISSING.clear();
    }
}
