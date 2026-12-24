package fr.nolimbsleft.ragdoll;

import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * A rigid box of a {@link Ragdoll}: its middle, its turn, how it moves. In its own space, at rest, its axes are the
 * body's: +x to the body's right, +y up, +z to its back. Speeds are per tick.
 */
public final class RigidBox {

    final double inverseMass;
    private final double inverseInertiaX;
    private final double inverseInertiaY;
    private final double inverseInertiaZ;
    /** What it touches the world with, and its other boxes. */
    final Hull hull;
    final double thinnest;
    /** Much longer than thick ({@link RagdollTuning#SLENDER}). */
    final boolean slender;

    double x;
    double y;
    double z;
    double qx;
    double qy;
    double qz;
    double qw = 1.0;
    double vx;
    double vy;
    double vz;
    double wx;
    double wy;
    double wz;

    /** Where it was when the current step started. */
    double stepX;
    double stepY;
    double stepZ;
    double stepQx;
    double stepQy;
    double stepQz;
    double stepQw = 1.0;
    /** Where it was when the last tick started: drawing goes from there to where it is. */
    private double fromX;
    private double fromY;
    private double fromZ;
    private double fromQx;
    private double fromQy;
    private double fromQz;
    private double fromQw = 1.0;
    /** Its middle, then its axes, when it was last seen getting anywhere. */
    private final double[] mark = new double[12];

    /** Its inverse inertia, turned as it is (symmetric). */
    private double ixx;
    private double iyy;
    private double izz;
    private double ixy;
    private double ixz;
    private double iyz;

    boolean held;
    /** Whether it is at the surface of a fluid, this tick. */
    boolean floats;
    /** What pulls it down, this tick (blocks per tick, per tick). */
    double gravity;

    /** A result of {@link #rotate}. */
    double outX;
    double outY;
    double outZ;

    /** Half its size (blocks), how far from what it touches it stays, and its mass (1: a player's whole body). */
    RigidBox(double halfX, double halfY, double halfZ, double gap, double mass) {
        this.inverseMass = 1.0 / mass;
        double aboutX = halfY * halfY + halfZ * halfZ;
        double aboutY = halfX * halfX + halfZ * halfZ;
        double aboutZ = halfX * halfX + halfY * halfY;
        double least = Math.max(aboutX, Math.max(aboutY, aboutZ)) / RagdollTuning.SLENDER;
        this.slender = Math.min(aboutX, Math.min(aboutY, aboutZ)) < least;
        this.inverseInertiaX = 3.0 / (mass * Math.max(least, aboutX));
        this.inverseInertiaY = 3.0 / (mass * Math.max(least, aboutY));
        this.inverseInertiaZ = 3.0 / (mass * Math.max(least, aboutZ));
        this.hull = new Hull(halfX + gap, halfY + gap, halfZ + gap);
        this.thinnest = Math.min(halfX, Math.min(halfY, halfZ)) + gap;
    }

    // --- For whoever builds and draws it ---

    /** Puts it there, still, drawn there at once. */
    public RigidBox place(double x, double y, double z, Quaterniondc turn) {
        this.x = x;
        this.y = y;
        this.z = z;
        double length = Math.sqrt(turn.x() * turn.x() + turn.y() * turn.y() + turn.z() * turn.z() + turn.w() * turn.w());
        qx = turn.x() / length;
        qy = turn.y() / length;
        qz = turn.z() / length;
        qw = turn.w() / length;
        vx = vy = vz = wx = wy = wz = 0.0;
        keep();
        refresh();
        return this;
    }

    /** Adds to its speed (blocks per tick). */
    public void push(double x, double y, double z) {
        vx += x;
        vy += y;
        vz += z;
    }

    /** Adds to how it spins (radians per tick, about the world's axes). */
    public void spin(double x, double y, double z) {
        wx += x;
        wy += y;
        wz += z;
    }

    /** The place of its middle, {@code partial} (0 to 1) of the way through the last tick. */
    public Vector3d position(double partial, Vector3d into) {
        return into.set(fromX + (x - fromX) * partial, fromY + (y - fromY) * partial, fromZ + (z - fromZ) * partial);
    }

