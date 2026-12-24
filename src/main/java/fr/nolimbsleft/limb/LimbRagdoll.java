package fr.nolimbsleft.limb;

import fr.nolimbsleft.ragdoll.Blow;
import fr.nolimbsleft.ragdoll.BodyJoints;
import fr.nolimbsleft.ragdoll.Joint;
import fr.nolimbsleft.ragdoll.Pusher;
import fr.nolimbsleft.ragdoll.Ragdoll;
import fr.nolimbsleft.ragdoll.RagdollTuning;
import fr.nolimbsleft.ragdoll.RagdollWorld;
import fr.nolimbsleft.ragdoll.RigidBox;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.List;

/**
 * The {@link Ragdoll} of a torn-off limb or head ({@link SeveredLimb}), the same on the server and the clients: an arm or a leg is two
 * boxes and its elbow or knee, a head (and a stick) one. Put anywhere in any motion with a {@link LimbState}, and read back as one.
 * Nothing of the game here, so that it can be checked without it ({@code tools/ragdoll}).
 */
public final class LimbRagdoll {

    /** Boxes of a player's limbs and head (cubic pixels), whose masses are known. */
    private static final double LIMB_VOLUME = 4.0 * 4.0 * 12.0;
    private static final double HEAD_VOLUME = 8.0 * 8.0 * 8.0;

    private final Limb limb;
    private final Ragdoll ragdoll;
    private final RigidBox upper;
    /** Null for what does not bend; its joint is made once the boxes are placed. */
    private final RigidBox lower;
    private Joint joint;
    private final boolean hasSpine;
    /** Half its width and depth, how far it reaches up and down from its place, and the gap it keeps around it (blocks). */
    private final double half;
    private final double halfDepth;
    private final double up;
    private final double down;
    private final double gap;

    /**
     * {@code bends}: it has an elbow or a knee that gives; {@code hasSpine}: a head with its spine hanging from it; {@code bigHead}: a baby's;
     * {@code scale}: {@link BodyFrame}'s.
     */
    public LimbRagdoll(Limb limb, LimbBuild build, boolean bends, boolean hasSpine, boolean bigHead, double scale) {
        this.limb = limb;
        this.hasSpine = hasSpine;
        this.ragdoll = new Ragdoll(scale);
        double pixel = Limb.PIXEL * scale;
        if (limb.isHead()) {
            double grown = bigHead ? LimbTuning.BABY_HEAD : 1.0;
            half = build.headWidth() / 2.0 * grown * pixel;
            halfDepth = build.headDepth() / 2.0 * grown * pixel;
            up = down = build.headHeight() / 2.0 * grown * pixel;
            gap = LimbTuning.HEAD_GAP * pixel;
            upper = ragdoll.box(half, up, halfDepth, gap, RagdollTuning.HEAD_MASS * grown * grown * grown * build.headWidth() * build.headDepth()
                    * build.headHeight() * build.density() / HEAD_VOLUME);
            lower = null;
            return;
        }
        LimbBuild.Box size = build.box(limb);
        half = size.width() / 2.0 * pixel;
        halfDepth = size.depth() / 2.0 * pixel;
        gap = LimbTuning.LIMB_GAP * pixel;
        double whole = limb.isArm() ? RagdollTuning.UPPER_ARM_MASS + RagdollTuning.FOREARM_MASS : RagdollTuning.THIGH_MASS + RagdollTuning.SHIN_MASS;
        double massPerPixel = whole * size.width() * size.depth() * build.density() / LIMB_VOLUME;
        double above = build.jointY(limb) - build.tearY(limb);
        double below = build.endY(limb) - build.jointY(limb);
        if (bends) {
            up = above * pixel;
            down = below * pixel;
            upper = ragdoll.box(half, up / 2.0, halfDepth, gap, massPerPixel * above);
            lower = ragdoll.box(half, down / 2.0, halfDepth, gap, massPerPixel * below);
        } else {
            up = down = (above + below) / 2.0 * pixel;
            upper = ragdoll.box(half, up, halfDepth, gap, massPerPixel * (above + below));
            lower = null;
        }
    }

    // --- Where it is ---

