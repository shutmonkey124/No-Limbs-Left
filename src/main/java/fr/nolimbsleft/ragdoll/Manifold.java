package fr.nolimbsleft.ragdoll;

/**
 * Where two boxes touch, by the separating axes: the direction to push them apart in, the shortest way out, and the points
 * that touch, the face of one cut to the outline of the other's. Reused from one pair to the next.
 */
final class Manifold {

    /** An axis across two edges must beat the faces by this much: faces make steadier contacts. */
    private static final double EDGE_SHARE = 0.9;
    private static final double EDGE_MARGIN = 0.002;
    private static final double OWN_FACE_MARGIN = 0.0005;
    private static final int AXES = 15;

    /** From {@code b} to {@code a}, a unit vector. */
    double nx;
    double ny;
    double nz;
    int count;
    /** The touching points, on {@code a} then on {@code b} (world). */
    final double[][] onA = new double[8][3];
    final double[][] onB = new double[8][3];

    private final double[] overlaps = new double[AXES];
    private final double[][] cross = new double[3][3];
    private final double[] alongB = new double[3];
    private final double[] alongA = new double[3];
    private double[][] polygon = new double[12][3];
    private double[][] clipped = new double[12][3];
    private Hull a;
    private Hull b;
    private double shareA;
    private double dx;
    private double dy;
    private double dz;

