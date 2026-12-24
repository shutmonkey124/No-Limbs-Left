package fr.nolimbsleft.ragdoll;

/**
 * A blow struck on a {@link Ragdoll}: which of its boxes it lands on, where on it (blocks, from the box's middle, along the
 * world's axes), which way it was struck (a unit vector), and how hard (1: a full blow). Where a box is may differ a
 * little from one client to another: told so, the blow lands on the same spot of it everywhere.
 */
public record Blow(int box, double offX, double offY, double offZ, double wayX, double wayY, double wayZ, double strength) {

    /** The box a line meets first, {@code distance} along it, at {@code (offX, offY, offZ)} from the box's middle. */
    public record Aim(int box, double distance, double offX, double offY, double offZ) {

        /** Struck there along {@code (wayX, wayY, wayZ)}, a unit vector. */
        public Blow strike(double wayX, double wayY, double wayZ, double strength) {
            return new Blow(box, offX, offY, offZ, wayX, wayY, wayZ, strength);
        }
    }

    /** Whether it is made of numbers: it may come from another machine. */
    public boolean isSound() {
        double sum = offX + offY + offZ + wayX + wayY + wayZ + strength;
        return sum - sum == 0.0;
    }
}
