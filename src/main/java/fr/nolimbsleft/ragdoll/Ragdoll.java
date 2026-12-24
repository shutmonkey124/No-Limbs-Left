package fr.nolimbsleft.ragdoll;

import java.util.ArrayList;
import java.util.List;

/**
 * Something limp: boxes ({@link RigidBox}) held together by joints ({@link Joint}), falling, sliding and folding over
 * the blocks of a {@link RagdollWorld}, shoved by whoever walks into it ({@link Pusher}). Moved once a tick
 * ({@link #tick}); drawn between where its boxes were and are ({@link RigidBox#position}, {@link RigidBox#turn}).
 * At rest it sleeps, and costs nothing until the blocks around it change or someone walks into it.
 *
 * <p>Extended position-based dynamics (Müller et al. 2020) in small steps: each step moves the boxes at their
 * speed, puts the joints and contacts right by moving them, and takes the speeds from where they ended up; it
 * cannot blow up. The same start and the same world give the same motion. One thread only.
 *
 * <p>To build one: {@link #box} then {@link RigidBox#place} for each, {@link #join} (or {@link BodyJoints}) from the middle of
 * the body outwards, {@link #keepApart} for the boxes that could pass through each other.
 */
public final class Ragdoll {

    private record Pair(RigidBox one, RigidBox other) {}

    private final double size;
    private final double weight;
    private final List<RigidBox> boxes = new ArrayList<>();
    private final List<Joint> joints = new ArrayList<>();
    private final List<Pair> pairs = new ArrayList<>();

    private List<Solid> solids = new ArrayList<>();
    private List<Solid> before = new ArrayList<>();
    private final List<Hull> hulls = new ArrayList<>();
    private final List<Contact> contacts = new ArrayList<>();
    private int contactCount;
    private final Manifold manifold = new Manifold();

    private boolean asleep;
    private int calm;
    /** How long it has got nowhere, though it may stir. */
    private int trembling;
    /** How long it has been awake, neither pushed nor in the air. */
    private int restless;
    /** Whether one of its boxes is slender: it takes more steps. */
    private boolean slender;
    /** Heavy and shoved along just now: for how many ticks more it is braked. */
    private int hauled;
    private int sleptFor;
    private double impact;
    /** Around it when it fell asleep: where it watches the blocks. */
    private final double[] region = new double[6];

    /** {@code size}: how many times a player's size the body is, for its weight. */
    public Ragdoll(double size) {
        this.size = size;
        this.weight = size * size * size;
    }

    // --- Building it ---

    /**
     * A new box: half its size (blocks), the {@code gap} it keeps from what it touches (it is drawn without), its {@code mass}
     * as a share of a player's body ({@link RagdollTuning}), before the body's size.
     */
    public RigidBox box(double halfX, double halfY, double halfZ, double gap, double mass) {
        RigidBox box = new RigidBox(halfX, halfY, halfZ, gap, mass * weight);
        boxes.add(box);
        slender |= box.slender;
        return box;
    }

    /** Holds two boxes together at a place (world) they are both at now; its limits are still to be said. */
    public Joint join(RigidBox parent, RigidBox child, double x, double y, double z) {
        Joint joint = new Joint(parent, child, x, y, z);
        joints.add(joint);
        return joint;
    }

    /** These two boxes do not go through each other (never two that are joined). */
    public void keepApart(RigidBox one, RigidBox other) {
        pairs.add(new Pair(one, other));
    }

    // --- Its life ---

    /** One tick in {@code world}; {@code pushers}: whoever walks around, near or not. */
    public void tick(RagdollWorld world, List<Pusher> pushers) {
        advance(world, pushers, 1.0);
    }

    /** As {@link #tick}, for a part of a tick only ({@code ticks}, up to 1): it was let go in the middle of one. */
    public void advance(RagdollWorld world, List<Pusher> pushers, double ticks) {
        impact = 0.0;
        if (asleep) {
            if (!isDisturbed(world, pushers)) return;
            wake();
        }
        for (RigidBox box : boxes) box.keep();
        if (!look(world)) return;
        for (Joint joint : joints) joint.startTick();
        double fastest = 0.0;
        for (RigidBox box : boxes) {
            if (hauled > 0 && box.held) box.brake(1.0 - RagdollTuning.HAUL_BRAKE * ticks);
            box.held = false;
            fluid(world, box, ticks);
        }
        if (hauled > 0) hauled--;
        for (Pusher pusher : pushers) push(pusher);
        for (RigidBox box : boxes) {
            box.limitSpeed();
            fastest = Math.max(fastest, box.fastest() / box.thinnest);
        }
        int steps = (int) Math.ceil(Math.max(slender ? RagdollTuning.SLENDER_SUBSTEPS : RagdollTuning.SUBSTEPS, Math.min(RagdollTuning.MAX_SUBSTEPS, fastest / RagdollTuning.STEP_SHARE)) * ticks);
        steps = Math.max(1, steps);
        double dt = ticks / steps;
        // The same stiffness however many steps there are.
        double share = 1.0 - Math.pow(1.0 - RagdollTuning.LIMIT_SHARE, RagdollTuning.SUBSTEPS * dt);
        for (int i = 0; i < steps; i++) step(dt, share);
        rest();
    }

