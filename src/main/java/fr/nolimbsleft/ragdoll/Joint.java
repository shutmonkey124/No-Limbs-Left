package fr.nolimbsleft.ragdoll;

/**
 * Two boxes of a {@link Ragdoll} held together at a point of each, and how far one may turn against the other: about one axis only
 * ({@link #hinge}), or within a cone and a twist ({@link #cone}). Made by {@link BodyJoints} for the joints of a body.
 */
public final class Joint {

    final RigidBox parent;
    final RigidBox child;
    /** Where it is on each box, from its middle, in its own space. */
    private double px;
    private double py;
    private double pz;
    private final double cx;
    private final double cy;
    private final double cz;
    private double damping;

    private boolean isHinge;
    private double min;
    private double max;
    /** The middle of the cone in the parent's space, and which way the child points (1: up its own y). */
    private double coneX;
    private double coneY;
    private double coneZ;
    private double pointing;
    private double coneHalf;
    private double twistMax;

    /** Beyond its limits at the start, it comes back to them little by little. */
    private double slack;
    private double slackKept = 1.0;
    /** The anchor's way to its place at rest, per tick. */
    private double moveX;
    private double moveY;
    private double moveZ;
    private int moving;
    /** What it goes back to, weakly: a bend, or which way the child then points in the parent's space; and how hard (radians per tick, per tick). */
    private double restBend;
    private double restX;
    private double restY;
    private double restZ;
    private double restPull;
    /** At one of its limits, in this step: the flesh is taut. */
    private boolean taut;

    Joint(RigidBox parent, RigidBox child, double x, double y, double z) {
        this.parent = parent;
        this.child = child;
        parent.unrotate(x - parent.x, y - parent.y, z - parent.z);
        px = parent.outX;
        py = parent.outY;
        pz = parent.outZ;
        child.unrotate(x - child.x, y - child.y, z - child.z);
        cx = child.outX;
        cy = child.outY;
        cz = child.outZ;
    }

    /** It bends about the boxes' x axis only, from {@code min} to {@code max} (radians, the child turning by that about +x). */
    public Joint hinge(double min, double max, double damping) {
        this.isHinge = true;
        this.min = min;
        this.max = max;
        this.damping = damping;
        double angle = bend();
        slack = Math.max(0.0, Math.max(min - angle, angle - max));
        return this;
    }

    /**
     * The child's length ({@code pointing} 1: along its own +y, -1: -y) stays within {@code half} of the direction
     * {@code x, y, z} in the parent's space, and it turns about it by at most {@code twist} (radians).
     */
    public Joint cone(double x, double y, double z, double pointing, double half, double twist, double damping) {
        double length = Math.sqrt(x * x + y * y + z * z);
        this.coneX = x / length;
        this.coneY = y / length;
        this.coneZ = z / length;
        this.pointing = pointing;
        this.coneHalf = half;
        this.twistMax = twist;
        this.damping = damping;
        slack = Math.max(0.0, Math.max(swing() - half, Math.abs(twisted()) - twist));
        return this;
    }

    /** Limp, it still goes back to being bent by {@code angle}: a hinge's rest, felt where nothing much holds it. */
    public Joint rest(double angle, double pull) {
        this.restBend = angle;
        this.restPull = pull;
        return this;
    }

    /** As {@link #rest(double, double)} for a cone: the child goes back to pointing along {@code x, y, z} in the parent's space. */
    public Joint rest(double x, double y, double z, double pull) {
        double length = Math.sqrt(x * x + y * y + z * z);
        this.restX = x / length;
        this.restY = y / length;
        this.restZ = z / length;
        this.restPull = pull;
        return this;
    }

    /** Its place on the parent goes to {@code x, y, z} (from the parent's middle, in its space) over {@code ticks}. */
    public void moveAnchor(double x, double y, double z, int ticks) {
        moving = ticks;
        moveX = (x - px) / ticks;
        moveY = (y - py) / ticks;
        moveZ = (z - pz) / ticks;
    }

