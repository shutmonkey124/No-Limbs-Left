package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.BloodLook;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.limb.BodyKind;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What is heard and what flies as a neck holds and gives ({@link HeadTear}), then with each heave of the
 * spine out of it ({@code gore.TearEffects} has the moment the head comes off, {@code gore.Decapitations}
 * the crack of each vertebra). Bone and wood creak and chip; without gore, cloth and thuds. Once per client
 * tick, from {@link GrabClient}.
 */
final class HeadTearEvents {

    private static final int CRACK_DROPS = 6;
    private static final int RIP_DROPS = 20;
    private static final int CORD_DROPS = 3;
    private static final int HEAVE_DROPS = 10;
    private static final int LAST_HEAVE_DROPS = 22;
    private static final int CRACK_CHIPS = 4;
    /** How fast blood spits out of the neck, and spreads (blocks per tick). */
    private static final double SPIT_SPEED = 0.1;
    private static final double SPIT_SPREAD = 0.11;
    /** Where the neck tears, above the torso (model pixels). */
    private static final Vector3f TEAR = new Vector3f(0.0F, -2.0F, 0.0F);
    private static final Vector3f UP = new Vector3f(0.0F, -3.0F, 0.0F);

    private static final RandomSource RANDOM = RandomSource.create();

    private HeadTearEvents() {}

    /** The neck of {@code held} in {@code scene}, this tick; {@code last} was its event at the last one; {@code random} (0 to 1) varies the sounds. */
    @Nullable
    static HeadTear.Event neck(GrabScene scene, LivingEntity held, @Nullable HeadTear.Event last, float random) {
        HeadTear tear = scene.headTear();
        if (tear == null || tear.isSnapped()) return last;
        HeadTear.Event event = tear.event();
        if (event == null) return null;
        boolean blood = ClientConfig.gore() && tear.kind().bleeds();
        Vec3 at = tear(scene, held);
        if (event == last) {
            if (blood && event == HeadTear.Event.SKIN_SPLITS) drip(tear.kind(), at, random);
            if (blood && event == HeadTear.Event.CORDS_HOLD) {
                drip(tear.kind(), at, random);
                if (random < 0.6F) spit(scene, at, CORD_DROPS);
            }
            return event;
        }
        float pitch = 0.94F + 0.12F * random;
        if (tear.kind().isSoft()) flesh(held, at, event, blood, pitch);
        else if (tear.kind() == BodyKind.IRON) IronSounds.neck(held, at, event, random);
        else if (tear.kind() == BodyKind.POWDER) leafy(held, at, event, pitch);
        else brittle(held, at, event, tear.kind(), pitch);
        if (tear.kind() == BodyKind.IRON && event.ordinal() % 2 == 0) TearEffects.chips(held, at, up(scene), CRACK_CHIPS);
        SoundEvent cry = TearEffects.cry(held);
        switch (event) {
            case SLACK -> play(held, at, cry, 0.8F, 1.35F * pitch);
            case NECK_CRACKS -> {
                // Choked from here on.
                play(held, at, cry, 0.7F, 1.6F * pitch);
                if (blood) spit(scene, at, CRACK_DROPS);
                else TearEffects.chips(held, at, up(scene), CRACK_CHIPS);
            }
            case MUSCLES_RIP -> {
                if (blood) spit(scene, at, RIP_DROPS);
                else TearEffects.chips(held, at, up(scene), CRACK_CHIPS);
            }
            default -> {}
        }
        return event;
    }

    /** The spine's heave this tick, {@code last} being the one at the last tick. */
    static int spine(GrabScene scene, LivingEntity held, int last, float random) {
        HeadTear tear = scene.headTear();
        int heave = tear == null ? -1 : tear.heave();
        if (heave == last || heave < 0) return heave;
        boolean blood = ClientConfig.gore() && tear.kind().bleeds();
        Vec3 at = tear(scene, held);
        float pitch = 0.94F + 0.12F * random;
        if (heave % 2 == 0) {
            // It catches.
            play(held, at, SoundEvents.BONE_BLOCK_STEP, 0.8F, 0.5F * pitch);
            if (blood) play(held, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 0.5F * pitch);
            return heave;
        }
        boolean lastOne = heave == HeadTear.LAST_HEAVE;
        if (blood) {
            play(held, at, SoundEvents.SLIME_SQUISH, 0.8F, (lastOne ? 0.5F : 0.7F) * pitch);
            play(held, at, SoundEvents.MUD_BREAK, lastOne ? 1.0F : 0.7F, 0.6F * pitch);
            spit(scene, at, lastOne ? LAST_HEAVE_DROPS : HEAVE_DROPS);
        } else if (tear.kind().isSoft()) {
            play(held, at, SoundEvents.WOOL_BREAK, 0.8F, 0.7F * pitch);
        } else {
            TearEffects.chips(held, at, up(scene), CRACK_CHIPS);
        }
        if (lastOne) play(held, at, SoundEvents.TURTLE_EGG_CRACK, 0.9F, 0.6F * pitch);
        return heave;
    }

