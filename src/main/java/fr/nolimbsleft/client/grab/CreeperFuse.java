package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.gore.PowderSpill;
import fr.nolimbsleft.grab.HeldFuse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * What tells that a creeper in a grabber's hands is about to explode ({@link HeldFuse}): a hiss that rises, flashes that quicken, sparks
 * and smoke out of its neck; put out, it all dies down. Client only, from {@link GrabClient}'s ticks.
 */
public final class CreeperFuse {

    //? if >=26.1 {
    /*/^* A creeper's render state, which carries its {@link #flash}. ^/
    public interface Flashing {
        float nolimbsleft$flash();

        void nolimbsleft$setFlash(float flash);
    }
    *///?}

    /** How many times it flashes until it explodes: so many at an even pace, and so many more and more quickly. */
    private static final float EVEN_FLASHES = 3.0F;
    private static final float QUICK_FLASHES = 8.0F;
    private static final float FAINTEST_FLASH = 0.4F;
    /** Sparks per tick, its fuse just lit and about to explode. */
    private static final float FEW_SPARKS = 0.25F;
    private static final float MANY_SPARKS = 6.0F;
    private static final double SPARK_SPEED = 0.09;
    /** They are small, against the game's own; flames only lick the neck, gone at once (ticks). */
    private static final float SIZE = 0.6F;
    private static final int FLAME_TICKS = 3;
    /** Where they come out: around the top of its body (model pixels). */
    private static final float NECK_Y = 5.8F;
    private static final float NECK_HALF_WIDTH = 4.2F;
    private static final float NECK_HALF_DEPTH = 2.6F;

    /** The hiss of each creeper held, by its entity id. */
    private static final Map<Integer, Hiss> HISSES = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private CreeperFuse() {}

    /** Whether the fuse of {@code creeper}, held, burns: not once the grabber is tearing its head off. */
    private static boolean burns(Creeper creeper) {
        return HeldFuse.isHeld(creeper) && creeper.getSwellDir() > 0;
    }

    /** How white {@code creeper}, in a grabber's hands, flashes at {@code partialTick} (0 to 1); not a number if nobody holds it: as vanilla has it. */
    public static float flash(Creeper creeper, float partialTick) {
        if (!HeldFuse.isHeld(creeper)) return Float.NaN;
        if (!burns(creeper)) return 0.0F;
        float burnt = Mth.clamp(creeper.getSwelling(partialTick), 0.0F, 1.0F);
        float flashes = EVEN_FLASHES * burnt + QUICK_FLASHES * burnt * burnt * burnt;
        return Mth.frac(flashes) < 0.5F ? 0.0F : Mth.lerp(burnt, FAINTEST_FLASH, 1.0F);
    }

    /** One tick of {@code creeper}, held as {@code scene} has it. */
    static void tick(Creeper creeper, GrabScene scene) {
        HISSES.values().removeIf(Hiss::isStopped);
        float burnt = Mth.clamp(creeper.getSwelling(1.0F), 0.0F, 1.0F);
        HeadTear tear = scene.headTear();
        if (tear != null && !tear.isSnapped() && tear.opening() > 0.0F) PowderSpill.leak(HeadTearEvents.tear(scene, creeper), tear.opening());
        if (!burns(creeper)) {
            if (burnt > 0.0F && RANDOM.nextFloat() < burnt) emit(ParticleTypes.SMOKE, scene, 0.02);
            return;
        }
        if (!HISSES.containsKey(creeper.getId())) {
            Hiss hiss = new Hiss(creeper);
            HISSES.put(creeper.getId(), hiss);
            Minecraft.getInstance().getSoundManager().play(hiss);
        }
        float sparks = Mth.lerp(burnt * burnt, FEW_SPARKS, MANY_SPARKS);
        for (float left = sparks; left > RANDOM.nextFloat(); left--) {
            emit(RANDOM.nextFloat() < 0.6F ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMALL_FLAME, scene, SPARK_SPEED);
        }
        if (RANDOM.nextFloat() < 0.15F + 0.6F * burnt) emit(ParticleTypes.SMOKE, scene, 0.03);
    }

    /** A particle out of the neck, outwards and up. */
    private static void emit(ParticleOptions particle, GrabScene scene, double speed) {
        boolean front = RANDOM.nextFloat() < 0.7F;
        float along = RANDOM.nextFloat() * 2.0F - 1.0F;
        Vector3f from = front ? new Vector3f(along * NECK_HALF_WIDTH, NECK_Y, RANDOM.nextBoolean() ? -NECK_HALF_DEPTH : NECK_HALF_DEPTH)
                : new Vector3f(RANDOM.nextBoolean() ? -NECK_HALF_WIDTH : NECK_HALF_WIDTH, NECK_Y, along * NECK_HALF_DEPTH);
        Vec3 at = scene.heldFrame().toWorld(from);
        Vec3 out = at.subtract(scene.heldFrame().toWorld(new Vector3f(0.0F, NECK_Y + 1.5F, 0.0F))).normalize().scale(speed * (0.5 + RANDOM.nextDouble()));
        Particle drawn = PowderSpill.tiny(particle, at, out, SIZE);
        if (drawn != null && particle == ParticleTypes.SMALL_FLAME) drawn.setLifetime(FLAME_TICKS + RANDOM.nextInt(FLAME_TICKS));
    }

    /** Leaving the world. */
    static void clear() {
        HISSES.clear();
    }

    /** Vanilla's hiss gone on for as long as the fuse burns, higher and louder; put out or let go, it dies away. */
    private static final class Hiss extends AbstractTickableSoundInstance {

        private static final float LOW = 0.5F;
        private static final float HIGH = 1.7F;
        private static final float DYING = 0.82F;

        private final Creeper creeper;

        Hiss(Creeper creeper) {
            super(SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, RandomSource.create());
            this.creeper = creeper;
            looping = true;
            volume = 0.5F;
            pitch = LOW;
            follow();
        }

        private void follow() {
            x = creeper.getX();
            y = creeper.getY() + 1.0;
            z = creeper.getZ();
        }

        @Override
        public void tick() {
            follow();
            if (!creeper.isRemoved() && creeper.isAlive() && burns(creeper)) {
                float burnt = Mth.clamp(creeper.getSwelling(1.0F), 0.0F, 1.0F);
                pitch = Mth.lerp(burnt, LOW, HIGH);
                volume = Mth.lerp(burnt, 0.5F, 1.0F);
                return;
            }
            volume *= DYING;
            pitch = Math.max(LOW, pitch * 0.93F);
            if (volume < 0.03F || creeper.isRemoved()) stop();
        }
    }
}
