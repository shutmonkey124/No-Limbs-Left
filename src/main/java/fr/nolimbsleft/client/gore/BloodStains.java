package fr.nolimbsleft.client.gore;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * The blood lying on blocks: the splatters drops leave (round where they fall straight, drawn out where they
 * land at a slant), the drips that run down a wall from them, and the pools that grow where blood keeps
 * falling. It dries darker, then fades. Fed and ticked by {@link Blood}, drawn by {@link BloodRenderer}.
 */
public final class BloodStains {

    /**
     * Blood on a block face: {@code center} on the face's plane, {@code face} looking out of it, {@code length}
     * along the picture's width and {@code width} across it (blocks), turned by {@code angle} (radians), and
     * the block it is on.
     */
    public record Splatter(BloodLook blood, BloodPicture picture, int variant, Vec3 center, Direction face, float length, float width, float angle, long born,
                           BlockPos on) {}

    /** A drip down a wall from {@code top}, going down to {@code length} at most, over the blocks {@code on} to {@code lowest}. */
    public record Run(BloodLook blood, int variant, Vec3 top, Direction face, float length, float width, long born, BlockPos on, BlockPos lowest) {

        /** How far down it is, {@code age} ticks after it started: quick, then slower and slower. */
        public float reach(float age) {
            return length * (1.0F - (float) Math.exp(-age / GoreTuning.RUN_TICKS));
        }
    }

    /** A pool on top of a block, spreading as it is fed, over the blocks next to it if they are as high. */
    public static final class Pool {

        /** Blocks looked at on each side of the pool's own. */
        static final int AROUND = 1;

        final BloodLook blood;
        public final Vec3 center;
        public final int variant;
        /** Turned by this many quarters: its sides stay along the blocks', which cut it. */
        public final int quarters;
        final BlockPos on;
        private float volume;
        private float size;
        private float previousSize;
        private long fed;
        /** Which blocks around (x then z) hold it. */
        private final boolean[][] held = new boolean[2 * AROUND + 1][2 * AROUND + 1];

        private Pool(BloodLook blood, Vec3 center, BlockPos on) {
            this.blood = blood;
            this.center = center;
            this.on = on;
            variant = RANDOM.nextInt(2);
            quarters = RANDOM.nextInt(4);
        }

        public float size(float partialTick) {
            return Mth.lerp(partialTick, previousSize, size);
        }

        /** Whether the block {@code dx}, {@code dz} from its own holds it. */
        public boolean isHeld(int dx, int dz) {
            return held[dx + AROUND][dz + AROUND];
        }

        long fed() {
            return fed;
        }

        private void look(ClientLevel level) {
            for (int dx = -AROUND; dx <= AROUND; dx++) {
                for (int dz = -AROUND; dz <= AROUND; dz++) {
                    BlockPos pos = on.offset(dx, 0, dz);
                    VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
                    held[dx + AROUND][dz + AROUND] = !shape.isEmpty() && Math.abs(pos.getY() + shape.max(Direction.Axis.Y) - center.y) < 0.01
                            && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
                }
            }
        }
    }

    private static final Deque<Splatter> SPLATTERS = new ArrayDeque<>();
    private static final Deque<Run> RUNS = new ArrayDeque<>();
    private static final List<Pool> POOLS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static final int TICKS_PER_SECOND = 20;

    private BloodStains() {}

    public static Iterable<Splatter> splatters() {
        return SPLATTERS;
    }

    public static Iterable<Run> runs() {
        return RUNS;
    }

    public static List<Pool> pools() {
        return POOLS;
    }

    static void clear() {
        SPLATTERS.clear();
        RUNS.clear();
        POOLS.clear();
    }

    // --- Landing ---

    /** A drop {@code size} (blocks) landed at {@code velocity}: its splatter, and on a wall, maybe a drip running down from it. */
    static void land(ClientLevel level, BloodLook blood, BlockHitResult hit, Vec3 velocity, float size) {
        Direction face = hit.getDirection();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 along = velocity.subtract(normal.scale(velocity.dot(normal)));
        double speed = velocity.length();
        double slant = speed < 1.0E-6 ? 0.0 : along.length() / speed;
        if (slant > GoreTuning.STREAK_SLANT && along.length() > GoreTuning.STREAK_SPEED) {
            float width = size * 0.62F;
            float length = Math.min(GoreTuning.SPLAT_MAX * 1.3F, width * (1.6F + 1.2F * (float) slant));
            splat(blood, hit, RANDOM.nextBoolean() ? BloodPicture.STREAK : BloodPicture.STREAK_LOW, length, width, angle(face, along));
        } else {
            boolean fine = speed > GoreTuning.SPRAY_SPEED && RANDOM.nextFloat() < 0.25F;
            if (fine) size *= 0.75F;
            splat(blood, hit, fine ? BloodPicture.SPRAY : RANDOM.nextInt(3) == 0 ? BloodPicture.SMEAR : BloodPicture.SPLAT, size, size, RANDOM.nextFloat() * Mth.TWO_PI);
        }
        if (face.getAxis() != Direction.Axis.Y && size > GoreTuning.RUN_FROM && RANDOM.nextFloat() < GoreTuning.RUN_CHANCE) run(level, blood, hit, size);
    }