    /** How far a hinge is bent (radians, about +x). */
    public double bend() {
        parent.rotate(1.0, 0.0, 0.0);
        double ax = parent.outX;
        double ay = parent.outY;
        double az = parent.outZ;
        parent.rotate(0.0, 1.0, 0.0);
        child.rotate(0.0, 1.0, 0.0);
        double ux = parent.outX;
        double uy = parent.outY;
        double uz = parent.outZ;
        double vx = child.outX;
        double vy = child.outY;
        double vz = child.outZ;
        double sine = (uy * vz - uz * vy) * ax + (uz * vx - ux * vz) * ay + (ux * vy - uy * vx) * az;
        return Math.atan2(sine, ux * vx + uy * vy + uz * vz);
    }

    /** How far apart its two boxes' points are (blocks): the error left. */
    public double gap() {
        parent.rotate(px, py, pz);
        child.rotate(cx, cy, cz);
        double x = parent.x + parent.outX - child.x - child.outX;
        double y = parent.y + parent.outY - child.y - child.outY;
        double z = parent.z + parent.outZ - child.z - child.outZ;
        return Math.sqrt(x * x + y * y + z * z);
    }

    void startTick() {
        if (moving > 0) {
            moving--;
            px += moveX;
            py += moveY;
            pz += moveZ;
        }
        slackKept = slackKept < 0.02 ? 0.0 : slackKept * 0.85;
    }

    void solve(double share, double dt) {
        limit(share, dt);
        parent.rotate(px, py, pz);
        double ax = parent.outX;
        double ay = parent.outY;
        double az = parent.outZ;
        child.rotate(cx, cy, cz);
        double bx = child.outX;
        double by = child.outY;
        double bz = child.outZ;
        double nx = parent.x + ax - child.x - bx;
        double ny = parent.y + ay - child.y - by;
        double nz = parent.z + az - child.z - bz;
        double gap = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (gap < 1.0E-9) return;
        nx /= gap;
        ny /= gap;
        nz /= gap;
        double push = gap / (parent.ease(ax, ay, az, nx, ny, nz) + child.ease(bx, by, bz, nx, ny, nz));
        parent.nudge(ax, ay, az, -push * nx, -push * ny, -push * nz);
        child.nudge(bx, by, bz, push * nx, push * ny, push * nz);
    }

    private void limit(double share, double dt) {
        double more = slack * slackKept;
        taut = false;
        if (isHinge) {
            parent.rotate(1.0, 0.0, 0.0);
            child.rotate(1.0, 0.0, 0.0);
            // The child's axis onto the parent's.
            turnChild(child.outY * parent.outZ - child.outZ * parent.outY, child.outZ * parent.outX - child.outX * parent.outZ,
                    child.outX * parent.outY - child.outY * parent.outX, 1.0, RagdollTuning.HINGE_FORCE * dt);
            double angle = bend();
            if (restPull > 0.0) {
                parent.rotate(1.0, 0.0, 0.0);
                double back = restBend - angle;
                turnChild(parent.outX * back, parent.outY * back, parent.outZ * back, RagdollTuning.REST_SHARE, restPull * dt * dt);
            }
            double excess = angle > max + more ? angle - max - more : angle < min - more ? angle - min + more : 0.0;
            if (excess == 0.0) return;
            taut = true;
            parent.rotate(1.0, 0.0, 0.0);
            turnChild(-parent.outX * excess, -parent.outY * excess, -parent.outZ * excess, share, RagdollTuning.LIMIT_FORCE * dt);
            return;
        }
        if (restPull > 0.0) {
            parent.rotate(restX, restY, restZ);
            child.rotate(0.0, pointing, 0.0);
            turnChild(child.outY * parent.outZ - child.outZ * parent.outY, child.outZ * parent.outX - child.outX * parent.outZ,
                    child.outX * parent.outY - child.outY * parent.outX, RagdollTuning.REST_SHARE, restPull * dt * dt);
        }
        parent.rotate(coneX, coneY, coneZ);
        double ux = parent.outX;
        double uy = parent.outY;
        double uz = parent.outZ;
        child.rotate(0.0, pointing, 0.0);
        double vx = child.outX;
        double vy = child.outY;
        double vz = child.outZ;
        double cosine = ux * vx + uy * vy + uz * vz;
        double most = coneHalf + more;
        if (most < Math.PI && cosine < Math.cos(most)) {
            double nx = vy * uz - vz * uy;
            double ny = vz * ux - vx * uz;
            double nz = vx * uy - vy * ux;
            double sine = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (sine > 1.0E-6) {
                double excess = (Math.atan2(sine, cosine) - most) / sine;
                turnChild(nx * excess, ny * excess, nz * excess, share, RagdollTuning.LIMIT_FORCE * dt);
                taut = true;
            }
        }
        double twist = twisted();
        double over = twist > twistMax + more ? twist - twistMax - more : twist < -twistMax - more ? twist + twistMax + more : 0.0;
        if (over == 0.0) return;
        taut = true;
        child.rotate(0.0, 1.0, 0.0);
        turnChild(-child.outX * over, -child.outY * over, -child.outZ * over, share, RagdollTuning.LIMIT_FORCE * dt);
    }

