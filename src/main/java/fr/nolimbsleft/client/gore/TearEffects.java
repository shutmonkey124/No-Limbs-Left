package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.mixin.client.LivingEntityInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The moment a limb (or the head) is torn off, as this client sees it (the server said so: {@code NoLimbsLeftClient}):
 * the body's cry, tearing and cracking sounds, the body jolting away from the wound, and with gore on, on a
 * body of flesh, a burst of blood and bits of flesh out of the joint, a red flash, and the wound bleeding a
 * while ({@link Blood}). A skeleton's bone, an armour stand's wood, gives a shower of shards instead
 * ({@link BodyKind}). The torn-off limb itself is the server's ({@code limb.SeveredLimb}).
 */
public final class TearEffects {

    /** A jolt under way: when it started (in the entity's own ticks) and which way it leans (1: to the left). */
    private record Jolt(int startTick, float lean) {}

    private static final Map<Integer, Jolt> JOLTS = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private TearEffects() {}

    /** The server tore {@code limbs} off {@code owner}: shown if this client sees that body. */
    public static void onTorn(UUID owner, Set<Limb> limbs) {
        ClientLevel level = Minecraft.getInstance().level;
        LivingEntity entity = level == null ? null : LimbPresence.body(level, owner);
        if (entity != null && !limbs.isEmpty()) tear(entity, limbs);
    }

    /** Shows {@code limbs} torn off {@code entity}, now. */
    public static void tear(LivingEntity entity, Set<Limb> limbs) {
        BodyKind kind = kindOf(entity);
        boolean blood = ClientConfig.gore() && kind.bleeds();
        Vec3 carried = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        float lean = 0.0F;
        for (Limb limb : limbs) {
            wound(entity, limb, false, kind, blood, carried);
            // A spider's legs go by two; in a grabber's hands, the second is still on.
            if (GrabTuning.tearsLegs(LimbBodies.plan(entity), limb) && !GrabClient.isTearing(entity, limb, 1.0F)) wound(entity, limb, true, kind, blood, carried);
            // Away from a torn arm, towards a missing leg (the body loses its support there); a head jolts it back only.
            if (!limb.isHead()) lean += (limb.isRight() ? 1.0F : -1.0F) * (limb.isArm() ? 1.0F : -0.6F);
        }
        // Iron does not flinch.
        if (kind != BodyKind.IRON) JOLTS.put(entity.getId(), new Jolt(entity.tickCount, Mth.clamp(lean, -1.0F, 1.0F)));
        if (blood) entity.animateHurt(0.0F);
    }

    /** Shows the second leg of {@code pair} torn off {@code spider}, in a grabber's hands, now. */
    public static void tearSecond(LivingEntity spider, Limb pair) {
        BodyKind kind = kindOf(spider);
        boolean blood = ClientConfig.gore() && kind.bleeds();
        wound(spider, pair, true, kind, blood, spider.position().subtract(spider.xo, spider.yo, spider.zo));
        JOLTS.put(spider.getId(), new Jolt(spider.tickCount, pair.isRight() ? 1.0F : -1.0F));
        if (blood) spider.animateHurt(0.0F);
    }

    /** The wound where {@code limb} was ({@code second}: the second leg of a spider's pair): heard, bleeding or throwing chips. */
    private static void wound(LivingEntity entity, Limb limb, boolean second, BodyKind kind, boolean blood, Vec3 carried) {
        Vector3f direction = new Vector3f();
        Vec3 at = Blood.wound(entity, limb, second, 1.0F, direction);
        play(entity, at, cry(entity), 1.0F, 0.85F);
        sounds(entity, at, kind, blood);
        if (blood) {
            // A spider's leg is thin: less of it each time.
            boolean thin = kind == BodyKind.CHITIN && !limb.isHead();
            Blood.burst(BloodLook.of(kind), at, new Vec3(direction), carried, thin ? GoreTuning.THIN_BURST_DROPS : GoreTuning.BURST_DROPS,
                    thin ? 1 : GoreTuning.BURST_BITS);
            Blood.bleed(entity, limb, second);
        } else if (!kind.isSoft()) {
            shards(entity, at, new Vec3(direction), kind, GoreTuning.SHARDS);
            if (kind == BodyKind.POWDER) PowderSpill.begin(entity);
        }
    }

    /** What {@code entity} is made of, as far as the tear is concerned (flesh if it is not a body the mod knows). */
    public static BodyKind kindOf(LivingEntity entity) {
        BodyKind kind = LimbBodies.kind(entity);
        return kind == null ? BodyKind.FLESH : kind;
    }

    /** The cry {@code entity} gives when a limb is pulled off it: its own hurt sound, a player's for a player. */
    public static SoundEvent cry(LivingEntity entity) {
        if (entity instanceof Player) return SoundEvents.PLAYER_HURT;
        SoundEvent own = ((LivingEntityInvoker) entity).nolimbsleft$hurtSound(entity.damageSources().generic());
        return own != null ? own : SoundEvents.PLAYER_HURT;
    }

