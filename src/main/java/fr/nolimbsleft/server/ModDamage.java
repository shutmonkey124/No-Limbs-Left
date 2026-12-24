package fr.nolimbsleft.server;

import fr.nolimbsleft.NoLimbsLeft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * The mod's deadly damage types ({@code data/nolimbsleft/damage_type}), which go through everything, as
 * {@code /kill} does: armour, resistance, invulnerability (creative mode, the totem of undying), and knock
 * nothing back. Used by {@link DecapitationDeaths} and {@link Grabs} (the split in half). Server thread only.
 */
final class ModDamage {

    /** The head lost without a grabber: "lost their head". */
    static final ResourceKey<DamageType> DECAPITATED = damageType("decapitated");
    /** The head torn off by a grabber, the damage's attacker: "had their head torn off by". */
    static final ResourceKey<DamageType> HEAD_TORN_OFF = damageType("head_torn_off");
    /** Split in half by a grabber, the damage's attacker: "was split in half by". */
    static final ResourceKey<DamageType> SPLIT_IN_HALF = damageType("split_in_half");
    /** Split in half with no grabber to credit (gone, or not let hurt players): "was split in half". */
    static final ResourceKey<DamageType> SPLIT_APART = damageType("split_apart");

    private ModDamage() {}

    /**
     * Kills {@code player} with {@code type}, {@code killer} credited if not null; should the server not
     * let {@code killer} hurt another player (pvp off), with {@code fallback} and no attacker.
     */
    static void kill(ServerPlayer player, ResourceKey<DamageType> type, @Nullable ServerPlayer killer, ResourceKey<DamageType> fallback) {
        if (!player.isAlive() || player.isRemoved()) return;
        if (killer != null && !killer.isRemoved()) hurt(player, source(player, type, killer));
        if (player.isAlive()) hurt(player, source(player, fallback, null));
    }

    private static void hurt(ServerPlayer player, DamageSource source) {
        //? if >=26.1 {
        /*player.hurtServer(player.level(), source, Float.MAX_VALUE);
        *///?} else {
        player.hurt(source, Float.MAX_VALUE);
        //?}
    }

    private static DamageSource source(ServerPlayer player, ResourceKey<DamageType> type, @Nullable Entity attacker) {
        return new DamageSource(player.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), attacker);
    }

    private static ResourceKey<DamageType> damageType(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, NoLimbsLeft.id(name));
    }
}
