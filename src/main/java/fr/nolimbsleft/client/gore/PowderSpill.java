package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * What a creeper holds instead of blood ({@link BodyKind#POWDER}): dark grey grains running out of its torn neck, where the body is held or
 * lies, and out of its head, with a few dying sparks. The same with the gore setting off: nothing in it is flesh. Ticked by {@code ClientEvents}.
 */
public final class PowderSpill {

    /** How long a neck spills, less and less, and how many grains a tick at first; how long it still sparks. */
    private static final int BODY_TICKS = 150;
    private static final float GRAINS = 9.0F;
    private static final int SPARK_TICKS = 45;
    private static final float SPARK_CHANCE = 0.4F;
    /** The same of a head flying off. */
    private static final int HEAD_TICKS = 50;
    private static final float HEAD_GRAINS = 5.0F;
    private static final float LEAKING = 6.0F;
    /** How big a grain is, and a bit of moss, against the bits of a broken block; for each shard of another body, so many grains fly. */
    private static final float GRAIN_SIZE = 0.3F;
    private static final float MOSS_SIZE = 0.6F;
    private static final int BURST = 3;
    private static final double SPREAD = 0.09;
    /** Grains start this far around the middle of the neck (blocks). */
    private static final double WIDTH = 0.16;
    /** The torn end of a head's neck, in its own space (model pixels). */
    private static final Vector3f NECK = new Vector3f(0.0F, 1.5F, 0.0F);

    private static final ParticleOptions GRAIN = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState());
    private static final ParticleOptions MOSS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState());

    private record Spill(LivingEntity body, long since) {}

    private static final List<Spill> SPILLS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static long ticks;

    private PowderSpill() {}

    /** The head of {@code body} has just been torn off. */
    static void begin(LivingEntity body) {
        SPILLS.add(new Spill(body, ticks));
    }

    /** Out of a neck torn open so far ({@code opening}, 0 to 1), its head still on. */
    public static void leak(Vec3 at, float opening) {
        pour(at, Vec3.ZERO, LEAKING * opening);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        Vector3f direction = new Vector3f();
        for (Iterator<Spill> it = SPILLS.iterator(); it.hasNext(); ) {
            Spill spill = it.next();
            long age = ticks - spill.since();
            LivingEntity body = spill.body();
            boolean there = Corpses.of(body) != null || level.getEntity(body.getId()) == body && !LimbPresence.isPresent(body, Limb.HEAD);
            if (age > BODY_TICKS || !there) {
                it.remove();
                continue;
            }
            Vec3 at = Blood.wound(body, Limb.HEAD, 1.0F, direction);
            float left = 1.0F - (float) age / BODY_TICKS;
            pour(at, new Vec3(direction).scale(0.05), GRAINS * left * left);
            if (age < SPARK_TICKS && RANDOM.nextFloat() < SPARK_CHANCE * (1.0F - (float) age / SPARK_TICKS)) spark(level, at, new Vec3(direction));
            GrabScene scene = GrabClient.asHeld(body, 1.0F);
            if (scene != null && scene.heldHead() != null) pour(scene.heldHead().toWorld(NECK), Vec3.ZERO, HEAD_GRAINS);
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof SeveredLimb head) || head.bodyKind() != BodyKind.POWDER || !head.limb().isHead() || head.tickCount > HEAD_TICKS) continue;
            pour(HeadPlacement.of(head, 1.0F).toWorld(NECK), Vec3.ZERO, HEAD_GRAINS * (1.0F - (float) head.tickCount / HEAD_TICKS));
        }
    }

    /** {@code count} grains a tick, on the whole, out of {@code at}. */
    private static void pour(Vec3 at, Vec3 way, float count) {
        for (float left = count; left > RANDOM.nextFloat(); left--) {
            tiny(GRAIN, at.add(around(WIDTH), around(0.05), around(WIDTH)), way.add(around(SPREAD), 0.0, around(SPREAD)), GRAIN_SIZE);
        }
    }

    /** Grains and bits of moss thrown out of {@code at}, around {@code direction}, for {@code count} shards. */
    static void burst(Vec3 at, Vec3 direction, int count) {
        for (int i = 0; i < count * BURST; i++) {
            boolean moss = i % (2 * BURST) == 0;
            Vec3 way = direction.scale(GoreTuning.SHARD_SPEED).add(around(GoreTuning.SHARD_SPREAD), RANDOM.nextDouble() * GoreTuning.SHARD_SPREAD, around(GoreTuning.SHARD_SPREAD));
            tiny(moss ? MOSS : GRAIN, at, way, moss ? MOSS_SIZE : GRAIN_SIZE);
        }
    }

    /** A particle {@code size} times as big as the game's own; null if it draws none (too many of them, or too far). */
    @Nullable
    public static Particle tiny(ParticleOptions kind, Vec3 at, Vec3 way, float size) {
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(kind, at.x, at.y, at.z, way.x, way.y, way.z);
        return particle == null ? null : particle.scale(size);
    }

    private static void spark(ClientLevel level, Vec3 at, Vec3 way) {
        level.addParticle(RANDOM.nextBoolean() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE, at.x + around(WIDTH), at.y, at.z + around(WIDTH),
                way.x * 0.08 + around(0.05), way.y * 0.08 + around(0.05), way.z * 0.08 + around(0.05));
    }

    private static double around(double width) {
        return Mth.lerp(RANDOM.nextDouble(), -width / 2.0, width / 2.0);
    }

    /** Leaving the world. */
    public static void clear() {
        SPILLS.clear();
    }
}