    /** Wakes it: it moves again from the next tick on. */
    public void wake() {
        asleep = false;
        calm = 0;
        trembling = 0;
        restless = 0;
    }

    public boolean isAsleep() {
        return asleep;
    }

    /** The speed of its hardest blow against the world in the last tick (blocks per tick), 0 without any. */
    public double impact() {
        return impact;
    }

    public List<RigidBox> boxes() {
        return boxes;
    }

    public List<Joint> joints() {
        return joints;
    }

    // --- Around it ---

    /** The blocks it may touch this tick; false if they are not known. */
    private boolean look(RagdollWorld world) {
        double margin = 0.1 * size;
        for (int i = 0; i < 3; i++) {
            region[i] = Double.MAX_VALUE;
            region[3 + i] = -Double.MAX_VALUE;
        }
        for (RigidBox box : boxes) {
            for (int i = 0; i < 3; i++) {
                double speed = i == 0 ? box.vx : i == 1 ? box.vy : box.vz;
                double reach = box.hull.reach[i] + margin + Math.min(RagdollTuning.MAX_SPEED, Math.abs(speed)) + Math.min(box.fastest(), box.hull.radius) * 0.5;
                region[i] = Math.min(region[i], box.hull.middle[i] - reach);
                region[3 + i] = Math.max(region[3 + i], box.hull.middle[i] + reach);
            }
        }
        if (!collect(world)) return false;
        hulls.clear();
        for (Solid solid : solids) hulls.add(Hull.of(solid));
        return true;
    }

    private boolean collect(RagdollWorld world) {
        solids.clear();
        if (!world.collect(region[0], region[1], region[2], region[3], region[4], region[5], solids)) return false;
        // Blocks side by side as one: no seams to catch on, and fewer of them.
        for (int i = 0; i < solids.size(); i++) {
            for (int j = i + 1; j < solids.size(); j++) {
                Solid both = solids.get(i).merged(solids.get(j));
                if (both == null) continue;
                solids.set(i, both);
                solids.remove(j);
                j = i;
            }
        }
        return true;
    }

    /** Asleep: whether someone walks into it, or, looking now and then, the blocks around it have changed. */
    private boolean isDisturbed(RagdollWorld world, List<Pusher> pushers) {
        for (Pusher pusher : pushers) {
            if (!pusher.moves() || !pusher.touches(region[0], region[1], region[2], region[3], region[4], region[5])) continue;
            for (RigidBox box : boxes) if (touches(pusher, box)) return true;
        }
        if (++sleptFor % RagdollTuning.WATCH_TICKS != 0) return false;
        List<Solid> known = solids;
        solids = before;
        before = known;
        // Unknown for now: as it was.
        if (!collect(world)) {
            before = solids;
            solids = known;
            return false;
        }
        return !solids.equals(before);
    }

    private static boolean touches(Pusher pusher, RigidBox box) {
        double[] middle = box.hull.middle;
        double[] reach = box.hull.reach;
        return pusher.touches(middle[0] - reach[0], middle[1] - reach[1], middle[2] - reach[2], middle[0] + reach[0], middle[1] + reach[1], middle[2] + reach[2]);
    }

