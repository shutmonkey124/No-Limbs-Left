package fr.nolimbsleft.ragdoll;

/** A box of the world that nothing goes through, in blocks; {@code friction}: Coulomb's coefficient (0.36: stone, 0.03: ice). */
public record Solid(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double friction) {

    boolean contains(double x, double y, double z, double inset) {
        return x > minX + inset && x < maxX - inset && y > minY + inset && y < maxY - inset && z > minZ + inset && z < maxZ - inset;
    }

    /** This box and {@code other} as one, if together they are one; null otherwise. */
    Solid merged(Solid other) {
        if (friction != other.friction) return null;
        boolean x = minX == other.minX && maxX == other.maxX;
        boolean y = minY == other.minY && maxY == other.maxY;
        boolean z = minZ == other.minZ && maxZ == other.maxZ;
        boolean joined = y && z && (maxX == other.minX || other.maxX == minX) || x && z && (maxY == other.minY || other.maxY == minY)
                || x && y && (maxZ == other.minZ || other.maxZ == minZ);
        return !joined ? null : new Solid(Math.min(minX, other.minX), Math.min(minY, other.minY), Math.min(minZ, other.minZ),
                Math.max(maxX, other.maxX), Math.max(maxY, other.maxY), Math.max(maxZ, other.maxZ), friction);
    }
}