    private static void sounds(LivingEntity entity, Vec3 at, BodyKind kind, boolean blood) {
        switch (kind) {
            case FLESH -> {
                play(entity, at, SoundEvents.TURTLE_EGG_CRACK, 1.0F, 0.55F);
                if (blood) {
                    play(entity, at, SoundEvents.HONEY_BLOCK_BREAK, 1.0F, 0.5F);
                    play(entity, at, SoundEvents.SLIME_BLOCK_BREAK, 0.9F, 0.6F);
                } else {
                    play(entity, at, SoundEvents.WOOL_BREAK, 1.0F, 0.8F);
                }
            }
            case CHITIN -> {
                play(entity, at, SoundEvents.TURTLE_EGG_BREAK, 1.0F, 0.75F);
                play(entity, at, SoundEvents.TURTLE_EGG_CRACK, 1.0F, 0.6F);
                play(entity, at, blood ? SoundEvents.SLIME_SQUISH : SoundEvents.WOOL_BREAK, 0.8F, 0.9F);
            }
            case BONE -> {
                play(entity, at, SoundEvents.BONE_BLOCK_BREAK, 1.0F, 0.8F);
                play(entity, at, SoundEvents.TURTLE_EGG_CRACK, 1.0F, 0.7F);
            }
            case WOOD -> {
                play(entity, at, SoundEvents.WOOD_BREAK, 1.0F, 0.8F);
                play(entity, at, SoundEvents.ARMOR_STAND_BREAK, 0.8F, 1.0F);
            }
            case IRON -> {
                play(entity, at, SoundEvents.ANVIL_DESTROY, 0.8F, 0.75F);
                play(entity, at, SoundEvents.IRON_GOLEM_DAMAGE, 1.0F, 0.8F);
                play(entity, at, SoundEvents.NETHERITE_BLOCK_BREAK, 1.0F, 0.6F);
            }
            case POWDER -> {
                play(entity, at, SoundEvents.ROOTS_BREAK, 1.0F, 0.6F);
                play(entity, at, SoundEvents.SAND_BREAK, 1.0F, 0.7F);
                play(entity, at, SoundEvents.FIRE_EXTINGUISH, 0.35F, 1.7F);
            }
        }
    }

    /** A body of bone or wood cracking at {@code at}, before it breaks: {@code count} chips fly off, around {@code direction} (none off flesh). */
    public static void chips(LivingEntity entity, Vec3 at, Vec3 direction, int count) {
        BodyKind kind = kindOf(entity);
        if (!kind.isSoft()) shards(entity, at, direction, kind, count);
    }

    /** Bits of bone, splinters of wood, or powder and moss out of the break, around {@code direction}. */
    private static void shards(LivingEntity entity, Vec3 at, Vec3 direction, BodyKind kind, int count) {
        if (kind == BodyKind.POWDER) {
            PowderSpill.burst(at, direction, count);
            return;
        }
        BlockParticleOption shard = new BlockParticleOption(ParticleTypes.BLOCK,
                shardBlock(kind).defaultBlockState());
        if (kind == BodyKind.IRON) sparks(entity, at, direction, count);
        for (int i = 0; i < count; i++) {
            Vec3 velocity = direction.scale(GoreTuning.SHARD_SPEED)
                    .add((RANDOM.nextDouble() - 0.5) * GoreTuning.SHARD_SPREAD, RANDOM.nextDouble() * GoreTuning.SHARD_SPREAD,
                            (RANDOM.nextDouble() - 0.5) * GoreTuning.SHARD_SPREAD);
            entity.level().addParticle(shard, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
        }
    }

    private static Block shardBlock(BodyKind kind) {
        return switch (kind) {
            case BONE -> Blocks.BONE_BLOCK;
            case IRON -> Blocks.IRON_BLOCK;
            default -> Blocks.OAK_PLANKS;
        };
    }

    /** Iron torn from iron: sparks among its splinters. */
    private static void sparks(LivingEntity entity, Vec3 at, Vec3 direction, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 velocity = direction.scale(GoreTuning.SPARK_SPEED * (0.4 + RANDOM.nextDouble()))
                    .add((RANDOM.nextDouble() - 0.5) * GoreTuning.SPARK_SPREAD, (RANDOM.nextDouble() - 0.3) * GoreTuning.SPARK_SPREAD,
                            (RANDOM.nextDouble() - 0.5) * GoreTuning.SPARK_SPREAD);
            entity.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
            if (count >= GoreTuning.SHARDS && i % 7 == 0) entity.level().addParticle(ParticleTypes.LAVA, at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    private static void play(LivingEntity entity, Vec3 at, SoundEvent sound, float volume, float pitch) {
        entity.level().playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    /**
     * The body's jolt for entity {@code entityId} at {@code ageInTicks} (its tick count plus the partial
     * tick), in degrees: {@code roll} (positive: leaning to its left) and {@code pitch} (positive: back).
     * False when it is not jolting.
     */
    public static boolean jolt(int entityId, float ageInTicks, float[] rollPitch) {
        Jolt jolt = JOLTS.get(entityId);
        if (jolt == null) return false;
        float t = ageInTicks - jolt.startTick();
        if (t < 0 || t > GoreTuning.JOLT_TICKS) {
            if (t > GoreTuning.JOLT_TICKS) JOLTS.remove(entityId);
            return false;
        }
        // A damped swing: kicked away at once, swaying back once or twice.
        float swing = (float) Math.exp(-t / GoreTuning.JOLT_DAMPING_TICKS) * Mth.sin(Mth.TWO_PI * t / GoreTuning.JOLT_PERIOD_TICKS);
        rollPitch[0] = GoreTuning.JOLT_ROLL_DEGREES * jolt.lean() * swing;
        rollPitch[1] = GoreTuning.JOLT_PITCH_DEGREES * Math.abs(swing);
        return true;
    }

    /** Leaving the world. */
    public static void clear() {
        JOLTS.clear();
    }
}