    /** Its turn, {@code partial} (0 to 1) of the way through the last tick. */
    public Quaternionf turn(double partial, Quaternionf into) {
        double side = fromQx * qx + fromQy * qy + fromQz * qz + fromQw * qw < 0.0 ? -partial : partial;
        double rest = 1.0 - partial;
        return into.set((float) (fromQx * rest + qx * side), (float) (fromQy * rest + qy * side), (float) (fromQz * rest + qz * side),
                (float) (fromQw * rest + qw * side)).normalize();
    }

    public Vector3d speed(Vector3d into) {
        return into.set(vx, vy, vz);
    }

    public Vector3d spin(Vector3d into) {
        return into.set(wx, wy, wz);
    }

    /** Whether something under it held it up in the last tick. */
    public boolean isHeld() {
        return held;
    }

    // --- For the solver ---

    /** What is drawn now starts from here. */
    void keep() {
        fromX = x;
        fromY = y;
        fromZ = z;
        fromQx = qx;
        fromQy = qy;
        fromQz = qz;
        fromQw = qw;
    }

    /** The speed of its fastest point. */
    double fastest() {
        return Math.sqrt(vx * vx + vy * vy + vz * vz) + Math.sqrt(wx * wx + wy * wy + wz * wz) * hull.radius;
    }

    /** How far its furthest moved point went since {@link #keep}, or a little more. */
    double moved() {
        double dx = x - fromX;
        double dy = y - fromY;
        double dz = z - fromZ;
        double cosine = Math.min(1.0, Math.abs(qx * fromQx + qy * fromQy + qz * fromQz + qw * fromQw));
        return Math.sqrt(dx * dx + dy * dy + dz * dz) + 2.0 * Math.sqrt(1.0 - cosine * cosine) * hull.radius;
    }

    /** Remembers where it is, for {@link #strayed}. */
    void mark() {
        System.arraycopy(hull.middle, 0, mark, 0, 3);
        System.arraycopy(hull.axes, 0, mark, 3, 9);
    }

    /** How far its furthest point is from where it was at the last {@link #mark}, or a little more. */
    double strayed() {
        double most = distance(hull.middle, 0, 0);
        for (int axis = 0; axis < 3; axis++) most += hull.half[axis] * distance(hull.axes, 3 * axis, 3 + 3 * axis);
        return most;
    }

