package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The spine of a torn-off head, simulated on this client: a chain of {@link LimbTuning#SPINE_VERTEBRAE}
 * links, one per vertebra, hung from the skull (node 0, where the head says) and swinging under its own
 * weight (positions kept from one tick to the next, Verlet, the links solved as constraints). Each link
 * keeps its length; each vertebra turns at most {@link SpineTuning#MAX_BEND} from the next and springs a
 * little back towards straight, the first leaving the skull along the neck, so it bends and sways but
 * never folds or goes limp like a rope. It lies on what it falls on.
 *
 * <p>While it comes out of the body ({@link Channel}: the hole in the neck and the spine's way down the
 * torso), only the part already out moves freely: how much is out follows how far the skull is from
 * the hole, never going back, and the vertebrae still inside slide along their way, one after another
 * through the hole. Ticked by {@link Decapitations}; drawn between two ticks ({@link #drawn}), the first
 * links following the skull of the frame itself, so that the spine never lags behind the head.
 */
final class Spine {

    /** The spine's way through the body, in the world: {@code depth} model pixels in from the hole. */
    interface Channel {
        Vec3 at(float depth);
    }

    static final int NODES = LimbTuning.SPINE_VERTEBRAE + 1;
    /** Back-and-forth passes tying the free part of a spine coming out to the part still in the body. */
    private static final int FIT_PASSES = 10;
    private static final float LENGTH = LimbTuning.SPINE_VERTEBRAE * LimbTuning.SPINE_PITCH;
    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);

    private final float scale;
    /** Each node now and a tick before (the chain's speed), and where it was drawn from at the last tick. */
    private final Vec3[] position = new Vec3[NODES];
    private final Vec3[] last = new Vec3[NODES];
    private final Vec3[] previous = new Vec3[NODES];
    private Vec3 root;
    private Vec3 previousRoot;
    /** The way the neck points out of the head (world, unit): the first vertebra leaves the skull that way. */
    private Vec3 neck;
    /** How much of it is out of the body (model pixels along it), now and a tick before. */
    private float out;
    private float previousOut;
    private boolean free;

    /**
     * A spine hanging from {@code root}: still in the body along {@code channel} (all of it, but what the
     * skull has already pulled out), or, with no channel, out already and laid along {@code laid}
     * (nodes 1 on, null: straight down). The skull was at {@code previousRoot} a tick before: the frames
     * until the next tick draw the spine moving with it.
     */
    Spine(Level level, Vec3 root, Vec3 previousRoot, Vec3 neck, float scale, @Nullable Channel channel, @Nullable Vec3[] laid) {
        this.scale = scale;
        this.root = root;
        this.previousRoot = previousRoot;
        this.neck = neck;
        free = channel == null;
        out = channel == null ? 0.0F : pulledOut(root, channel);
        position[0] = root;
        for (int i = 1; i < NODES; i++) {
            if (channel != null) position[i] = comingOut(i, root, out, channel);
            else position[i] = laid != null ? laid[i - 1] : root.add(DOWN.scale(blocks(i * LimbTuning.SPINE_PITCH)));
        }
        // Hung from the skull as it is now, at rest: a spine laid along a body the head has already left
        // would otherwise start with the whole pull as speed, and fly past the head.
        solve(level, channel);
        Vec3 moved = previousRoot.subtract(root);
        // Coming out of a body, it was a tick before as far out as the skull was then: moved with the
        // skull instead, the part already out would start inside the body, folded past what is still in.
        previousOut = channel == null ? 0.0F : Math.min(out, pulledOut(previousRoot, channel));
        for (int i = 0; i < NODES; i++) {
            last[i] = position[i];
            previous[i] = channel == null ? position[i].add(moved) : i == 0 ? previousRoot : comingOut(i, previousRoot, previousOut, channel);
        }
    }

    /** How much of a spine still coming out of the body the skull at {@code skull} has pulled out (model pixels). */
    private float pulledOut(Vec3 skull, Channel channel) {
        return Math.min(LENGTH, pixels(skull.distanceTo(channel.at(0.0F))) / SpineTuning.SLACK);
    }

    /** Node {@code i} of a spine pulled {@code outPixels} out by the skull at {@code skull}: on the straight from it to the hole, or still in the body. */
    private Vec3 comingOut(int i, Vec3 skull, float outPixels, Channel channel) {
        float along = i * LimbTuning.SPINE_PITCH;
        if (along > outPixels) return channel.at(along - outPixels);
        return skull.lerp(channel.at(0.0F), along / Math.max(outPixels, 1.0E-3F));
    }

    /** Whether all of it is out of the body. */
    boolean isOut() {
        return free;
    }

    /** How many vertebrae are out of the body. */
    int vertebraeOut() {
        return free ? LimbTuning.SPINE_VERTEBRAE : (int) (out / LimbTuning.SPINE_PITCH);
    }

    /** The furthest a node moved in the last tick (blocks). */
    double motion() {
        double most = 0.0;
        for (int i = 0; i < NODES; i++) most = Math.max(most, position[i].distanceTo(previous[i]));
        return most;
    }

    /** The node at the bottom, now (world). */
    Vec3 end() {
        return position[NODES - 1];
    }

    /**
     * One tick: the skull at {@code skull}, its neck pointing {@code neck} (world, unit), the body's way if
     * the spine is still in it (null once it is out, or with no body).
     */
    void tick(Level level, Vec3 skull, Vec3 neck, @Nullable Channel channel) {
        System.arraycopy(position, 0, previous, 0, NODES);
        previousRoot = root;
        previousOut = out;
        root = skull;
        this.neck = neck;
        if (channel == null) {
            free = true;
        } else if (!free) {
            out = Math.max(out, Math.min(LENGTH, pixels(skull.distanceTo(channel.at(0.0F))) / SpineTuning.SLACK));
            free = out >= LENGTH - 1.0E-3F;
            if (free) whip(skull.subtract(channel.at(0.0F)));
        }
        Vec3 gravity = new Vec3(0.0, -SpineTuning.GRAVITY, 0.0);
        for (int i = 1; i < NODES; i++) {
            if (isInside(i)) continue;
            Vec3 speed = position[i].subtract(last[i]).scale(SpineTuning.DAMPING);
            last[i] = position[i];
            position[i] = position[i].add(speed).add(gravity);
        }
        solve(level, channel);
        for (int i = 1; i < NODES; i++) if (!isInside(i)) rub(level, i);
        // Never faster than a thrown head: a vertebra caught by a block or a hard pull does not shoot off.
        for (int i = 1; i < NODES; i++) {
            Vec3 speed = position[i].subtract(last[i]);
            if (speed.lengthSqr() > SpineTuning.MAX_SPEED * SpineTuning.MAX_SPEED) {
                last[i] = position[i].subtract(speed.normalize().scale(SpineTuning.MAX_SPEED));
            }
        }
    }

    /** The last of it tears free of the body, pulled along {@code pull}: the tail whips up after it and aside. */
    private void whip(Vec3 pull) {
        // Across the pull's own lean (towards the grabber): to the body's side.
        Vec3 aside = new Vec3(-pull.z, 0.0, pull.x).normalize();
        Vec3 kick = pull.normalize().scale(SpineTuning.WHIP_UP).add(aside.scale(SpineTuning.WHIP_ASIDE)).scale(scale);
        for (int i = 1; i < NODES; i++) {
            double share = (double) i / (NODES - 1);
            last[i] = position[i].subtract(kick.scale(share * share));
        }
    }

    /** The links back to their lengths and bends, what is in the body on its way, what is out on top of blocks. */
    private void solve(Level level, @Nullable Channel channel) {
        double link = blocks(LimbTuning.SPINE_PITCH);
        if (free) {
            position[0] = root;
            bendFromSkull(level, link);
            return;
        }
        for (int pass = 0; pass < SpineTuning.ITERATIONS; pass++) {
            position[0] = root;
            for (int i = 1; i < NODES; i++) {
                if (isInside(i)) position[i] = last[i] = channel.at(i * LimbTuning.SPINE_PITCH - out);
            }
            for (int i = 1; i < NODES; i++) keepLength(i, link);
            // The first link out of the skull along the neck, as if the skull were one more vertebra.
            float stiffness = pass == 0 ? SpineTuning.STIFFNESS : 0.0F;
            spread(root.subtract(neck.scale(link)), 1, link, true, stiffness);
            for (int i = 1; i < NODES - 1; i++) spread(position[i - 1], i + 1, link, i == 1 || isInside(i - 1), stiffness);
            for (int i = 1; i < NODES; i++) if (!isInside(i)) collide(level, i);
        }
        fit(position, link, out);
    }

    /**
     * A spine out of the body, held to its bends exactly: from the skull down, each link its length, turned
     * {@link SpineTuning#STIFFNESS} of the way back towards the one above (the first towards the neck) and
     * at most {@link SpineTuning#MAX_BEND} from it. A link that would go into what lies below keeps its
     * heading and rises onto it instead (the ground bends it more than its own stiffness would). Solved
     * once, from the skull, rather than by passes over the links: those only lean them towards their
     * bends, and a spine lying on the ground then coils up like a rope and creeps round forever.
     */
    private void bendFromSkull(Level level, double link) {
        double rest = blocks(SpineTuning.REST_HEIGHT);
        Vec3 above = neck;
        for (int i = 1; i < NODES; i++) {
            Vec3 from = position[i - 1];
            Vec3 d = position[i].subtract(from);
            Vec3 way = d.lengthSqr() < 1.0E-12 ? above : d.normalize();
            Vec3 straighter = way.add(above.subtract(way).scale(SpineTuning.STIFFNESS));
            if (straighter.lengthSqr() > 1.0E-12) way = straighter.normalize();
            double cos = Mth.clamp(way.dot(above), -1.0, 1.0);
            if (Math.acos(cos) > SpineTuning.MAX_BEND) {
                Vec3 side = way.subtract(above.scale(cos));
                if (side.lengthSqr() < 1.0E-12) side = above.cross(Math.abs(above.y) < 0.9 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0));
                way = above.scale(Math.cos(SpineTuning.MAX_BEND)).add(side.normalize().scale(Math.sin(SpineTuning.MAX_BEND)));
            }
            Vec3 before = previous[i] == null ? null : previous[i].subtract(previous[i - 1]);
            if (before != null && before.lengthSqr() > 1.0E-12) way = turned(before.normalize(), way, SpineTuning.MAX_TURN);
            way = alongWalls(level, from, way, link);
            Vec3 at = from.add(way.scale(link));
            double top = ground(level, at, 0.0);
            if (!Double.isNaN(top) && at.y < top + rest) {
                double rise = Mth.clamp(top + rest - from.y, -link, link);
                double flat = Math.sqrt(link * link - rise * rise);
                // Coming down on end, it falls the way it leant already: which way it points now may flip from tick to tick.
                Vec3 heading = new Vec3(way.x, 0.0, way.z);
                if (before != null) heading = heading.add(new Vec3(before.x, 0.0, before.z).scale(1.0 / link));
                if (heading.lengthSqr() < 1.0E-12) heading = new Vec3(above.x, 0.0, above.z);
                heading = heading.lengthSqr() < 1.0E-12 ? new Vec3(1.0, 0.0, 0.0) : heading.normalize();
                way = heading.scale(flat / link).add(0.0, rise / link, 0.0);
                at = from.add(way.scale(link));
            }
            position[i] = at;
            above = way;
        }
    }

    /** {@code way}, or along the wall a link from {@code from} would go into that way: too high to rise onto. */
    private static Vec3 alongWalls(Level level, Vec3 from, Vec3 way, double link) {
        Vec3 at = from.add(way.scale(link));
        BlockPos pos = BlockPos.containing(at);
        for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
            AABB placed = box.move(pos);
            if (!placed.contains(at) || placed.maxY <= from.y + link) continue;
            boolean acrossX = from.x <= placed.minX || from.x >= placed.maxX;
            if (!acrossX && from.z > placed.minZ && from.z < placed.maxZ) continue;
            Vec3 along = acrossX ? new Vec3(0.0, way.y, way.z) : new Vec3(way.x, way.y, 0.0);
            // Straight into it: to one side.
            if (along.horizontalDistanceSqr() < 0.01) along = along.add(acrossX ? new Vec3(0.0, 0.0, 0.3) : new Vec3(0.3, 0.0, 0.0));
            return along.normalize();
        }
        return way;
    }

    /** The way from {@code from} to {@code to} (units), turned at most {@code most} radians. */
    private static Vec3 turned(Vec3 from, Vec3 to, double most) {
        double cos = Mth.clamp(from.dot(to), -1.0, 1.0);
        if (Math.acos(cos) <= most) return to;
        Vec3 side = to.subtract(from.scale(cos));
        if (side.lengthSqr() < 1.0E-12) return from;
        return from.scale(Math.cos(most)).add(side.normalize().scale(Math.sin(most)));
    }

    /**
     * The passes leave a fast-pulled chain stretched: the free links back to their lengths, keeping their
     * directions (the chain follows the head as a pulled rope does, without levering), from the skull to
     * the first vertebra still in the body, both held (back and forth from each end, then from the skull).
     */
    private void fit(Vec3[] nodes, double link, float outPixels) {
        // At least the first vertebra, even before it is all out: the link from the skull to it takes up the slack.
        int lastFree = NODES - 1;
        while (lastFree > 1 && !free && lastFree * LimbTuning.SPINE_PITCH > outPixels) lastFree--;
        if (lastFree < NODES - 1) {
            for (int pass = 0; pass < FIT_PASSES; pass++) {
                for (int i = lastFree; i >= 1; i--) nodes[i] = towards(nodes[i + 1], nodes[i], link);
                for (int i = 1; i <= lastFree; i++) nodes[i] = towards(nodes[i - 1], nodes[i], link);
            }
            return;
        }
        for (int i = 1; i < NODES; i++) nodes[i] = towards(nodes[i - 1], nodes[i], link);
    }

    /** {@code node}, a link's length from {@code from}, the way it is from it. */
    private static Vec3 towards(Vec3 from, Vec3 node, double link) {
        Vec3 d = node.subtract(from);
        return d.lengthSqr() < 1.0E-12 ? node : from.add(d.normalize().scale(link));
    }

    /** Whether node {@code i} is still in the body. */
    private boolean isInside(int i) {
        return !free && i * LimbTuning.SPINE_PITCH > out;
    }

    /** Node {@code i} back at a link's length from the one above it (moving only what is free to move). */
    private void keepLength(int i, double link) {
        Vec3 above = position[i - 1];
        Vec3 d = position[i].subtract(above);
        double length = d.length();
        if (length < 1.0E-9) return;
        Vec3 error = d.scale(1.0 - link / length);
        boolean aboveFixed = i == 1 || isInside(i - 1);
        boolean selfFixed = isInside(i);
        if (selfFixed && aboveFixed) return;
        if (aboveFixed) position[i] = position[i].subtract(error);
        else if (selfFixed) position[i - 1] = position[i - 1].add(error);
        else {
            position[i] = position[i].subtract(error.scale(0.5));
            position[i - 1] = position[i - 1].add(error.scale(0.5));
        }
    }

    /**
     * Nodes {@code above} and {@code i}, two links apart, kept far enough apart that the vertebra between
     * them turns at most {@link SpineTuning#MAX_BEND}, and pushed a little further apart, towards straight,
     * by {@code stiffness} of the way (once a tick: more, and it would stand stiff against its weight). Both
     * move by half, but one that is fixed (the skull, or still in the body).
     */
    private void spread(Vec3 above, int i, double link, boolean aboveFixed, float stiffness) {
        if (isInside(i)) return;
        Vec3 d = position[i].subtract(above);
        double distance = d.length();
        if (distance < 1.0E-9) return;
        double straight = 2.0 * link;
        double least = straight * Math.cos(SpineTuning.MAX_BEND / 2.0);
        double target = Math.max(least, distance + (straight - distance) * stiffness);
        Vec3 push = d.scale((target - distance) / distance);
        if (aboveFixed) {
            position[i] = position[i].add(push);
        } else {
            position[i] = position[i].add(push.scale(0.5));
            position[i - 2] = position[i - 2].subtract(push.scale(0.5));
        }
    }

    /** A free node out of a block it went into: on top of it. */
    private void collide(Level level, int i) {
        double top = ground(level, position[i], 0.0);
        if (Double.isNaN(top)) return;
        Vec3 p = position[i];
        position[i] = new Vec3(p.x, top + blocks(SpineTuning.REST_HEIGHT), p.z);
        last[i] = new Vec3(last[i].x, position[i].y, last[i].z);
    }

    /**
     * A free node lying on something, once the tick is solved: friction on all it moved this tick, the
     * links' pulls included (counted only as speed, they would keep a chain the neck and the ground hold
     * differently creeping round forever). Moved less than {@link SpineTuning#STATIC_SLIP}, it stays put;
     * more, it slides, slowed.
     */
    private void rub(Level level, int i) {
        Vec3 p = position[i];
        double top = ground(level, p, blocks(SpineTuning.CONTACT_MARGIN));
        if (Double.isNaN(top)) return;
        double y = Math.max(p.y, top + blocks(SpineTuning.REST_HEIGHT));
        double slideX = p.x - previous[i].x;
        double slideZ = p.z - previous[i].z;
        if (slideX * slideX + slideZ * slideZ < SpineTuning.STATIC_SLIP * SpineTuning.STATIC_SLIP) {
            position[i] = last[i] = new Vec3(previous[i].x, y, previous[i].z);
            return;
        }
        position[i] = new Vec3(p.x, y, p.z);
        last[i] = new Vec3(p.x - slideX * SpineTuning.GROUND_FRICTION, y, p.z - slideZ * SpineTuning.GROUND_FRICTION);
    }

    /**
     * The top of what {@code p} lies on or is in (world y), counting it as lying when no more than its rest
     * height and {@code margin} above it; NaN over nothing.
     */
    private double ground(Level level, Vec3 p, double margin) {
        double rest = blocks(SpineTuning.REST_HEIGHT);
        double top = Double.NaN;
        BlockPos at = BlockPos.containing(p);
        for (BlockPos pos : new BlockPos[] {at, BlockPos.containing(p.x, p.y - rest - margin, p.z)}) {
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            for (AABB box : shape.toAabbs()) {
                AABB placed = box.move(pos);
                if (p.x < placed.minX || p.x > placed.maxX || p.z < placed.minZ || p.z > placed.maxZ) continue;
                if (p.y < placed.minY || p.y > placed.maxY + rest + margin) continue;
                if (Double.isNaN(top) || placed.maxY > top) top = placed.maxY;
            }
            if (pos.equals(at) && !Double.isNaN(top)) break;
        }
        return top;
    }

    /**
     * The nodes as a frame draws them, at {@code partialTick}: the skull at {@code skull} (the frame's own),
     * those still in the body along {@code channel}, the others between their last two ticks, the first
     * of them moved with the skull, less and less down the spine, each a link's length from the one above.
     */
    Vec3[] drawn(float partialTick, Vec3 skull, @Nullable Channel channel) {
        Vec3[] nodes = new Vec3[NODES];
        Vec3 follow = skull.subtract(previousRoot.lerp(root, partialTick));
        float outNow = Mth.lerp(partialTick, previousOut, out);
        // As far out as this frame's skull has pulled it, should it be ahead of the tick.
        if (!free && channel != null) outNow = Math.min(LENGTH, Math.max(outNow, pixels(skull.distanceTo(channel.at(0.0F))) / SpineTuning.SLACK));
        nodes[0] = skull;
        for (int i = 1; i < NODES; i++) {
            float along = i * LimbTuning.SPINE_PITCH;
            if (!free && channel != null && along > outNow) {
                nodes[i] = channel.at(along - outNow);
                continue;
            }
            float share = Math.max(0.0F, 1.0F - (float) (i - 1) / SpineTuning.ROOT_FOLLOW);
            nodes[i] = previous[i].lerp(position[i], partialTick).add(follow.scale(share));
        }
        // Each link its own length, turned as between the two ticks (a link turning fast would shrink).
        fit(nodes, blocks(LimbTuning.SPINE_PITCH), outNow);
        return nodes;
    }

    /**
     * Each vertebra's turn for drawing, from the nodes a frame draws ({@link #drawn}): its y along its link
     * (towards the pelvis), its z towards the back, carried down the spine from the skull's back
     * {@code back} without twisting (each turned only as much as its link turns from the one above).
     */
    static Quaternionf[] turns(Vec3[] nodes, Vector3fc back) {
        Quaternionf[] turns = new Quaternionf[nodes.length - 1];
        Vector3f carried = new Vector3f(back);
        Vector3f previousAxis = null;
        for (int i = 0; i < nodes.length - 1; i++) {
            Vec3 d = nodes[i + 1].subtract(nodes[i]);
            Vector3f axis = d.lengthSqr() < 1.0E-12 ? new Vector3f(0.0F, -1.0F, 0.0F) : new Vector3f((float) d.x, (float) d.y, (float) d.z).normalize();
            if (previousAxis != null) new Quaternionf().rotationTo(previousAxis, axis).transform(carried);
            // Square to the link, then the third axis from the two.
            carried.sub(new Vector3f(axis).mul(carried.dot(axis)));
            if (carried.lengthSquared() < 1.0E-8F) carried.set(Math.abs(axis.x) < 0.9F ? 1.0F : 0.0F, Math.abs(axis.x) < 0.9F ? 0.0F : 1.0F, 0.0F);
            carried.normalize();
            Vector3f x = new Vector3f(axis).cross(carried);
            turns[i] = new Quaternionf().setFromNormalized(new Matrix3f(x, axis, carried));
            previousAxis = axis;
        }
        return turns;
    }

    private double blocks(float pixels) {
        return pixels * Limb.PIXEL * scale;
    }

    private float pixels(double blocks) {
        return (float) (blocks / (Limb.PIXEL * scale));
    }
}