    /** Someone walks into it: what they touch goes the way they do and out of their way, the slower the heavier it all is. */
    private void push(Pusher pusher) {
        if (!pusher.moves()) return;
        double speed = Math.sqrt(pusher.speedX() * pusher.speedX() + pusher.speedZ() * pusher.speedZ());
        double wayX = pusher.speedX() / speed;
        double wayZ = pusher.speedZ() / speed;
        double x = (pusher.minX() + pusher.maxX()) / 2.0;
        double z = (pusher.minZ() + pusher.maxZ()) / 2.0;
        double touched = 0.0;
        double whole = 0.0;
        for (RigidBox box : boxes) {
            whole += 1.0 / box.inverseMass;
            if (isInTheWay(pusher, box, wayX, wayZ)) touched += 1.0 / box.inverseMass;
        }
        if (touched == 0.0) return;
        trembling = 0;
        restless = 0;
        double lightness = 1.0 / (1.0 + whole / RagdollTuning.PUSH_WEIGHT);
        double wanted = Math.min(RagdollTuning.PUSH_MOST, RagdollTuning.PUSH_KICK * speed * speed * speed) * lightness;
        double most = RagdollTuning.PUSH_STRENGTH / touched;
        // Light, it is kicked; heavy, it is shoved along by the legs, what they touch first and the rest after it.
        double haul = Math.max(0.0, Math.min(1.0, (whole - RagdollTuning.HAUL_FROM) / (RagdollTuning.HAUL_WHOLE - RagdollTuning.HAUL_FROM)));
        if (haul > 0.0) {
            double share = Math.min(RagdollTuning.HAUL_MOST, RagdollTuning.HAUL_SHARE * speed / (RagdollTuning.HAUL_WEIGHT + whole));
            wanted += (speed * share - wanted) * haul;
            most += (RagdollTuning.HAUL_STRENGTH / touched - most) * haul;
            hauled = RagdollTuning.HAUL_TICKS;
        }
        for (RigidBox box : boxes) {
            if (!isInTheWay(pusher, box, wayX, wayZ)) continue;
            double offX = box.x - x;
            double offZ = box.z - z;
            double off = Math.max(1.0E-6, Math.sqrt(offX * offX + offZ * offZ));
            double toX = wayX + RagdollTuning.PUSH_ASIDE * offX / off;
            double toZ = wayZ + RagdollTuning.PUSH_ASIDE * offZ / off;
            double length = Math.sqrt(toX * toX + toZ * toZ);
            toX /= length;
            toZ /= length;
            double given = Math.min(most, wanted - box.vx * toX - box.vz * toZ);
            if (given <= 0.0) continue;
            // On the side of it they come from, low down: it rolls over their foot. Something heavy only slides.
            double push = given / box.inverseMass;
            double rolls = 1.0 - haul;
            double reach = Math.min(box.hull.reach[0], box.hull.reach[2]) * rolls;
            box.kick(-toX * reach, -0.3 * box.hull.reach[1] * rolls, -toZ * reach, toX * push, RagdollTuning.PUSH_UP * push * lightness * rolls, toZ * push);
        }
    }

    /**
     * Where the line from {@code (x, y, z)} along the unit vector {@code (wayX, wayY, wayZ)} first meets one of its boxes, each grown
     * by {@code margin}, within {@code reach}; null if it does not.
     */
    public Blow.Aim aim(double x, double y, double z, double wayX, double wayY, double wayZ, double reach, double margin) {
        Blow.Aim nearest = null;
        for (int i = 0; i < boxes.size(); i++) {
            RigidBox box = boxes.get(i);
            double distance = box.meets(x, y, z, wayX, wayY, wayZ, margin);
            if (distance > (nearest == null ? reach : nearest.distance())) continue;
            nearest = new Blow.Aim(i, distance, x + wayX * distance - box.x, y + wayY * distance - box.y, z + wayZ * distance - box.z);
        }
        return nearest;
    }

    /**
     * Someone strikes it: it leaves the way of the blow, off to the side it was not struck on, turning about where it was, the slower
     * the heavier it all is; what lies on the ground skids or flies off rather than into it.
     */
    public void strike(Blow blow) {
        if (!blow.isSound() || blow.box() < 0 || blow.box() >= boxes.size()) return;
        wake();
        hauled = 0;
        RigidBox struck = boxes.get(blow.box());
        double whole = 0.0;
        double x0 = 0.0;
        double z0 = 0.0;
        for (RigidBox box : boxes) {
            double mass = 1.0 / box.inverseMass;
            whole += mass;
            x0 += box.x * mass;
            z0 += box.z * mass;
        }
        // Where it is struck, across the way of the blow, from the middle of it all: from -1, its one end, to 1, its other.
        double flat = Math.sqrt(blow.wayX() * blow.wayX() + blow.wayZ() * blow.wayZ());
        double toX = flat < 1.0E-3 ? 0.0 : blow.wayX() / flat;
        double toZ = flat < 1.0E-3 ? 1.0 : blow.wayZ() / flat;
        double across = 1.0E-6;
        for (RigidBox box : boxes) {
            across = Math.max(across, Math.abs((box.x - x0 / whole) * toZ - (box.z - z0 / whole) * toX) + Math.abs(toZ) * box.hull.reach[0] + Math.abs(toX) * box.hull.reach[2]);
        }
        double at = (struck.x + blow.offX() - x0 / whole) * toZ - (struck.z + blow.offZ() - z0 / whole) * toX;
        double glance = -RagdollTuning.BLOW_GLANCE * Math.max(-1.0, Math.min(1.0, at / across));
        double wayX = toX + glance * toZ;
        double wayZ = toZ - glance * toX;
        double length = Math.max(1.0E-6, Math.sqrt(wayX * wayX + wayZ * wayZ));
        double lightness = 1.0 / (1.0 + whole / RagdollTuning.BLOW_WEIGHT);
        double wayY = Math.max(0.0, blow.wayY()) + RagdollTuning.BLOW_UP * lightness;
        double speed = RagdollTuning.BLOW_SPEED * blow.strength() * lightness;
        double x = wayX / length * speed;
        double y = wayY * speed;
        double z = wayZ / length * speed;
        for (RigidBox box : boxes) box.push(x * RagdollTuning.BLOW_SPREAD, y * RagdollTuning.BLOW_SPREAD, z * RagdollTuning.BLOW_SPREAD);
        double rest = (1.0 - RagdollTuning.BLOW_SPREAD) * whole;
        double most = RagdollTuning.BLOW_JOLT * blow.strength() / struck.inverseMass / Math.max(1.0E-6, speed);
        double given = Math.min(rest, most);
        double lever = RagdollTuning.BLOW_SPIN;
        struck.kick(blow.offX() * lever, blow.offY() * lever, blow.offZ() * lever, x * given, y * given, z * given);
    }