    private double distance(double[] now, int at, int marked) {
        double dx = now[at] - mark[marked];
        double dy = now[at + 1] - mark[marked + 1];
        double dz = now[at + 2] - mark[marked + 2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Back towards where the step started: only {@code share} of what it moved remains. */
    void holdBack(double share) {
        double side = qx * stepQx + qy * stepQy + qz * stepQz + qw * stepQw < 0.0 ? -share : share;
        double rest = 1.0 - share;
        x = stepX + (x - stepX) * share;
        y = stepY + (y - stepY) * share;
        z = stepZ + (z - stepZ) * share;
        qx = stepQx * rest + qx * side;
        qy = stepQy * rest + qy * side;
        qz = stepQz * rest + qz * side;
        qw = stepQw * rest + qw * side;
        double length = 1.0 / Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
        qx *= length;
        qy *= length;
        qz *= length;
        qw *= length;
    }

    void slow(double kept, double spinKept) {
        vx *= kept;
        vy *= kept;
        vz *= kept;
        wx *= spinKept;
        wy *= spinKept;
        wz *= spinKept;
    }

    /** Slower across the ground. */
    void brake(double kept) {
        vx *= kept;
        vz *= kept;
        wy *= kept;
    }

    void limitSpeed() {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double spin = Math.sqrt(wx * wx + wy * wy + wz * wz);
        // Written so that anything not a number stops it too.
        double kept = speed <= RagdollTuning.MAX_SPEED ? 1.0 : speed < Double.MAX_VALUE ? RagdollTuning.MAX_SPEED / speed : 0.0;
        double spinKept = spin <= RagdollTuning.MAX_SPIN ? 1.0 : spin < Double.MAX_VALUE ? RagdollTuning.MAX_SPIN / spin : 0.0;
        if (kept == 0.0) vx = vy = vz = 0.0;
        if (spinKept == 0.0) wx = wy = wz = 0.0;
        slow(kept, spinKept);
    }

    /** One step of {@code dt} ticks at its speed. */
    void move(double dt) {
        stepX = x;
        stepY = y;
        stepZ = z;
        stepQx = qx;
        stepQy = qy;
        stepQz = qz;
        stepQw = qw;
        x += vx * dt;
        y += vy * dt;
        z += vz * dt;
        turnBy(wx * dt, wy * dt, wz * dt);
        refresh();
    }

    /** Its speed, from how far the step has moved it in the end. */
    void takeSpeed(double dt) {
        vx = (x - stepX) / dt;
        vy = (y - stepY) / dt;
        vz = (z - stepZ) / dt;
        // The turn since: now times the inverse of before.
        double dx = -qw * stepQx + qx * stepQw - qy * stepQz + qz * stepQy;
        double dy = -qw * stepQy + qx * stepQz + qy * stepQw - qz * stepQx;
        double dz = -qw * stepQz - qx * stepQy + qy * stepQx + qz * stepQw;
        double dw = qw * stepQw + qx * stepQx + qy * stepQy + qz * stepQz;
        double twice = (dw < 0.0 ? -2.0 : 2.0) / dt;
        wx = dx * twice;
        wy = dy * twice;
        wz = dz * twice;
    }

    /** Turned a little, about the world's axes. */
    void turnBy(double ax, double ay, double az) {
        double nx = qx + 0.5 * (ax * qw + ay * qz - az * qy);
        double ny = qy + 0.5 * (ay * qw + az * qx - ax * qz);
        double nz = qz + 0.5 * (az * qw + ax * qy - ay * qx);
        double nw = qw - 0.5 * (ax * qx + ay * qy + az * qz);
        double length = 1.0 / Math.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
        qx = nx * length;
        qy = ny * length;
        qz = nz * length;
        qw = nw * length;
    }

    /** Its hull and its inertia follow its place and turn. */
    void refresh() {
        double[] r = hull.axes;
        r[0] = 1.0 - 2.0 * (qy * qy + qz * qz);
        r[1] = 2.0 * (qx * qy + qw * qz);
        r[2] = 2.0 * (qx * qz - qw * qy);
        r[3] = 2.0 * (qx * qy - qw * qz);
        r[4] = 1.0 - 2.0 * (qx * qx + qz * qz);
        r[5] = 2.0 * (qy * qz + qw * qx);
        r[6] = 2.0 * (qx * qz + qw * qy);
        r[7] = 2.0 * (qy * qz - qw * qx);
        r[8] = 1.0 - 2.0 * (qx * qx + qy * qy);
        double a = inverseInertiaX;
        double b = inverseInertiaY;
        double c = inverseInertiaZ;
        ixx = a * r[0] * r[0] + b * r[3] * r[3] + c * r[6] * r[6];
        iyy = a * r[1] * r[1] + b * r[4] * r[4] + c * r[7] * r[7];
        izz = a * r[2] * r[2] + b * r[5] * r[5] + c * r[8] * r[8];
        ixy = a * r[0] * r[1] + b * r[3] * r[4] + c * r[6] * r[7];
        ixz = a * r[0] * r[2] + b * r[3] * r[5] + c * r[6] * r[8];
        iyz = a * r[1] * r[2] + b * r[4] * r[5] + c * r[7] * r[8];
        hull.moved(x, y, z);
    }

    /** {@code (x, y, z)} of its own space turned into the world, left in {@link #outX}. */
    void rotate(double px, double py, double pz) {
        double tx = 2.0 * (qy * pz - qz * py);
        double ty = 2.0 * (qz * px - qx * pz);
        double tz = 2.0 * (qx * py - qy * px);
        outX = px + qw * tx + qy * tz - qz * ty;
        outY = py + qw * ty + qz * tx - qx * tz;
        outZ = pz + qw * tz + qx * ty - qy * tx;
    }

    /** As {@link #rotate}, with the turn it had when the step started. */
    void rotateBefore(double px, double py, double pz) {
        double tx = 2.0 * (stepQy * pz - stepQz * py);
        double ty = 2.0 * (stepQz * px - stepQx * pz);
        double tz = 2.0 * (stepQx * py - stepQy * px);
        outX = px + stepQw * tx + stepQy * tz - stepQz * ty;
        outY = py + stepQw * ty + stepQz * tx - stepQx * tz;
        outZ = pz + stepQw * tz + stepQx * ty - stepQy * tx;
    }

    /** A world direction in its own space, left in {@link #outX}. */
    void unrotate(double px, double py, double pz) {
        double tx = 2.0 * (qz * py - qy * pz);
        double ty = 2.0 * (qx * pz - qz * px);
        double tz = 2.0 * (qy * px - qx * py);
        outX = px + qw * tx - qy * tz + qz * ty;
        outY = py + qw * ty - qz * tx + qx * tz;
        outZ = pz + qw * tz - qx * ty + qy * tx;
    }

    /** How easily a point {@code r} from its middle moves along the unit vector {@code n}. */
    double ease(double rx, double ry, double rz, double nx, double ny, double nz) {
        return inverseMass + spinEase(ry * nz - rz * ny, rz * nx - rx * nz, rx * ny - ry * nx);
    }

    /** How easily it turns about {@code a}. */
    double spinEase(double ax, double ay, double az) {
        return ax * ax * ixx + ay * ay * iyy + az * az * izz + 2.0 * (ax * ay * ixy + ax * az * ixz + ay * az * iyz);
    }

    /** Moved at once by the push {@code p} on the point {@code r} from its middle. */
    void nudge(double rx, double ry, double rz, double px, double py, double pz) {
        x += px * inverseMass;
        y += py * inverseMass;
        z += pz * inverseMass;
        twist(ry * pz - rz * py, rz * px - rx * pz, rx * py - ry * px);
    }

    /** Turned at once by the torque {@code t}. */
    void twist(double tx, double ty, double tz) {
        turnBy(ixx * tx + ixy * ty + ixz * tz, ixy * tx + iyy * ty + iyz * tz, ixz * tx + iyz * ty + izz * tz);
    }

    /** How far along the line from {@code (px, py, pz)}, along the unit vector {@code (dx, dy, dz)}, it is met, grown by {@code margin}; infinite if it is not. */
    double meets(double px, double py, double pz, double dx, double dy, double dz, double margin) {
        unrotate(px - x, py - y, pz - z);
        double[] from = {outX, outY, outZ};
        unrotate(dx, dy, dz);
        double[] way = {outX, outY, outZ};
        double in = 0.0;
        double out = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 3; i++) {
            double half = hull.half[i] + margin;
            if (Math.abs(way[i]) < 1.0E-9) {
                if (Math.abs(from[i]) > half) return Double.POSITIVE_INFINITY;
                continue;
            }
            double one = (-half - from[i]) / way[i];
            double other = (half - from[i]) / way[i];
            in = Math.max(in, Math.min(one, other));
            out = Math.min(out, Math.max(one, other));
        }
        return in <= out ? in : Double.POSITIVE_INFINITY;
    }

    /** Its speed changed by the impulse {@code p} on the point {@code r} from its middle. */
    void kick(double rx, double ry, double rz, double px, double py, double pz) {
        vx += px * inverseMass;
        vy += py * inverseMass;
        vz += pz * inverseMass;
        spinBy(ry * pz - rz * py, rz * px - rx * pz, rx * py - ry * px);
    }

    /** Its spin changed by the angular impulse {@code t}. */
    void spinBy(double tx, double ty, double tz) {
        wx += ixx * tx + ixy * ty + ixz * tz;
        wy += ixy * tx + iyy * ty + iyz * tz;
        wz += ixz * tx + iyz * ty + izz * tz;
    }
}