    /** Blood dragged over the ground from {@code from} to {@code hit}. */
    static void drag(BloodLook blood, BlockHitResult hit, Vec3 from, float width) {
        Vec3 along = hit.getLocation().subtract(from);
        splat(blood, hit, RANDOM.nextBoolean() ? BloodPicture.STREAK : BloodPicture.STREAK_LOW, (float) along.horizontalDistance() + width * 1.5F, width,
                angle(Direction.UP, along));
    }

    /** The turn that lays a picture's width along {@code along} on {@code face}. */
    private static float angle(Direction face, Vec3 along) {
        Vec3 across = across(face);
        Vec3 up = up(face, across);
        return (float) Math.atan2(along.dot(up), along.dot(across));
    }

    /** Two directions along {@code face}: a picture's width before it is turned, and what is up in it. */
    static Vec3 across(Direction face) {
        return face.getAxis() == Direction.Axis.Y ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0).cross(new Vec3(face.step()));
    }

    static Vec3 up(Direction face, Vec3 across) {
        return new Vec3(face.step()).cross(across);
    }

    /** A splatter where a drop hit, kept within the face of the block it hit. */
    static void splat(BloodLook blood, BlockHitResult hit, BloodPicture picture, float length, float width, float angle) {
        Direction face = hit.getDirection();
        Vec3 at = hit.getLocation();
        BlockPos on = hit.getBlockPos();
        Vec3 across = across(face);
        Vec3 up = up(face, across);
        Vec3 a = across.scale(Mth.cos(angle)).add(up.scale(Mth.sin(angle))).scale(length / 2.0);
        Vec3 b = up.scale(Mth.cos(angle)).subtract(across.scale(Mth.sin(angle))).scale(width / 2.0);
        double x = keepInside(at.x, on.getX(), Math.abs(a.x) + Math.abs(b.x));
        double y = keepInside(at.y, on.getY(), Math.abs(a.y) + Math.abs(b.y));
        double z = keepInside(at.z, on.getZ(), Math.abs(a.z) + Math.abs(b.z));
        Vec3 center = switch (face.getAxis()) {
            case X -> new Vec3(at.x, y, z);
            case Y -> new Vec3(x, at.y, z);
            case Z -> new Vec3(x, y, at.z);
        };
        SPLATTERS.addLast(new Splatter(blood, picture, RANDOM.nextInt(16), center, face, length, width, angle, Blood.now(), on));
    }

    private static double keepInside(double value, int block, double margin) {
        double half = Math.min(margin, 0.5);
        return Mth.clamp(value, block + half, block + 1 - half);
    }

    /** A drip from the splatter at {@code hit}, as far down as the wall goes (this block and the one below at most). */
    private static void run(ClientLevel level, BloodLook blood, BlockHitResult hit, float size) {
        BlockPos on = hit.getBlockPos();
        BlockPos below = on.below();
        BlockPos free = below.relative(hit.getDirection());
        boolean goesOn = level.getBlockState(below).isCollisionShapeFullBlock(level, below) && level.getBlockState(on).isCollisionShapeFullBlock(level, on)
                && level.getBlockState(free).getCollisionShape(level, free).isEmpty();
        Vec3 at = hit.getLocation();
        double room = at.y - (goesOn ? below.getY() : on.getY());
        float length = (float) Math.min(room, Mth.lerp(RANDOM.nextFloat(), GoreTuning.RUN_MIN, GoreTuning.RUN_MAX) * (0.6F + size));
        if (length < GoreTuning.RUN_MIN / 2.0F) return;
        RUNS.addLast(new Run(blood, RANDOM.nextInt(4), at, hit.getDirection(), length, GoreTuning.RUN_DRIP_WIDTH * (0.75F + 0.5F * RANDOM.nextFloat()), Blood.now(), on,
                goesOn && length > at.y - on.getY() ? below : on));
        if (RUNS.size() > GoreTuning.MAX_RUNS) RUNS.removeFirst();
    }

    /** {@code volume} drops' worth of blood falls at {@code hit}, on top of a block: into the pool there, or a new one. */
    static void feed(ClientLevel level, BloodLook blood, BlockHitResult hit, float volume) {
        Vec3 at = hit.getLocation();
        Pool pool = null;
        for (Pool other : POOLS) {
            double reach = GoreTuning.POOL_JOIN + other.size / 2.0F;
            if (other.blood == blood && Math.abs(other.center.y - at.y) < 0.02 && other.center.distanceToSqr(at) < reach * reach) pool = other;
        }
        if (pool == null) {
            if (POOLS.size() >= GoreTuning.MAX_POOLS) POOLS.remove(0);
            pool = new Pool(blood, at, hit.getBlockPos());
            pool.look(level);
            POOLS.add(pool);
        }
        pool.volume += volume;
        pool.fed = Blood.now();
    }

    // --- Each tick ---

    static void tick() {
        long now = Blood.now();
        long oldest = now - lifetime();
        while (!SPLATTERS.isEmpty() && (SPLATTERS.peekFirst().born() < oldest || SPLATTERS.size() > GoreTuning.MAX_SPLATTERS)) SPLATTERS.removeFirst();
        while (!RUNS.isEmpty() && RUNS.peekFirst().born() < oldest) RUNS.removeFirst();
        POOLS.removeIf(pool -> pool.fed < oldest);
        for (Pool pool : POOLS) {
            pool.previousSize = pool.size;
            float full = Math.min(GoreTuning.POOL_MAX, GoreTuning.POOL_SCALE * (float) Math.sqrt(pool.volume));
            pool.size += (full - pool.size) * GoreTuning.POOL_SPREAD;
        }
    }

    private static long lifetime() {
        return (GoreTuning.SPLAT_SECONDS + GoreTuning.SPLAT_FADE_SECONDS) * (long) TICKS_PER_SECOND;
    }

    /** Takes away the blood on blocks that are gone; {@code falls} is told of each splatter or pool to fall. */
    static void fallOffGone(ClientLevel level, Consumer<Splatter> falls) {
        for (Iterator<Splatter> it = SPLATTERS.iterator(); it.hasNext(); ) {
            Splatter splatter = it.next();
            if (Blood.holds(level, splatter.on())) continue;
            it.remove();
            falls.accept(splatter);
        }
        RUNS.removeIf(run -> !Blood.holds(level, run.on()) || !Blood.holds(level, run.lowest()));
        for (Iterator<Pool> it = POOLS.iterator(); it.hasNext(); ) {
            Pool pool = it.next();
            pool.look(level);
            if (Blood.holds(level, pool.on)) continue;
            it.remove();
            float size = Math.min(GoreTuning.SPLAT_MAX, pool.size);
            falls.accept(new Splatter(pool.blood, BloodPicture.SPLAT, 0, pool.center, Direction.UP, size, size, 0.0F, pool.fed, pool.on));
        }
    }

    /** How much blood is on blocks that are not there. */
    static int floating(ClientLevel level) {
        int floating = 0;
        for (Splatter splatter : SPLATTERS) if (!Blood.holds(level, splatter.on())) floating++;
        for (Run run : RUNS) if (!Blood.holds(level, run.on()) || !Blood.holds(level, run.lowest())) floating++;
        for (Pool pool : POOLS) if (!Blood.holds(level, pool.on)) floating++;
        return floating;
    }

    // --- Its colour ---

    /** The colour (ARGB) of blood shed at {@code born}: fresh, drying darker and browner, then fading away. */
    static int color(long born, float partialTick) {
        float seconds = (Blood.now() - born + partialTick) / TICKS_PER_SECOND;
        float alpha = Blood.fade(born, partialTick);
        float dry = Mth.clamp((seconds - GoreTuning.WET_SECONDS) / GoreTuning.DRY_SECONDS, 0.0F, 1.0F);
        int red = Math.round(255.0F * Mth.lerp(dry, 1.0F, 0.66F));
        int green = Math.round(255.0F * Mth.lerp(dry, 1.0F, 0.80F));
        int blue = Math.round(255.0F * Mth.lerp(dry, 1.0F, 0.70F));
        return Math.round(alpha * 255.0F) << 24 | red << 16 | green << 8 | blue;
    }
}
