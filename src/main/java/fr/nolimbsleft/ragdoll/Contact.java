package fr.nolimbsleft.ragdoll;

/** One point where a box touches the world ({@code other} null) or another box, for one step. */
final class Contact {

    private RigidBox box;
    private RigidBox other;
    private double friction;
    /** The way out, for {@link #box}. */
    private double nx;
    private double ny;
    private double nz;
    /** The point on each, from its middle in its own space (on the world: its place). */
    private double ax;
    private double ay;
    private double az;
    private double bx;
    private double by;
    private double bz;
    /** How fast it was coming in, and whether it did push. */
    private double incoming;
    private boolean pushed;
    /** The first of the points of this touching face, which adds up what they all bear, and how many they are. */
    private Contact first;
    private int points;
    private double load;

    // The point on each from its middle, in the world, now.
    private double rx;
    private double ry;
    private double rz;
    private double sx;
    private double sy;
    private double sz;

    void set(RigidBox box, RigidBox other, double friction, Manifold manifold, int point, Contact first) {
        this.box = box;
        this.other = other;
        this.friction = friction;
        this.first = first;
        this.points = manifold.count;
        nx = manifold.nx;
        ny = manifold.ny;
        nz = manifold.nz;
        double[] a = manifold.onA[point];
        double[] b = manifold.onB[point];
        box.unrotate(a[0] - box.x, a[1] - box.y, a[2] - box.z);
        ax = box.outX;
        ay = box.outY;
        az = box.outZ;
        if (other == null) {
            bx = b[0];
            by = b[1];
            bz = b[2];
        } else {
            other.unrotate(b[0] - other.x, b[1] - other.y, b[2] - other.z);
            bx = other.outX;
            by = other.outY;
            bz = other.outZ;
        }
        pushed = false;
        load = 0.0;
        arms();
        incoming = speedAlong();
    }

    private void arms() {
        box.rotate(ax, ay, az);
        rx = box.outX;
        ry = box.outY;
        rz = box.outZ;
        if (other == null) return;
        other.rotate(bx, by, bz);
        sx = other.outX;
        sy = other.outY;
        sz = other.outZ;
    }

    /** Pushes the two apart. */
    void solve(double recovery) {
        arms();
        double mx = box.x + rx;
        double my = box.y + ry;
        double mz = box.z + rz;
        double depth = other == null ? (bx - mx) * nx + (by - my) * ny + (bz - mz) * nz
                : (other.x + sx - mx) * nx + (other.y + sy - my) * ny + (other.z + sz - mz) * nz;
        if (depth <= 0.0) return;
        // How far the step has moved the point.
        box.rotateBefore(ax, ay, az);
        mx -= box.stepX + box.outX;
        my -= box.stepY + box.outY;
        mz -= box.stepZ + box.outZ;
        if (other != null) {
            other.rotateBefore(bx, by, bz);
            mx -= other.x + sx - other.stepX - other.outX;
            my -= other.y + sy - other.stepY - other.outY;
            mz -= other.z + sz - other.stepZ - other.outZ;
        }
        double along = mx * nx + my * ny + mz * nz;
        // What this step did is undone; what was inside already comes out gently.
        double out = Math.min(depth, Math.max(0.0, -along) + recovery);
        // Flesh gives against flesh: pressed together by the joints, they do not fight them.
        if (other != null) out *= RagdollTuning.SELF_FIRMNESS;
        double push = out / ease(nx, ny, nz);
        apply(nx * push, ny * push, nz * push);
        pushed = true;
        first.load += push;
    }

    /**
     * Holds the two against sliding, as far as the friction goes: every point of a face that touches bears its part of
     * the load, even one the others have just lifted clear, or the box would walk from corner to corner.
     */
    void hold() {
        if (first.load == 0.0) return;
        arms();
        box.rotateBefore(ax, ay, az);
        double x = box.x + rx - box.stepX - box.outX;
        double y = box.y + ry - box.stepY - box.outY;
        double z = box.z + rz - box.stepZ - box.outZ;
        if (other != null) {
            other.rotateBefore(bx, by, bz);
            x -= other.x + sx - other.stepX - other.outX;
            y -= other.y + sy - other.stepY - other.outY;
            z -= other.z + sz - other.stepZ - other.outZ;
        }
        double along = x * nx + y * ny + z * nz;
        x -= along * nx;
        y -= along * ny;
        z -= along * nz;
        double slide = Math.sqrt(x * x + y * y + z * z);
        if (slide < 1.0E-9) return;
        x /= slide;
        y /= slide;
        z /= slide;
        double push = -Math.min(slide / ease(x, y, z), friction * first.load / points);
        apply(x * push, y * push, z * push);
    }

    private double ease(double x, double y, double z) {
        double ease = box.ease(rx, ry, rz, x, y, z);
        return other == null ? ease : ease + other.ease(sx, sy, sz, x, y, z);
    }

    private void apply(double x, double y, double z) {
        box.nudge(rx, ry, rz, x, y, z);
        if (other != null) other.nudge(sx, sy, sz, -x, -y, -z);
    }

    /** The speed the box comes away at (negative: goes in). */
    private double speedAlong() {
        double speed = (box.vx + box.wy * rz - box.wz * ry) * nx + (box.vy + box.wz * rx - box.wx * rz) * ny + (box.vz + box.wx * ry - box.wy * rx) * nz;
        if (other == null) return speed;
        return speed - (other.vx + other.wy * sz - other.wz * sy) * nx - (other.vy + other.wz * sx - other.wx * sz) * ny
                - (other.vz + other.wx * sy - other.wy * sx) * nz;
    }

    /** Once the speeds are known: having been pushed out gives none, but for a small bounce. */
    void settleSpeed(double dt) {
        if (first.load == 0.0) return;
        arms();
        rub(friction * first.load / points / dt);
        if (!pushed) return;
        double wanted = incoming < -RagdollTuning.MIN_BOUNCE_SPEED ? -incoming * RagdollTuning.BOUNCE : 0.0;
        double push = (wanted - speedAlong()) / ease(nx, ny, nz);
        box.kick(rx, ry, rz, nx * push, ny * push, nz * push);
        if (other != null) other.kick(sx, sy, sz, -nx * push, -ny * push, -nz * push);
        if (ny > 0.35) box.held = true;
        if (other != null && ny < -0.35) other.held = true;
    }

    /** What is left of its sliding is stopped, as far as {@code most} (an impulse) can. */
    private void rub(double most) {
        double x = box.vx + box.wy * rz - box.wz * ry;
        double y = box.vy + box.wz * rx - box.wx * rz;
        double z = box.vz + box.wx * ry - box.wy * rx;
        if (other != null) {
            x -= other.vx + other.wy * sz - other.wz * sy;
            y -= other.vy + other.wz * sx - other.wx * sz;
            z -= other.vz + other.wx * sy - other.wy * sx;
        }
        double along = x * nx + y * ny + z * nz;
        x -= along * nx;
        y -= along * ny;
        z -= along * nz;
        double slide = Math.sqrt(x * x + y * y + z * z);
        if (slide < 1.0E-9) return;
        x /= slide;
        y /= slide;
        z /= slide;
        double push = -Math.min(slide / ease(x, y, z), most);
        box.kick(rx, ry, rz, x * push, y * push, z * push);
        if (other != null) other.kick(sx, sy, sz, -x * push, -y * push, -z * push);
    }

    /** How hard it hit the world, in this step. */
    double impact() {
        return pushed && other == null ? -incoming : 0.0;
    }
}