    /** Whether they walk into {@code box}: not behind them already. */
    private static boolean isInTheWay(Pusher pusher, RigidBox box, double wayX, double wayZ) {
        if (!touches(pusher, box)) return false;
        double offX = box.x - (pusher.minX() + pusher.maxX()) / 2.0;
        double offZ = box.z - (pusher.minZ() + pusher.maxZ()) / 2.0;
        return offX * wayX + offZ * wayZ > -0.25 * Math.sqrt(offX * offX + offZ * offZ);
    }

    /** The air or the fluid it is in slows it, and carries part of its weight. */
    private static void fluid(RagdollWorld world, RigidBox box, double ticks) {
        double gravity = RagdollTuning.GRAVITY;
        box.slow(1.0 - RagdollTuning.AIR_DRAG * ticks, 1.0 - RagdollTuning.SPIN_DRAG * ticks);
        box.floats = false;
        double top = world.fluidTop(box.x, box.y - box.hull.reach[1] * 0.9, box.z);
        if (top == top) {
            double under = Math.min(1.0, (top - box.y + box.hull.reach[1]) / (2.0 * box.hull.reach[1]));
            gravity *= 1.0 - RagdollTuning.BUOYANCY * under;
            box.floats = under < 1.0;
            double kept = 1.0 - RagdollTuning.FLUID_DRAG * under * ticks;
            box.slow(kept, kept);
        }
        box.gravity = gravity;
    }

    // --- One step ---

    private void step(double dt, double share) {
        for (RigidBox box : boxes) {
            box.push(0.0, -box.gravity * dt, 0.0);
            box.move(dt);
        }
        for (Joint joint : joints) joint.solve(share, dt);
        for (RigidBox box : boxes) box.refresh();
        contactCount = 0;
        for (Pair pair : pairs) meet(pair);
        for (RigidBox box : boxes) meetWorld(box);
        double recovery = RagdollTuning.RECOVERY * dt;
        for (int i = 0; i < contactCount; i++) contacts.get(i).solve(recovery);
        for (int i = 0; i < contactCount; i++) contacts.get(i).hold();
        // Calm for a while: less and less of what still stirs is let through.
        double stirs = 1.0 - Math.max(0.0, calm - RagdollTuning.CALM_TICKS) / (double) RagdollTuning.SETTLE_TICKS;
        for (RigidBox box : boxes) {
            stopAtWalls(box);
            if (stirs < 1.0) box.holdBack(stirs);
            box.takeSpeed(dt);
            box.refresh();
        }
        for (int i = 0; i < contactCount; i++) {
            Contact contact = contacts.get(i);
            contact.settleSpeed(dt);
            impact = Math.max(impact, contact.impact());
        }
        for (Joint joint : joints) joint.damp(dt);
        for (RigidBox box : boxes) box.limitSpeed();
    }

    private void meet(Pair pair) {
        double share = RagdollTuning.SELF_SHARE;
        if (!pair.one.hull.isNear(pair.other.hull, share) || !manifold.overlap(pair.one.hull, pair.other.hull, share)) return;
        if (manifold.nextAxis() > 0.0) add(pair.one, pair.other, 0.2);
    }

