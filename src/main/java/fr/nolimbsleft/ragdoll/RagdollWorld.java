package fr.nolimbsleft.ragdoll;

import java.util.List;

/** What a {@link Ragdoll} knows of the world: asked once a tick, for the region it moves in. World coordinates, in blocks. */
public interface RagdollWorld {

    /**
     * Adds to {@code into} every solid box touching the region, always in the same order for the same blocks.
     * Returns false if part of the region is not known (not loaded): the ragdoll then waits, still.
     */
    boolean collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<Solid> into);

    /** The height of the surface of the fluid this place is in, or NaN if it is in none. */
    double fluidTop(double x, double y, double z);
}