    /** Whether {@code a} and {@code b}, both at {@code share} of their size, overlap. {@link #take} then finds where. */
    boolean overlap(Hull a, Hull b, double share) {
        this.a = a;
        this.b = b;
        this.shareA = share;
        dx = a.middle[0] - b.middle[0];
        dy = a.middle[1] - b.middle[1];
        dz = a.middle[2] - b.middle[2];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) cross[i][j] = dot(b.axes, i, a.axes, j);
            alongB[i] = dx * b.axes[3 * i] + dy * b.axes[3 * i + 1] + dz * b.axes[3 * i + 2];
            alongA[i] = dx * a.axes[3 * i] + dy * a.axes[3 * i + 1] + dz * a.axes[3 * i + 2];
        }
        for (int i = 0; i < 3; i++) {
            overlaps[i] = share * (b.half[i] + a.half[0] * Math.abs(cross[i][0]) + a.half[1] * Math.abs(cross[i][1]) + a.half[2] * Math.abs(cross[i][2]))
                    - Math.abs(alongB[i]);
            if (!(overlaps[i] > 0.0)) return false;
        }
        for (int j = 0; j < 3; j++) {
            overlaps[3 + j] = share * (a.half[j] + b.half[0] * Math.abs(cross[0][j]) + b.half[1] * Math.abs(cross[1][j]) + b.half[2] * Math.abs(cross[2][j]))
                    - Math.abs(alongA[j]);
            if (!(overlaps[3 + j] > 0.0)) return false;
        }
        for (int i = 0; i < 3; i++) {
            int i1 = (i + 1) % 3;
            int i2 = (i + 2) % 3;
            for (int j = 0; j < 3; j++) {
                int j1 = (j + 1) % 3;
                int j2 = (j + 2) % 3;
                double square = 1.0 - cross[i][j] * cross[i][j];
                int axis = 6 + 3 * i + j;
                if (square < 1.0E-3) {
                    overlaps[axis] = Double.MAX_VALUE;
                    continue;
                }
                double reach = a.half[j1] * Math.abs(cross[i][j2]) + a.half[j2] * Math.abs(cross[i][j1])
                        + b.half[i1] * Math.abs(cross[i2][j]) + b.half[i2] * Math.abs(cross[i1][j]);
                double apart = Math.abs(alongB[i2] * cross[i1][j] - alongB[i1] * cross[i2][j]);
                double overlap = (share * reach - apart) / Math.sqrt(square);
                if (!(overlap > 0.0)) return false;
                overlaps[axis] = overlap;
            }
        }
        return true;
    }

    /** The next way out, shortest first: its direction in {@link #nx}. Returns how far it is, or -1 if there is none left. */
    double nextAxis() {
        int best = -1;
        double least = Double.MAX_VALUE;
        for (int axis = 0; axis < AXES; axis++) {
            double overlap = overlaps[axis];
            if (overlap == Double.MAX_VALUE) continue;
            double weight = axis < 3 ? overlap : axis < 6 ? overlap * 1.02 + OWN_FACE_MARGIN : overlap / EDGE_SHARE + EDGE_MARGIN;
            if (weight < least) {
                least = weight;
                best = axis;
            }
        }
        if (best < 0) return -1.0;
        double overlap = overlaps[best];
        overlaps[best] = Double.MAX_VALUE;
        chosen = best;
        if (best < 3) {
            axis(b, best);
        } else if (best < 6) {
            axis(a, best - 3);
        } else {
            int i = 3 * ((best - 6) / 3);
            int j = 3 * ((best - 6) % 3);
            nx = b.axes[i + 1] * a.axes[j + 2] - b.axes[i + 2] * a.axes[j + 1];
            ny = b.axes[i + 2] * a.axes[j] - b.axes[i] * a.axes[j + 2];
            nz = b.axes[i] * a.axes[j + 1] - b.axes[i + 1] * a.axes[j];
            double length = 1.0 / Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx *= length;
            ny *= length;
            nz *= length;
        }
        if (nx * dx + ny * dy + nz * dz < 0.0) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        return overlap;
    }

    private int chosen;

    private void axis(Hull hull, int axis) {
        nx = hull.axes[3 * axis];
        ny = hull.axes[3 * axis + 1];
        nz = hull.axes[3 * axis + 2];
    }

    /** The points touching along the way out last given by {@link #nextAxis}. */
    void take() {
        count = 0;
        if (chosen < 3) {
            face(b, chosen, a, 1.0, onB, onA);
        } else if (chosen < 6) {
            face(a, chosen - 3, b, -1.0, onA, onB);
        } else {
            edges((chosen - 6) / 3, (chosen - 6) % 3);
        }
    }

    /** The face of {@code hull} across {@code axis}, towards the other box, against that box's own face ({@code side}: 1 if the way out is out of it). */
    private void face(Hull hull, int axis, Hull other, double side, double[][] onHull, double[][] onOther) {
        double fx = nx * side;
        double fy = ny * side;
        double fz = nz * side;
        // The other box's face that looks most at this one.
        int facing = 0;
        double most = 0.0;
        for (int k = 0; k < 3; k++) {
            double look = fx * other.axes[3 * k] + fy * other.axes[3 * k + 1] + fz * other.axes[3 * k + 2];
            if (Math.abs(look) > Math.abs(most)) {
                most = look;
                facing = k;
            }
        }
        int k1 = (facing + 1) % 3;
        int k2 = (facing + 2) % 3;
        int u = (axis + 1) % 3;
        int v = (axis + 2) % 3;
        double sign = most > 0.0 ? -1.0 : 1.0;
        double height = hull.half[axis] * shareA;
        for (int corner = 0; corner < 4; corner++) {
            double s1 = (corner == 0 || corner == 3 ? 1.0 : -1.0) * other.half[k1] * shareA;
            double s2 = (corner < 2 ? 1.0 : -1.0) * other.half[k2] * shareA;
            double s = sign * other.half[facing] * shareA;
            double px = other.middle[0] - hull.middle[0] + s * other.axes[3 * facing] + s1 * other.axes[3 * k1] + s2 * other.axes[3 * k2];
            double py = other.middle[1] - hull.middle[1] + s * other.axes[3 * facing + 1] + s1 * other.axes[3 * k1 + 1] + s2 * other.axes[3 * k2 + 1];
            double pz = other.middle[2] - hull.middle[2] + s * other.axes[3 * facing + 2] + s1 * other.axes[3 * k1 + 2] + s2 * other.axes[3 * k2 + 2];
            polygon[corner][0] = px * hull.axes[3 * u] + py * hull.axes[3 * u + 1] + pz * hull.axes[3 * u + 2];
            polygon[corner][1] = px * hull.axes[3 * v] + py * hull.axes[3 * v + 1] + pz * hull.axes[3 * v + 2];
            polygon[corner][2] = px * fx + py * fy + pz * fz - height;
        }
        int corners = 4;
        corners = clip(corners, 0, hull.half[u] * shareA);
        corners = clip(corners, 1, hull.half[v] * shareA);
        for (int i = 0; i < corners && count < 8; i++) {
            double[] p = polygon[i];
            if (p[2] >= 0.0) continue;
            double[] here = onHull[count];
            double[] there = onOther[count];
            for (int c = 0; c < 3; c++) {
                double f = c == 0 ? fx : c == 1 ? fy : fz;
                here[c] = hull.middle[c] + p[0] * hull.axes[3 * u + c] + p[1] * hull.axes[3 * v + c] + height * f;
                there[c] = here[c] + p[2] * f;
            }
            count++;
        }
    }

    /** Cuts the polygon to what is within {@code limit} of the middle, along {@code c}; returns how many corners it has left. */
    private int clip(int corners, int c, double limit) {
        for (int side = 1; side >= -1; side -= 2) {
            int kept = 0;
            for (int i = 0; i < corners; i++) {
                double[] from = polygon[i];
                double[] to = polygon[(i + 1) % corners];
                double in = limit - side * from[c];
                double next = limit - side * to[c];
                if (in >= 0.0) copy(from, clipped[kept++]);
                if (in >= 0.0 != next >= 0.0) {
                    double at = in / (in - next);
                    double[] cut = clipped[kept++];
                    for (int k = 0; k < 3; k++) cut[k] = from[k] + (to[k] - from[k]) * at;
                }
            }
            double[][] swap = polygon;
            polygon = clipped;
            clipped = swap;
            corners = kept;
        }
        return corners;
    }

    private static void copy(double[] from, double[] to) {
        to[0] = from[0];
        to[1] = from[1];
        to[2] = from[2];
    }

    /** Edge {@code i} of {@code b} against edge {@code j} of {@code a}: the two points where they are nearest. */
    private void edges(int i, int j) {
        double[] pa = onA[0];
        double[] pb = onB[0];
        for (int c = 0; c < 3; c++) {
            pa[c] = a.middle[c];
            pb[c] = b.middle[c];
        }
        for (int k = 0; k < 3; k++) {
            if (k != j) {
                double side = nx * a.axes[3 * k] + ny * a.axes[3 * k + 1] + nz * a.axes[3 * k + 2] > 0.0 ? -1.0 : 1.0;
                for (int c = 0; c < 3; c++) pa[c] += side * a.half[k] * shareA * a.axes[3 * k + c];
            }
            if (k != i) {
                double side = nx * b.axes[3 * k] + ny * b.axes[3 * k + 1] + nz * b.axes[3 * k + 2] > 0.0 ? 1.0 : -1.0;
                for (int c = 0; c < 3; c++) pb[c] += side * b.half[k] * shareA * b.axes[3 * k + c];
            }
        }
        double along = cross[i][j];
        double toBAlongA = 0.0;
        double toBAlongB = 0.0;
        for (int c = 0; c < 3; c++) {
            toBAlongA += (pb[c] - pa[c]) * a.axes[3 * j + c];
            toBAlongB += (pb[c] - pa[c]) * b.axes[3 * i + c];
        }
        double scale = 1.0 / (1.0 - along * along);
        double onEdgeA = (toBAlongA - along * toBAlongB) * scale;
        double onEdgeB = (along * toBAlongA - toBAlongB) * scale;
        for (int c = 0; c < 3; c++) {
            pa[c] += onEdgeA * a.axes[3 * j + c];
            pb[c] += onEdgeB * b.axes[3 * i + c];
        }
        count = 1;
    }

    private static double dot(double[] one, int i, double[] other, int j) {
        return one[3 * i] * other[3 * j] + one[3 * i + 1] * other[3 * j + 1] + one[3 * i + 2] * other[3 * j + 2];
    }
}
