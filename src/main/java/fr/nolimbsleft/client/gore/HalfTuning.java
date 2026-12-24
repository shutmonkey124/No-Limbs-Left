package fr.nolimbsleft.client.gore;

/** How the halves of a split body fall and lie ({@link HalfRagdoll}): lengths in model pixels, times in ticks. */
final class HalfTuning {

    /**
     * How far each part stays from what it lies on: all as thick as each other, they would lie with their
     * upper faces in one plane.
     */
    static final double TORSO_GAP = 0.4;
    static final double HEAD_GAP = 0.45;
    static final double ARM_GAP = 0.58;
    static final double LEG_GAP = 0.49;
    /** The waist's bend is spread over this much of the torso, some of the neck's over this much of its top. */
    static final float WAIST_OVER = 6.0F;
    static final float NECK_OVER = 3.0F;
    static final float NECK_SHARE = 0.3F;
    /** The bend the tear left the head and torso with straightens out over this long. */
    static final float STRAIGHTEN_TICKS = 9.0F;
    /** The fastest a part goes on from the tear (blocks, radians per tick). */
    static final double MOST_SPEED = 0.35;
    static final double MOST_SPIN = 0.5;
    /** It is thrown over this much more at each of its first ticks (radians per tick). */
    static final int TOPPLE_TICKS = 5;
    static final double TOPPLE = 0.028;
    /** How far half a waist and half a neck bend: around a little forward, this far, turning by this much. */
    static final double WAIST_FORWARD = 0.35;
    static final double WAIST_CONE = 0.6;
    static final double WAIST_TWIST = 0.45;
    static final double NECK_FORWARD = 0.15;
    static final double NECK_CONE = 0.55;
    static final double NECK_TWIST = 0.6;
    static final double TRUNK_DAMPING = 0.6;
    /** Falling again, it lands with a thud at this speed (blocks per tick), at most this often. */
    static final double THUD_SPEED = 0.2;
    static final int THUD_EVERY = 6;

    private HalfTuning() {}
}
