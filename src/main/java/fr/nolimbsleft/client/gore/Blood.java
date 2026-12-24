package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.corpse.Corpse;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.mob.SpiderStance;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The blood this client sees (with gore on): drops flying from a fresh wound or a severed limb, the
 * blood they leave where they land ({@link BloodStains}), bits of flesh
 * lying about, and the wounds still bleeding, spurting with each heartbeat then dripping. Simulated each
 * tick by {@link #tick}, on this client only; drawn by {@link BloodRenderer}.
 */
public final class Blood {

    /** A drop of blood, or a bit of flesh ({@code bit}: it bounces, then lies there). */
    public static final class Drop {
        public double x;
        public double y;
        public double z;
        public double xo;
        public double yo;
        public double zo;
        double vx;
        double vy;
        double vz;
        public final float size;
        public final boolean bit;
        /** What makes a bit unlike the others: its material, its sides, its turn. */
        final int look = RANDOM.nextInt(1 << 20);
        final BloodLook blood;
        /** Whether it feeds the pool where it lands, rather than splatter. */
        boolean pools;
        int age;
        /** When it came to rest (a bit), in {@link #now} ticks; -1 while it moves. */
        long restingSince = -1;
        /** A splatter fallen off a block that went: the size it splats at again (0: as a drop's splatter). */
        float splatSize;

        Drop(BloodLook blood, Vec3 at, Vec3 velocity, float size, boolean bit) {
            this.blood = blood;
            x = xo = at.x;
            y = yo = at.y;
            z = zo = at.z;
            vx = velocity.x;
            vy = velocity.y;
            vz = velocity.z;
            this.size = size;
            this.bit = bit;
        }

        /** Its speed, blocks per tick. */
        public double speed() {
            return Math.sqrt(vx * vx + vy * vy + vz * vz);
        }

        /** 1 while it lies there, fading to 0 at the end of its time (bits only; drops in flight are always 1). */
        public float alpha(float partialTick) {
            return restingSince < 0 ? 1.0F : fade(restingSince, partialTick);
        }
    }

    /**
     * A wound still bleeding, on that very entity: a player who respawns is a new entity with the same id,
     * which must not bleed from where its limb is back.
     */
    private static final class Bleed {
        final LivingEntity entity;
        final Limb limb;
        /** The second leg of a spider's pair. */
        final boolean second;
        final long start = now;
        long lastBeat = now - GoreTuning.HEARTBEAT_TICKS;

        Bleed(LivingEntity entity, Limb limb, boolean second) {
            this.entity = entity;
            this.limb = limb;
            this.second = second;
        }
    }

    private static final List<Drop> DROPS = new ArrayList<>();
    private static final List<Bleed> BLEEDS = new ArrayList<>();
    /** Where the torn end of each severed limb was on the ground, the tick before, by entity id. */
    private static final Map<Integer, Vec3> DRAGGED = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static final int TICKS_PER_SECOND = 20;
    private static long now;

    private Blood() {}

    public static List<Drop> drops() {
        return DROPS;
    }

    public static Iterable<BloodStains.Splatter> splatters() {
        return BloodStains.splatters();
    }

    /** This client's own clock, in ticks, for the splatters' ages. */
    public static long now() {
        return now;
    }

    /** Leaving the world: everything goes. */
    public static void clear() {
        DROPS.clear();
        BloodStains.clear();
        BLEEDS.clear();
        DRAGGED.clear();
    }

    // --- Sources ---

    /** A burst of {@code drops} drops (and {@code bits} bits of flesh) out of {@code at}, around {@code direction}. */
    public static void burst(Vec3 at, Vec3 direction, Vec3 carried, int drops, int bits) {
        burst(BloodLook.RED, at, direction, carried, drops, bits);
    }

    /** The same, of {@code blood}. */
    public static void burst(BloodLook blood, Vec3 at, Vec3 direction, Vec3 carried, int drops, int bits) {
        for (int i = 0; i < drops + bits; i++) {
            boolean bit = i >= drops;
            double speed = Mth.lerp(RANDOM.nextDouble(), GoreTuning.BURST_SPEED_MIN, GoreTuning.BURST_SPEED_MAX) * (bit ? 0.7 : 1.0);
            Vec3 velocity = cone(direction, GoreTuning.BURST_CONE).scale(speed).add(carried);
            float size = bit ? Mth.lerp(RANDOM.nextFloat(), 0.05F, 0.08F) : dropSize();
            add(new Drop(blood, at, velocity, size, bit));
        }
    }

    /** {@code entity}'s wound where {@code limb} was (the {@code second} leg of a spider's pair) keeps bleeding for a while. */
    public static void bleed(LivingEntity entity, Limb limb, boolean second) {
        BLEEDS.add(new Bleed(entity, limb, second));
    }

    /**
     * Where the wound of {@code limb} is on {@code entity}, in the world: the middle of its stump's torn
     * end, where the body is drawn (held by a grabber, or being let down, the grab's scene places it away
     * from the entity's own position); and which way it opens ({@code direction} filled in, if not null):
     * outwards and down for an arm, down for a leg, up for the neck, turned with the body.
     */
    public static Vec3 wound(LivingEntity entity, Limb limb, float partialTick, Vector3f direction) {
        return wound(entity, limb, false, partialTick, direction);
    }

    /** The same, {@code second} for the second leg of a spider's pair. */
    static Vec3 wound(LivingEntity entity, Limb limb, boolean second, float partialTick, Vector3f direction) {
        Function<Vector3fc, Vec3> toWorld = drawnBody(entity, partialTick);
        if (LimbBodies.plan(entity) == BodyPlan.SPIDER) return SpiderGore.wound(limb, second, toWorld, direction);
        // A mob not built to a player's measure (an enderman) bleeds from its own shoulders; a baby's are not where its model has them.
        BodyShape shape = entity.isBaby() ? null : BodyLooks.drawnShape(entity.getUUID());
        Vector3fc pivot = shape == null ? limb.pivot() : shape.pivot(limb);
        Vector3f model;
        if (limb.isHead()) {
            model = new Vector3f(0.0F, NeckPlaces.of(entity).y() - GoreTuning.NECK_STUMP, 0.0F);
        } else if (shape == null) {
            model = new Vector3f(pivot.x() + limb.axisX(false), pivot.y() + limb.tearY() + 1.0F, 0.0F);
        } else {
            BodyShape.LimbBox box = shape.limb(limb);
            model = new Vector3f(pivot.x() + (box.x0() + box.x1()) / 2.0F, pivot.y() + box.tearY(limb) + 1.0F, pivot.z() + (box.z0() + box.z1()) / 2.0F);
        }
        Vec3 at = toWorld.apply(model);
        if (direction != null) {
            // Model y points down; the right side of the body is towards -x.
            Vec3 down = toWorld.apply(new Vector3f(model).add(0.0F, 1.0F, 0.0F)).subtract(at).normalize();
            Vec3 open;
            if (limb.isHead()) {
                open = down.scale(-1.0);
            } else {
                Vec3 out = toWorld.apply(new Vector3f(model).add(limb.isRight() ? -1.0F : 1.0F, 0.0F, 0.0F)).subtract(at).normalize();
                open = limb.isArm() ? out.scale(0.75).add(down.scale(0.65)) : out.scale(0.25).add(down);
            }
            direction.set((float) open.x, (float) open.y, (float) open.z).normalize();
        }
        return at;
    }

    /** Model pixels of {@code entity}'s body to the world, where its model is drawn at {@code partialTick}. */
    private static Function<Vector3fc, Vec3> drawnBody(LivingEntity entity, float partialTick) {
        Corpse corpse = Corpses.of(entity);
        if (corpse != null) return model -> corpse.toWorld(model, partialTick);
        GrabScene scene = GrabClient.asHeld(entity, partialTick);
        if (scene != null) return scene.heldFrame()::toWorld;
        // The renderer's place for it: from xOld, which is not always xo.
        Vec3 feet = new Vec3(Mth.lerp(partialTick, entity.xOld, entity.getX()), Mth.lerp(partialTick, entity.yOld, entity.getY()),
                Mth.lerp(partialTick, entity.zOld, entity.getZ()));
        float yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        if (LimbBodies.plan(entity) == BodyPlan.SPIDER) feet = feet.subtract(0.0, SpiderStance.sunk(entity), 0.0);
        if (LimbBodies.build(entity) == fr.nolimbsleft.limb.LimbBuild.WARDEN && !LimbPresence.isPresent(entity, Limb.RIGHT_LEG)
                && !LimbPresence.isPresent(entity, Limb.LEFT_LEG)) {
            feet = feet.subtract(0, fr.nolimbsleft.limb.WardenBody.LEGLESS_DROP * Limb.PIXEL * LimbBodies.frameScale(entity), 0);
        }
        return new BodyFrame(feet, yaw, LimbBodies.frameScale(entity))::toWorld;
    }

    // --- Each tick ---

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            clear();
            return;
        }
        now++;
        tickBleeds(level);
        tickSevered(level);
        if (now % GoreTuning.SUPPORT_CHECK_TICKS == 0) fallOffGone(level);
        tickDrops(mc, level);
        BloodStains.tick();
    }

    /**
     * Blood and bits on blocks that are not there any more (broken, or turned to air) do not stay in the
     * air: a splatter drips off, a drop that falls to the next thing below and splats there again, as big;
     * a bit lying there falls on.
     */
    private static void fallOffGone(ClientLevel level) {
        List<Drop> fallen = new ArrayList<>();
        BloodStains.fallOffGone(level, splatter -> {
            Vec3 out = new Vec3(splatter.face().step()).scale(GoreTuning.FALLEN_OFF);
            Drop drop = new Drop(splatter.blood(), splatter.center().add(out), new Vec3(0.0, -0.02, 0.0), GoreTuning.DROP_MIN, false);
            drop.splatSize = splatter.width();
            fallen.add(drop);
        });
        for (Drop drop : fallen) add(drop);
        for (Drop drop : DROPS) {
            if (drop.restingSince < 0 || holds(level, BlockPos.containing(drop.x, drop.y - drop.size / 2.0 - GoreTuning.FALLEN_OFF, drop.z))) continue;
            drop.restingSince = -1;
            drop.age = 0;
        }
    }

    /** For the automatic test: how many splatters are on blocks that are not there. */
    public static int floatingSplatters(ClientLevel level) {
        return BloodStains.floating(level);
    }

    /** Whether there is something at {@code pos} to hold blood up. */
    static boolean holds(ClientLevel level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Spurts on each heartbeat, weaker each time, then drips, slower and slower. */
    private static void tickBleeds(ClientLevel level) {
        Iterator<Bleed> it = BLEEDS.iterator();
        Vector3f direction = new Vector3f();
        while (it.hasNext()) {
            Bleed bleed = it.next();
            long age = now - bleed.start;
            LivingEntity entity = bleed.entity;
            if (age > GoreTuning.DRIP_TICKS || !isBleeding(level, entity, bleed.limb)) {
                it.remove();
                continue;
            }
            Vec3 at = wound(entity, bleed.limb, bleed.second, 1.0F, direction);
            BloodLook blood = BloodLook.of(TearEffects.kindOf(entity));
            Vec3 carried = Corpses.of(entity) != null ? Vec3.ZERO : entity.position().subtract(entity.xo, entity.yo, entity.zo);
            // The heart slows down as the body empties.
            boolean beat = now - bleed.lastBeat >= GoreTuning.HEARTBEAT_TICKS * (1.0F + age / GoreTuning.HEART_SLOWS_TICKS);
            if (beat) bleed.lastBeat = now;
            if (beat && age < GoreTuning.SPURT_TICKS) {
                float strength = 1.0F - (float) age / GoreTuning.SPURT_TICKS;
                int count = Math.max(1, Math.round(GoreTuning.SPURT_DROPS * strength));
                for (int i = 0; i < count; i++) {
                    Vec3 velocity = cone(new Vec3(direction), 0.35).scale(GoreTuning.SPURT_SPEED * (0.5 + strength) * (0.6 + 0.4 * RANDOM.nextDouble()));
                    add(new Drop(blood, at, velocity.add(carried), dropSize(), false));
                }
                if (age < GoreTuning.HEARTBEAT_TICKS * 3) {
                    level.playLocalSound(at.x, at.y, at.z, SoundEvents.HONEY_BLOCK_STEP, SoundSource.PLAYERS, 0.5F * strength + 0.2F,
                            1.3F + RANDOM.nextFloat() * 0.2F, false);
                }
            }
            // It drips mostly on the beat, slower and slower.
            float dripping = 1.0F - (float) age / GoreTuning.DRIP_TICKS;
            float pulse = now - bleed.lastBeat < GoreTuning.PULSE_TICKS ? GoreTuning.PULSE_DRIPS : GoreTuning.BETWEEN_DRIPS;
            if (RANDOM.nextFloat() < GoreTuning.DRIP_CHANCE * dripping * pulse) {
                Vec3 drip = new Vec3((RANDOM.nextDouble() - 0.5) * 0.02, -0.02, (RANDOM.nextDouble() - 0.5) * 0.02);
                drip(blood, at, drip.add(carried));
            }
        }
    }

    /**
     * Whether {@code entity} can still bleed where {@code limb} was: still this client's entity of that id,
     * alive (the dying body falls over, a wound would bleed from where it stood), and still missing the limb;
     * or a corpse, which bleeds from where it lies.
     */
    private static boolean isBleeding(ClientLevel level, LivingEntity entity, Limb limb) {
        if (Corpses.of(entity) != null) return !LimbPresence.isPresent(entity, limb);
        return !entity.isRemoved() && level.getEntity(entity.getId()) == entity && entity.isAlive()
                && !LimbPresence.isPresent(entity, limb);
    }

    /** A thrown limb drips from its torn end while it flies, smears the ground it slides over, and bleeds into a pool where it comes to rest. */
    private static void tickSevered(ClientLevel level) {
        Quaternionf turn = new Quaternionf();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof SeveredLimb severed) || severed.tickCount > GoreTuning.TRAIL_TICKS || !severed.bodyKind().bleeds()) continue;
            Vec3 end = tornEnd(severed, turn);
            Vec3 before = DRAGGED.remove(severed.getId());
            if (!severed.onGround()) {
                if (RANDOM.nextFloat() < GoreTuning.TRAIL_CHANCE) {
                    Vec3 velocity = severed.motion().scale(0.5).add((RANDOM.nextDouble() - 0.5) * 0.04, 0.0, (RANDOM.nextDouble() - 0.5) * 0.04);
                    add(new Drop(BloodLook.of(severed.bodyKind()), end, velocity, dropSize(), false));
                }
                continue;
            }
            boolean feeds = severed.isResting() && severed.tickCount % GoreTuning.SEVERED_POOL_TICKS == 0;
            DRAGGED.put(severed.getId(), end);
            boolean smears = !severed.isResting() && before != null && end.subtract(before).horizontalDistance() > GoreTuning.SMEAR_STEP;
            if (!feeds && !smears) continue;
            BlockHitResult ground = level.clip(new ClipContext(end.add(0.0, 0.1, 0.0), end.add(0.0, -0.5, 0.0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, severed));
            if (ground.getType() != HitResult.Type.BLOCK || ground.getDirection() != Direction.UP) continue;
            BloodLook blood = BloodLook.of(severed.bodyKind());
            if (feeds) BloodStains.feed(level, blood, ground, 1.0F);
            else BloodStains.drag(blood, ground, before, GoreTuning.SMEAR_WIDTH * severed.scale());
        }
        DRAGGED.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    /** The middle of a severed limb's torn end (a head's neck), in the world. */
    private static Vec3 tornEnd(SeveredLimb severed, Quaternionf turn) {
        Limb limb = severed.limb();
        if (limb.isHead()) return HeadPlacement.of(severed, 1.0F).toWorld(new Vector3f(0.0F, limb.tearY(), 0.0F));
        BodyShape.LimbBox box = BodyLooks.of(severed.owner()).shape().limb(limb);
        float at = !severed.bodyKind().bends() ? (box.tearY(limb) + box.bottom()) / 2.0F : box.jointY(limb);
        // Up along the limb (y is down in the model).
        Vector3f toEnd = severed.orientation(1.0F, turn).transform(new Vector3f(0.0F, (at - box.tearY(limb)) * Limb.PIXEL * severed.scale(), 0.0F));
        return SeveredLimbDrawing.place(severed, 1.0F).add(toEnd.x, toEnd.y, toEnd.z);
    }

    private static void tickDrops(Minecraft mc, ClientLevel level) {
        Entity viewer = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        Iterator<Drop> it = DROPS.iterator();
        while (it.hasNext()) {
            Drop drop = it.next();
            drop.xo = drop.x;
            drop.yo = drop.y;
            drop.zo = drop.z;
            if (drop.restingSince >= 0) {
                if (drop.alpha(0) <= 0) it.remove();
                continue;
            }
            if (++drop.age > GoreTuning.DROP_LIFE) {
                it.remove();
                continue;
            }
            drop.vy -= GoreTuning.DROP_GRAVITY;
            drop.vx *= GoreTuning.DROP_DRAG;
            drop.vy *= GoreTuning.DROP_DRAG;
            drop.vz *= GoreTuning.DROP_DRAG;
            Vec3 from = new Vec3(drop.x, drop.y, drop.z);
            Vec3 to = from.add(drop.vx, drop.vy, drop.vz);
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.BLOCK) {
                drop.x = to.x;
                drop.y = to.y;
                drop.z = to.z;
                continue;
            }
            Vec3 at = hit.getLocation();
            if (!drop.bit) {
                float size = drop.splatSize > 0.0F ? drop.splatSize
                        : Math.min(GoreTuning.SPLAT_MAX, drop.size * (GoreTuning.SPLAT_SCALE + GoreTuning.SPLAT_SPEED_SCALE * (float) drop.speed()));
                if (drop.pools && hit.getDirection() == Direction.UP) BloodStains.feed(level, drop.blood, hit, 1.0F);
                else BloodStains.land(level, drop.blood, hit, new Vec3(drop.vx, drop.vy, drop.vz), size);
                if (RANDOM.nextFloat() < 0.08F) {
                    level.playLocalSound(at.x, at.y, at.z, SoundEvents.POINTED_DRIPSTONE_DRIP_LAVA, SoundSource.PLAYERS, 0.35F,
                            0.8F + RANDOM.nextFloat() * 0.4F, false);
                }
                it.remove();
                continue;
            }
            // A bit of flesh: back off the face it hit, losing most of its speed, until it lies still.
            Direction face = hit.getDirection();
            Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            drop.x = at.x + normal.x * drop.size / 2;
            drop.y = at.y + normal.y * drop.size / 2;
            drop.z = at.z + normal.z * drop.size / 2;
            double into = drop.vx * normal.x + drop.vy * normal.y + drop.vz * normal.z;
            drop.vx = (drop.vx - (1 + GoreTuning.BIT_BOUNCE) * into * normal.x) * 0.5;
            drop.vy = (drop.vy - (1 + GoreTuning.BIT_BOUNCE) * into * normal.y) * 0.5;
            drop.vz = (drop.vz - (1 + GoreTuning.BIT_BOUNCE) * into * normal.z) * 0.5;
            if (face == Direction.UP && drop.speed() < 0.05) {
                drop.restingSince = now;
                BloodStains.splat(drop.blood, hit, BloodPicture.SPLAT, drop.size * 3.0F, drop.size * 3.0F, RANDOM.nextFloat() * Mth.TWO_PI);
            }
        }
    }

    /** A drop falling off {@code at} (a stump, the end of a spine, a joint coming apart), moving at {@code velocity}: it pools with the others. */
    public static void drip(Vec3 at, Vec3 velocity) {
        drip(BloodLook.RED, at, velocity);
    }

    public static void drip(BloodLook blood, Vec3 at, Vec3 velocity) {
        Drop drop = new Drop(blood, at, velocity, dropSize(), false);
        drop.pools = true;
        add(drop);
    }

    /** A drop thrown out of {@code at} at {@code velocity}: it splatters where it lands. */
    public static void spit(BloodLook blood, Vec3 at, Vec3 velocity) {
        add(new Drop(blood, at, velocity, dropSize(), false));
    }

    /** Mostly small, a few heavy ones. */
    private static float dropSize() {
        float pick = RANDOM.nextFloat();
        return Mth.lerp(pick * pick, GoreTuning.DROP_MIN, GoreTuning.DROP_MAX);
    }

    /** {@code drops} drops' worth of blood spreading on the ground just under {@code at}; nothing if there is no ground there. */
    static void pool(ClientLevel level, Entity source, Vec3 at, float drops) {
        BlockHitResult ground = level.clip(new ClipContext(at, at.add(0.0, -0.6, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
        if (ground.getType() == HitResult.Type.BLOCK && ground.getDirection() == Direction.UP) BloodStains.feed(level, BloodLook.RED, ground, drops);
    }

    private static void add(Drop drop) {
        if (DROPS.size() >= GoreTuning.MAX_DROPS) DROPS.remove(0);
        DROPS.add(drop);
    }

    /** A direction within {@code spread} radians of {@code axis}, at random. */
    private static Vec3 cone(Vec3 axis, double spread) {
        Vec3 random = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).scale(spread * 0.6);
        return axis.normalize().add(random).normalize();
    }

    /** 1, then down to 0 over the last seconds of a splatter's (or a bit's) time. */
    static float fade(long born, float partialTick) {
        float age = (now - born + partialTick) / TICKS_PER_SECOND;
        return Mth.clamp((GoreTuning.SPLAT_SECONDS + GoreTuning.SPLAT_FADE_SECONDS - age) / GoreTuning.SPLAT_FADE_SECONDS, 0.0F, 1.0F);
    }
}
