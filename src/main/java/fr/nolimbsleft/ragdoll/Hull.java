package fr.nolimbsleft.ragdoll;

/** A box in space, turned any way: what contacts are found between ({@link Manifold}). */
final class Hull {

    /** Half its size along each of its axes. */
    final double[] half;
    /** Its three axes in the world, one after the other (unit vectors). */
    final double[] axes = {1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0};
    final double[] middle = new double[3];
    /** The world box around it. */
    final double[] reach = new double[3];
    final double radius;

    Hull(double halfX, double halfY, double halfZ) {
        half = new double[] {halfX, halfY, halfZ};
        radius = Math.sqrt(halfX * halfX + halfY * halfY + halfZ * halfZ);
    }

    static Hull of(Solid solid) {
        Hull hull = new Hull((solid.maxX() - solid.minX()) / 2.0, (solid.maxY() - solid.minY()) / 2.0, (solid.maxZ() - solid.minZ()) / 2.0);
        hull.moved((solid.minX() + solid.maxX()) / 2.0, (solid.minY() + solid.maxY()) / 2.0, (solid.minZ() + solid.maxZ()) / 2.0);
        return hull;
    }

    void moved(double x, double y, double z) {
        middle[0] = x;
        middle[1] = y;
        middle[2] = z;
        for (int i = 0; i < 3; i++) reach[i] = Math.abs(axes[i]) * half[0] + Math.abs(axes[3 + i]) * half[1] + Math.abs(axes[6 + i]) * half[2];
    }

    /** Whether the world boxes around this and {@code other}, each {@code share} of its size, overlap. */
    boolean isNear(Hull other, double share) {
        for (int i = 0; i < 3; i++) if (Math.abs(middle[i] - other.middle[i]) >= (reach[i] + other.reach[i]) * share) return false;
        return true;
    }
}