    /** How far the child points from the middle of the cone. */
    private double swing() {
        parent.rotate(coneX, coneY, coneZ);
        child.rotate(0.0, pointing, 0.0);
        double cosine = parent.outX * child.outX + parent.outY * child.outY + parent.outZ * child.outZ;
        return Math.acos(Math.max(-1.0, Math.min(1.0, cosine)));
    }

    /** How far the child is turned about its own length against the parent; 0 where that means nothing, pointing the other way round. */
    private double twisted() {
        double y = parent.qx * child.qz - parent.qz * child.qx + parent.qw * child.qy - parent.qy * child.qw;
        double w = parent.qw * child.qw + parent.qx * child.qx + parent.qy * child.qy + parent.qz * child.qz;
        if (y * y + w * w < 0.09) return 0.0;
        double angle = 2.0 * Math.atan2(y, w);
        return angle > Math.PI ? angle - 2.0 * Math.PI : angle < -Math.PI ? angle + 2.0 * Math.PI : angle;
    }

    /** Turns the child against the parent by {@code share} of {@code a}, each as easily as it turns. */
    private void turnChild(double ax, double ay, double az, double share, double most) {
        double angle = Math.sqrt(ax * ax + ay * ay + az * az);
        if (angle < 1.0E-9) return;
        double nx = ax / angle;
        double ny = ay / angle;
        double nz = az / angle;
        double torque = Math.min(share * angle, most) / (parent.spinEase(nx, ny, nz) + child.spinEase(nx, ny, nz));
        child.twist(nx * torque, ny * torque, nz * torque);
        parent.twist(-nx * torque, -ny * torque, -nz * torque);
    }

    /** The flesh slows the turning of one box against the other, over {@code dt} ticks. */
    void damp(double dt) {
        double ax = parent.wx - child.wx;
        double ay = parent.wy - child.wy;
        double az = parent.wz - child.wz;
        double spin = Math.sqrt(ax * ax + ay * ay + az * az);
        if (spin < 1.0E-9) return;
        double nx = ax / spin;
        double ny = ay / spin;
        double nz = az / spin;
        double torque = (taut ? RagdollTuning.TAUT_DAMPING : Math.min(1.0, damping * dt)) * spin / (parent.spinEase(nx, ny, nz) + child.spinEase(nx, ny, nz));
        child.spinBy(nx * torque, ny * torque, nz * torque);
        parent.spinBy(-nx * torque, -ny * torque, -nz * torque);
    }
}
