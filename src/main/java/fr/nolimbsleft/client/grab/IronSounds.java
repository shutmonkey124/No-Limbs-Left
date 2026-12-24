package fr.nolimbsleft.client.grab;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * An iron golem's iron as it holds and gives, for {@link LimbTearEvents} and {@link HeadTearEvents}: low groans while it
 * holds, shrieks as plates part, a clang at each give.
 */
final class IronSounds {

    private IronSounds() {}

    static void limb(LivingEntity golem, Vec3 at, LimbTear.Event event, float pitch, float random) {
        stage(golem, at, event.ordinal(), pitch, random);
    }

    static void neck(LivingEntity golem, Vec3 at, HeadTear.Event event, float random) {
        stage(golem, at, event.ordinal(), 1.12F, random);
    }

    /** Both tears go through the same stages: slack, holding, a first give, tearing, the great give, holding on, the last give. */
    private static void stage(LivingEntity golem, Vec3 at, int stage, float pitch, float random) {
        float varied = pitch * (0.94F + 0.12F * random);
        switch (stage) {
            case 0 -> play(golem, at, SoundEvents.CHAIN_PLACE, 1.0F, 0.6F * varied);
            case 1, 5 -> {
                play(golem, at, SoundEvents.IRON_DOOR_OPEN, 0.8F, 0.5F * varied);
                play(golem, at, SoundEvents.GRINDSTONE_USE, 0.35F, 0.5F * varied);
            }
            case 2 -> {
                play(golem, at, SoundEvents.IRON_GOLEM_DAMAGE, 1.0F, 1.1F * varied);
                play(golem, at, SoundEvents.ANVIL_PLACE, 0.45F, 1.3F * varied);
            }
            case 3 -> play(golem, at, SoundEvents.GRINDSTONE_USE, 0.6F, 0.75F * varied);
            case 4 -> {
                play(golem, at, SoundEvents.IRON_GOLEM_DAMAGE, 1.0F, 0.85F * varied);
                play(golem, at, SoundEvents.ANVIL_LAND, 0.4F, 0.8F * varied);
                play(golem, at, SoundEvents.CHAIN_BREAK, 1.0F, 0.6F * varied);
            }
            case 6 -> play(golem, at, SoundEvents.CHAIN_BREAK, 1.0F, 0.9F * varied);
            default -> {}
        }
    }

    private static void play(LivingEntity golem, Vec3 at, SoundEvent sound, float volume, float pitch) {
        golem.level().playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }
}
