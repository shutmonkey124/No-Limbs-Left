package fr.nolimbsleft.ragdoll;

/**
 * Someone walking about: their box (world, blocks) and how far they move this tick. What they walk into is
 * shoved out of their way, as far as its weight lets them; they feel nothing of it. Standing still, they push nothing.
 */
public record Pusher(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double speedX, double speedY, double speedZ) {

    boolean touches(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return this.maxX > minX && this.minX < maxX && this.maxY > minY && this.minY < maxY && this.maxZ > minZ && this.minZ < maxZ;
    }

    boolean moves() {
        return speedX * speedX + speedZ * speedZ > RagdollTuning.PUSH_MIN_SPEED * RagdollTuning.PUSH_MIN_SPEED;
    }
}