    /** Puts it there, moving so; it is drawn there at once. */
    public void set(LimbState state) {
        Quaterniond turn = state.turn();
        if (lower == null) {
            put(upper, state, new Vector3d(), turn, state.spin());
        } else {
            Quaterniond bent = new Quaterniond(turn).rotateX(state.bend());
            Vector3d lowerSpin = turn.transform(new Vector3d(state.bendSpeed(), 0.0, 0.0)).add(state.spin());
            put(upper, state, turn.transform(new Vector3d(0.0, up / 2.0, 0.0)), turn, state.spin());
            put(lower, state, bent.transform(new Vector3d(0.0, -down / 2.0, 0.0)), bent, lowerSpin);
            if (joint == null) {
                Vector3d at = state.place();
                joint = limb.isArm() ? BodyJoints.elbow(ragdoll, upper, lower, at.x, at.y, at.z) : BodyJoints.knee(ragdoll, upper, lower, at.x, at.y, at.z);
            }
        }
        ragdoll.wake();
    }

    private static void put(RigidBox box, LimbState state, Vector3d from, Quaterniond turn, Vector3d spin) {
        Vector3d speed = spin.cross(from, new Vector3d()).add(state.speed());
        box.place(state.place().x + from.x, state.place().y + from.y, state.place().z + from.z, turn);
        box.push(speed.x, speed.y, speed.z);
        box.spin(spin.x, spin.y, spin.z);
    }

    public LimbState state() {
        Quaterniond turn = new Quaterniond(upper.turn(1.0, new Quaternionf()));
        Vector3d spin = upper.spin(new Vector3d());
        double bendSpeed = 0.0;
        if (lower != null) bendSpeed = lower.spin(new Vector3d()).sub(spin).dot(turn.transform(new Vector3d(1.0, 0.0, 0.0)));
        return new LimbState(place(1.0, new Vector3d()), turn, bend(1.0), speed(), spin, bendSpeed, ragdoll.isAsleep());
    }

    /** Its elbow or knee, or its middle, {@code partial} of the way through the last tick (world). */
    public Vector3d place(double partial, Vector3d into) {
        upper.position(partial, into);
        if (lower == null) return into;
        return into.sub(upper.turn(partial, new Quaternionf()).transform(new Vector3d(0.0, up / 2.0, 0.0)));
    }

    public Quaternionf turn(double partial, Quaternionf into) {
        return upper.turn(partial, into);
    }

    /** As {@link LimbState#bend}. */
    public float bend(double partial) {
        if (lower == null) return 0.0F;
        Quaternionf bent = upper.turn(partial, new Quaternionf()).conjugate().mul(lower.turn(partial, new Quaternionf()));
        return (float) Math.IEEEremainder(2.0 * Math.atan2(bent.x, bent.w), 2.0 * Math.PI);
    }

    /** How fast its place goes (blocks per tick). */
    public Vector3d speed() {
        Vector3d speed = upper.speed(new Vector3d());
        if (lower == null) return speed;
        Vector3d toJoint = upper.turn(1.0, new Quaternionf()).transform(new Vector3d(0.0, -up / 2.0, 0.0));
        return speed.add(upper.spin(new Vector3d()).cross(toJoint));
    }

    /** Half its thickness (blocks). */
    public double halfThickness() {
        return half;
    }

    /** No part of it is further from its place than this (blocks). */
    public double reach() {
        return Math.max(up, down) + 2.0 * (Math.max(half, halfDepth) + gap);
    }

    /** How far below its place its lowest corner is (blocks), turned and bent so, with the gap it keeps. */
    public double depth(Quaternionf turn, float bend) {
        return depth(turn, bend, half + gap, halfDepth + gap, up + gap, down + gap, lower != null);
    }

    /** The same for any piece: half its width and depth, how far it reaches {@code up} and {@code down} from its place. */
    public static double depth(Quaternionf turn, float bend, double halfX, double halfZ, double up, double down, boolean bends) {
        double upperDepth = corners(turn, halfX, halfZ, up, bends ? 0.0 : down);
        return bends ? Math.max(upperDepth, corners(new Quaternionf(turn).rotateX(bend), halfX, halfZ, 0.0, down)) : upperDepth;
    }

