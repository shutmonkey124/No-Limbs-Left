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
 * What is heard and what flies as a limb holds and gives ({@link LimbTear}), until the server takes it off
 * ({@code gore.TearEffects} has that moment): each stage's sounds where the joint opens, lower for a leg,
 * a cry as it pops out and as the muscle rips, blood with each give and dripping in between; bone and
 * wood creak, crack and chip. Without gore, cloth and thuds. Once per client tick, from {@link GrabClient}.
 */
final class LimbTearEvents {

    private static final int POP_DROPS = 8;
    private static final int RIP_DROPS = 18;
    /** How fast it spits out of the joint, and spreads (blocks per tick): far less than when the limb goes. */
    private static final double SPIT_SPEED = 0.09;
    private static final double SPIT_SPREAD = 0.11;
    private static final int TENDON_DROPS = 3;
    private static final int CRACK_SHARDS = 3;
    private static final int BREAK_SHARDS = 5;
    /** A leg's joint is bigger: everything sounds this much lower. */
    private static final float LEG_PITCH = 0.82F;

    private static final RandomSource RANDOM = RandomSource.create();

    private LimbTearEvents() {}

    /** The tear of {@code scene}, on {@code held}, this tick; {@code last} was its event at the last one; {@code random} (0 to 1) varies the sounds. */
    @Nullable
    static LimbTear.Event tick(GrabScene scene, LivingEntity held, @Nullable LimbTear.Event last, float random) {
        LimbTear tear = scene.limbTear();
        Vec3 at = scene.limbTearPoint();
        if (tear == null || at == null || tear.isSnapped()) return last;
        LimbTear.Event event = tear.event();
        if (event == null) return null;
        boolean blood = ClientConfig.gore() && tear.kind().bleeds();
        if (event == last) {
            if (blood) between(scene, tear, at, event, random);
            return event;
        }
        Sounds sounds = new Sounds(held, at, (tear.limb().isArm() ? 1.0F : LEG_PITCH) * (0.94F + 0.12F * random));
        if (tear.kind() == BodyKind.FLESH) flesh(sounds, event, blood);
        else if (tear.kind() == BodyKind.IRON) IronSounds.limb(held, at, event, tear.limb().isArm() ? 1.0F : LEG_PITCH, random);
        else if (tear.kind() == BodyKind.CHITIN) chitin(sounds, event, blood);
        else brittle(sounds, event, tear.kind());
        if (tear.kind() == BodyKind.IRON && event.ordinal() % 2 == 0) TearEffects.chips(held, at, out(scene, tear), CRACK_SHARDS);
        switch (event) {
            case SLACK -> sounds.play(TearEffects.cry(held), 0.8F, 1.35F);
            case JOINT_POPS -> {
                sounds.play(TearEffects.cry(held), 0.9F, 1.15F);
                if (blood) spit(tear.kind(), at, out(scene, tear), POP_DROPS);
                else TearEffects.chips(held, at, out(scene, tear), CRACK_SHARDS);
            }
            case MUSCLE_RIPS -> {
                sounds.play(TearEffects.cry(held), 1.0F, 1.0F);
                if (blood) spit(tear.kind(), at, out(scene, tear), RIP_DROPS);
                else TearEffects.chips(held, at, out(scene, tear), BREAK_SHARDS);
            }
            default -> {}
        }
        return event;
    }

    /** Between two gives: the wound drips as the skin splits, and each tendon that snaps spits a little blood. */
    private static void between(GrabScene scene, LimbTear tear, Vec3 at, LimbTear.Event event, float random) {
        if (event == LimbTear.Event.SKIN_TEARS || event == LimbTear.Event.TENDONS_HOLD) {
            Blood.drip(BloodLook.of(tear.kind()), at, new Vec3((random - 0.5) * 0.05, -0.02, (0.5 - random) * 0.04));
        }
        if (event == LimbTear.Event.TENDONS_HOLD && random < 0.6F) spit(tear.kind(), at, out(scene, tear), TENDON_DROPS);
    }

    /** {@code drops} drops out of the joint, around {@code direction}. */
    private static void spit(BodyKind kind, Vec3 at, Vec3 direction, int drops) {
        for (int i = 0; i < drops; i++) {
            Vec3 spread = new Vec3(RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5).scale(2.0 * SPIT_SPREAD);
            Blood.spit(BloodLook.of(kind), at, direction.scale(SPIT_SPEED * (0.3 + RANDOM.nextDouble())).add(spread));
        }
    }

    /** Out of the joint, along the pull and a little up. */
    private static Vec3 out(GrabScene scene, LimbTear tear) {
        HeldFrame frame = scene.heldFrame();
        return frame.toWorld(tear.pull()).subtract(frame.toWorld(new Vector3f())).normalize().add(0.0, 0.5, 0.0);
    }