    private static void flesh(LivingEntity held, Vec3 at, HeadTear.Event event, boolean blood, float pitch) {
        if (!blood) {
            switch (event) {
                case SLACK, SKIN_SPLITS, CORDS_HOLD -> play(held, at, SoundEvents.WOOL_HIT, 0.9F, 0.65F * pitch);
                case NECK_HOLDS -> play(held, at, SoundEvents.WOOL_STEP, 0.8F, 0.5F * pitch);
                case NECK_CRACKS -> play(held, at, SoundEvents.TURTLE_EGG_CRACK, 0.8F, 0.5F * pitch);
                case MUSCLES_RIP -> play(held, at, SoundEvents.WOOL_BREAK, 1.0F, 0.6F * pitch);
                case LAST_GIVES -> {}
            }
            return;
        }
        switch (event) {
            case SLACK -> play(held, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.9F, 0.6F * pitch);
            case NECK_HOLDS -> {
                play(held, at, SoundEvents.BONE_BLOCK_STEP, 0.9F, 0.5F * pitch);
                play(held, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 0.45F * pitch);
            }
            case NECK_CRACKS -> {
                play(held, at, SoundEvents.TURTLE_EGG_BREAK, 1.0F, 0.6F * pitch);
                play(held, at, SoundEvents.BONE_BLOCK_BREAK, 1.0F, 0.75F * pitch);
            }
            case SKIN_SPLITS -> {
                play(held, at, SoundEvents.HONEY_BLOCK_BREAK, 0.75F, 0.8F * pitch);
                play(held, at, SoundEvents.SLIME_SQUISH_SMALL, 0.7F, 0.6F * pitch);
            }
            case MUSCLES_RIP -> {
                play(held, at, SoundEvents.MUD_BREAK, 0.95F, 0.55F * pitch);
                play(held, at, SoundEvents.SLIME_SQUISH, 0.9F, 0.55F * pitch);
                play(held, at, SoundEvents.HONEY_BLOCK_BREAK, 0.8F, 0.6F * pitch);
            }
            case CORDS_HOLD -> {
                play(held, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.9F, 0.75F * pitch);
                play(held, at, SoundEvents.TURTLE_EGG_CRACK, 0.45F, 1.5F * pitch);
            }
            case LAST_GIVES -> play(held, at, SoundEvents.TURTLE_EGG_CRACK, 0.7F, 1.2F * pitch);
        }
    }

    private static void brittle(LivingEntity held, Vec3 at, HeadTear.Event event, BodyKind kind, float pitch) {
        SoundEvent creak = kind == BodyKind.BONE ? SoundEvents.BONE_BLOCK_STEP : SoundEvents.WOOD_STEP;
        SoundEvent crack = kind == BodyKind.BONE ? SoundEvents.BONE_BLOCK_BREAK : SoundEvents.WOOD_BREAK;
        switch (event) {
            case SLACK, SKIN_SPLITS -> play(held, at, creak, 0.9F, 0.7F * pitch);
            case NECK_HOLDS, CORDS_HOLD -> play(held, at, creak, 1.0F, 0.5F * pitch);
            case NECK_CRACKS -> play(held, at, crack, 0.9F, pitch);
            case MUSCLES_RIP -> play(held, at, crack, 0.8F, 1.2F * pitch);
            case LAST_GIVES -> play(held, at, SoundEvents.TURTLE_EGG_CRACK, 0.7F, 0.7F * pitch);
        }
    }

    /** A creeper's husk: moss and stalks stretching and tearing, the powder in it running. */
    private static void leafy(LivingEntity held, Vec3 at, HeadTear.Event event, float pitch) {
        switch (event) {
            case SLACK -> play(held, at, SoundEvents.MOSS_STEP, 1.0F, 0.7F * pitch);
            case NECK_HOLDS -> play(held, at, SoundEvents.VINE_STEP, 1.0F, 0.55F * pitch);
            case NECK_CRACKS -> {
                play(held, at, SoundEvents.ROOTS_BREAK, 1.0F, 0.7F * pitch);
                play(held, at, SoundEvents.SAND_BREAK, 0.6F, 0.9F * pitch);
            }
            case SKIN_SPLITS -> play(held, at, SoundEvents.CAVE_VINES_BREAK, 1.0F, 0.7F * pitch);
            case MUSCLES_RIP -> {
                play(held, at, SoundEvents.ROOTS_BREAK, 1.0F, 0.55F * pitch);
                play(held, at, SoundEvents.GRASS_BREAK, 1.0F, 0.6F * pitch);
                play(held, at, SoundEvents.SAND_BREAK, 0.8F, 0.75F * pitch);
            }
            case CORDS_HOLD -> play(held, at, SoundEvents.VINE_STEP, 1.0F, 0.9F * pitch);
            case LAST_GIVES -> play(held, at, SoundEvents.ROOTS_BREAK, 0.9F, 1.2F * pitch);
        }
    }

    private static void drip(BodyKind kind, Vec3 at, float random) {
        Blood.drip(BloodLook.of(kind), at, new Vec3((random - 0.5) * 0.06, -0.01, (0.5 - random) * 0.05));
    }

    /** {@code drops} drops out of the neck, up and around. */
    private static void spit(GrabScene scene, Vec3 at, int drops) {
        Vec3 up = up(scene);
        for (int i = 0; i < drops; i++) {
            Vec3 spread = new Vec3(RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5).scale(2.0 * SPIT_SPREAD);
            Blood.drip(BloodLook.of(scene.headTear().kind()), at, up.scale(SPIT_SPEED * (0.3 + RANDOM.nextDouble())).add(spread));
        }
    }

    /** Where the neck of {@code held} tears (world). */
    static Vec3 tear(GrabScene scene, LivingEntity held) {
        return scene.atNeck(held, TEAR);
    }

    private static Vec3 up(GrabScene scene) {
        return scene.atNeck(null, UP).subtract(scene.atNeck(null, TEAR)).normalize();
    }

    private static void play(LivingEntity held, Vec3 at, SoundEvent sound, float volume, float pitch) {
        held.level().playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }
}