    private static double corners(Quaternionf turn, double halfX, double halfZ, double up, double down) {
        // The world's height of each of its axes.
        double x = 2.0 * (turn.x * turn.y + turn.w * turn.z);
        double y = 1.0 - 2.0 * (turn.x * turn.x + turn.z * turn.z);
        double z = 2.0 * (turn.y * turn.z - turn.w * turn.x);
        return Math.abs(x) * halfX + Math.abs(z) * halfZ + Math.max(-y * up, y * down);
    }

    /** Whether something under it holds it up. */
    public boolean isHeld() {
        return ragdoll.isAsleep() || upper.isHeld() || lower != null && lower.isHeld();
    }

    public boolean isAsleep() {
        return ragdoll.isAsleep();
    }

    /** As {@link Ragdoll#impact}. */
    public double impact() {
        return ragdoll.impact();
    }

    // --- Its life ---

    /** Where a line meets it: as {@link Ragdoll#aim}. */
    public Blow.Aim aim(double x, double y, double z, double wayX, double wayY, double wayZ, double reach, double margin) {
        return ragdoll.aim(x, y, z, wayX, wayY, wayZ, reach, margin);
    }

    /** One tick, nobody striking it; whether one of {@code pushers} walked into it. */
    public boolean tick(RagdollWorld world, List<Pusher> pushers) {
        return tick(world, pushers, List.of());
    }

    /** One tick, {@code blows} struck on it just before; whether one of {@code pushers} walked into it, or it was struck. */
    public boolean tick(RagdollWorld world, List<Pusher> pushers, List<Blow> blows) {
        for (Blow blow : blows) ragdoll.strike(blow);
        boolean pushed = !blows.isEmpty() | isWalkedInto(pushers);
        if (hasSpine && !ragdoll.isAsleep() && upper.isHeld()) tip();
        ragdoll.tick(world, pushers);
        return pushed;
    }

    /** Something else pushes it: a stream, a blast (blocks per tick). */
    public void push(double x, double y, double z) {
        for (RigidBox box : ragdoll.boxes()) box.push(x, y, z);
        ragdoll.wake();
    }

    /** A head does not stand on its neck nor on its crown, its spine under it or up in the air: the spine's weight tips it onto a side. */
    private void tip() {
        Quaternionf turn = upper.turn(1.0, new Quaternionf());
        Vector3d neck = turn.transform(new Vector3d(0.0, -1.0, 0.0));
        if (Math.abs(neck.y) < LimbTuning.TIP_UPRIGHT) return;
        // The way it leans already, or onto the side of the spine: the back.
        Vector3d way = new Vector3d(neck.x, 0.0, neck.z);
        if (way.lengthSquared() < 0.0025) turn.transform(way.set(0.0, 0.0, 1.0)).mul(1.0, 0.0, 1.0);
        way.normalize();
        Vector3d axis = new Vector3d(0.0, Math.signum(neck.y), 0.0).cross(way);
        // A cube's weight on its edge, as the spin it takes off it in a tick.
        double pull = LimbTuning.TIP * RagdollTuning.GRAVITY * 1.5 / halfThickness();
        upper.spin(axis.x * pull, 0.0, axis.z * pull);
    }

    private boolean isWalkedInto(List<Pusher> pushers) {
        for (Pusher pusher : pushers) {
            if (pusher.speedX() * pusher.speedX() + pusher.speedZ() * pusher.speedZ() < LimbTuning.KICK_SPEED * LimbTuning.KICK_SPEED) continue;
            if (touches(pusher, upper, lower == null ? up : up / 2.0) || lower != null && touches(pusher, lower, down / 2.0)) return true;
        }
        return false;
    }

    private boolean touches(Pusher pusher, RigidBox box, double halfY) {
        Vector3d middle = box.position(1.0, new Vector3d());
        Quaternionf turn = box.turn(1.0, new Quaternionf());
        Vector3d reach = turn.transform(new Vector3d(half + gap, 0.0, 0.0)).absolute()
                .add(turn.transform(new Vector3d(0.0, halfY + gap, 0.0)).absolute())
                .add(turn.transform(new Vector3d(0.0, 0.0, halfDepth + gap)).absolute());
        return pusher.maxX() > middle.x - reach.x && pusher.minX() < middle.x + reach.x && pusher.maxY() > middle.y - reach.y
                && pusher.minY() < middle.y + reach.y && pusher.maxZ() > middle.z - reach.z && pusher.minZ() < middle.z + reach.z;
    }
}