    private static void flesh(Sounds sounds, LimbTear.Event event, boolean blood) {
        if (!blood) {
            switch (event) {
                case SLACK, SKIN_TEARS -> sounds.play(SoundEvents.WOOL_HIT, 0.9F, 0.65F);
                case JOINT_HOLDS -> sounds.play(SoundEvents.WOOL_STEP, 0.8F, 0.55F);
                case JOINT_POPS -> {
                    sounds.play(SoundEvents.WOOL_BREAK, 0.9F, 0.75F);
                    sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.5F, 0.6F);
                }
                case MUSCLE_RIPS -> sounds.play(SoundEvents.WOOL_BREAK, 1.0F, 0.6F);
                case TENDONS_HOLD -> sounds.play(SoundEvents.WOOL_HIT, 0.9F, 0.85F);
                case LAST_GIVES -> {}
            }
            return;
        }
        switch (event) {
            case SLACK -> sounds.play(SoundEvents.HONEY_BLOCK_SLIDE, 0.9F, 0.6F);
            case JOINT_HOLDS -> {
                sounds.play(SoundEvents.BONE_BLOCK_STEP, 0.8F, 0.5F);
                sounds.play(SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 0.45F);
            }
            case JOINT_POPS -> {
                sounds.play(SoundEvents.BONE_BLOCK_BREAK, 0.95F, 0.62F);
                sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.9F, 0.7F);
                sounds.play(SoundEvents.WOOL_BREAK, 0.7F, 1.1F);
            }
            case SKIN_TEARS -> {
                sounds.play(SoundEvents.HONEY_BLOCK_BREAK, 0.7F, 0.8F);
                sounds.play(SoundEvents.SLIME_SQUISH_SMALL, 0.7F, 0.6F);
            }
            case MUSCLE_RIPS -> {
                sounds.play(SoundEvents.MUD_BREAK, 0.95F, 0.55F);
                sounds.play(SoundEvents.SLIME_SQUISH, 0.85F, 0.6F);
                sounds.play(SoundEvents.HONEY_BLOCK_BREAK, 0.8F, 0.6F);
            }
            case TENDONS_HOLD -> {
                sounds.play(SoundEvents.HONEY_BLOCK_SLIDE, 0.9F, 0.75F);
                sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.45F, 1.5F);
            }
            case LAST_GIVES -> sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.6F, 1.3F);
        }
    }

    /** A thin shell creaking, cracking, and the little there is in it. */
    private static void chitin(Sounds sounds, LimbTear.Event event, boolean blood) {
        switch (event) {
            case SLACK, JOINT_HOLDS -> sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.5F, event == LimbTear.Event.SLACK ? 1.5F : 1.25F);
            case JOINT_POPS -> {
                sounds.play(SoundEvents.TURTLE_EGG_BREAK, 0.9F, 1.1F);
                sounds.play(SoundEvents.BONE_BLOCK_STEP, 0.7F, 1.2F);
            }
            case SKIN_TEARS, TENDONS_HOLD -> sounds.play(blood ? SoundEvents.HONEY_BLOCK_SLIDE : SoundEvents.WOOL_HIT, 0.7F, 1.1F);
            case MUSCLE_RIPS -> {
                sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.9F, 0.8F);
                if (blood) sounds.play(SoundEvents.SLIME_SQUISH_SMALL, 0.9F, 0.8F);
            }
            case LAST_GIVES -> sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.6F, 1.6F);
        }
    }

    private static void brittle(Sounds sounds, LimbTear.Event event, BodyKind kind) {
        boolean bone = kind == BodyKind.BONE;
        SoundEvent creak = bone ? SoundEvents.BONE_BLOCK_STEP : SoundEvents.WOOD_STEP;
        SoundEvent crack = bone ? SoundEvents.BONE_BLOCK_BREAK : SoundEvents.WOOD_BREAK;
        switch (event) {
            case SLACK, SKIN_TEARS -> sounds.play(creak, 0.9F, 0.7F);
            case JOINT_HOLDS, TENDONS_HOLD -> sounds.play(creak, 1.0F, 0.5F);
            case JOINT_POPS -> sounds.play(crack, 0.8F, 1.1F);
            case MUSCLE_RIPS -> {
                sounds.play(crack, 0.9F, 0.9F);
                sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.8F, 0.9F);
            }
            case LAST_GIVES -> sounds.play(SoundEvents.TURTLE_EGG_CRACK, 0.7F, 0.7F);
        }
    }

    /** Sounds at the joint, all {@code pitch} times theirs. */
    private record Sounds(LivingEntity held, Vec3 at, float pitch) {

        void play(SoundEvent sound, float volume, float soundPitch) {
            held.level().playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, soundPitch * pitch, false);
        }
    }
}