    private void meetWorld(RigidBox box) {
        for (int i = 0; i < hulls.size(); i++) {
            Hull solid = hulls.get(i);
            if (!box.hull.isNear(solid, 1.0) || !manifold.overlap(box.hull, solid, 1.0)) continue;
            double way = manifold.nextAxis();
            // Not out of this block into the one beside it.
            while (way > 0.0 && leadsInside(box.hull, solid, i, way)) way = manifold.nextAxis();
            if (way > 0.0) add(box, null, solids.get(i).friction());
        }
    }

    /** Whether the middle of what {@code box} and {@code solid} share, moved out the way found, is in another solid. */
    private boolean leadsInside(Hull box, Hull solid, int index, double way) {
        double out = way + 0.004;
        double[] at = new double[3];
        for (int c = 0; c < 3; c++) {
            double low = Math.max(box.middle[c] - box.reach[c], solid.middle[c] - solid.half[c]);
            double high = Math.min(box.middle[c] + box.reach[c], solid.middle[c] + solid.half[c]);
            at[c] = (low + high) / 2.0 + out * (c == 0 ? manifold.nx : c == 1 ? manifold.ny : manifold.nz);
        }
        for (int i = 0; i < solids.size(); i++) if (i != index && solids.get(i).contains(at[0], at[1], at[2], 1.0E-7)) return true;
        return false;
    }

    private void add(RigidBox box, RigidBox other, double friction) {
        manifold.take();
        Contact first = null;
        for (int point = 0; point < manifold.count; point++) {
            if (contactCount == contacts.size()) contacts.add(new Contact());
            Contact contact = contacts.get(contactCount++);
            if (point == 0) first = contact;
            contact.set(box, other, friction, manifold, point, first);
        }
    }

    /** Whatever pulls it, the middle of a box never enters a block from outside: it stops at the face it came to. */
    private void stopAtWalls(RigidBox box) {
        double x = box.x - box.stepX;
        double y = box.y - box.stepY;
        double z = box.z - box.stepZ;
        double first = 1.0;
        for (int i = 0; i < solids.size(); i++) {
            Solid solid = solids.get(i);
            double in = 0.0;
            double out = first;
            boolean crossed = false;
            for (int c = 0; c < 3 && in <= out; c++) {
                double from = c == 0 ? box.stepX : c == 1 ? box.stepY : box.stepZ;
                double way = c == 0 ? x : c == 1 ? y : z;
                double low = c == 0 ? solid.minX() : c == 1 ? solid.minY() : solid.minZ();
                double high = c == 0 ? solid.maxX() : c == 1 ? solid.maxY() : solid.maxZ();
                if (Math.abs(way) < 1.0E-12) {
                    if (from <= low || from >= high) out = -1.0;
                    continue;
                }
                double enter = ((way > 0.0 ? low : high) - from) / way;
                double leave = ((way > 0.0 ? high : low) - from) / way;
                if (enter >= 0.0) crossed = true;
                in = Math.max(in, enter);
                out = Math.min(out, leave);
            }
            if (crossed && in < out) first = in;
        }
        if (first >= 1.0) return;
        double length = Math.sqrt(x * x + y * y + z * z);
        double kept = Math.max(0.0, first - 1.0E-4 / length);
        box.x = box.stepX + x * kept;
        box.y = box.stepY + y * kept;
        box.z = box.stepZ + z * kept;
    }

    /** Hardly moving for a while, or trembling where it lies, it settles: what still stirs dies out, then it sleeps. */
    private void rest() {
        double most = 0.0;
        double furthest = 0.0;
        boolean borne = false;
        for (RigidBox box : boxes) {
            furthest = Math.max(furthest, box.strayed());
            most = Math.max(most, box.moved());
            borne |= box.held || box.floats;
        }
        restless = borne ? restless + 1 : 0;
        double reach = Math.min(RagdollTuning.TREMBLE_MOST, RagdollTuning.TREMBLE_REACH + RagdollTuning.TREMBLE_GROWTH * restless);
        trembling = borne && furthest < reach * size ? trembling + 1 : 0;
        if (trembling == 0) for (RigidBox box : boxes) box.mark();
        boolean still = most < RagdollTuning.CALM_SPEED * size || trembling >= RagdollTuning.TREMBLE_TICKS;
        calm = borne && still ? calm + 1 : 0;
        if (calm < RagdollTuning.CALM_TICKS + RagdollTuning.SETTLE_TICKS) return;
        asleep = true;
        sleptFor = 0;
        for (RigidBox box : boxes) {
            box.slow(0.0, 0.0);
            box.keep();
        }
    }
}
