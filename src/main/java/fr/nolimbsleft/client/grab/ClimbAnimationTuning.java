package fr.nolimbsleft.client.grab;

/**
 * How a climb on an iron golem looks ({@link ClimbScene}); its rules and times are {@code grab.ClimbTuning}'s. Places in the golem's model
 * pixels (x to its left, y down, z to its back), angles in degrees unless named otherwise, times in ticks.
 */
final class ClimbAnimationTuning {

    // --- Where the climber holds on ---

    /** On top of its shoulders, either side of the neck: over to the front with long arms. */
    static final float GRIP_X = 5.8F;
    static final float GRIP_Y = -9.5F;
    static final float GRIP_Z = -3.6F;
    static final float SHORT_GRIP_Z = 0.8F;
    /** Down at its hips, on the back of its waist. */
    static final float WAIST_GRIP_X = 3.6F;
    static final float WAIST_GRIP_Y = 4.5F;
    static final float WAIST_GRIP_Z = 4.2F;
    /** The feet, braced under its chest; and down at its hips, under the climber. */
    static final float FOOT_X = 4.4F;
    static final float FOOT_Y = 4.7F;
    static final float FOOT_Z = 4.9F;
    static final float LOW_FOOT_X = 3.6F;
    static final float LOW_FOOT_UP = 1.4F;
    static final float LOW_FOOT_FRONT = 1.6F;
    /** The knees point this way: out to the sides, not into its back (its share outwards; the rest back). */
    static final float KNEE_BACK = 0.25F;
    /** The arms grow no longer than they need, at most this much when the server keeps arms short. */
    static final float SHORT_ARMS_MOST = 1.35F;
    static final float REACH_SHARE = 0.94F;

    // --- Tearing ---

    /** How far down an arm and a leg the hand grips, and how far behind the middle of them. */
    static final float ARM_GRIP = 9.0F;
    static final float LEG_GRIP = 6.5F;
    static final float GRIP_BEHIND = 3.4F;
    /** The hands on the sides of the head: how far from its middle, how high up it. */
    static final float HEAD_GRIP_X = 4.7F;
    static final float HEAD_GRIP_Y = -4.0F;
    /** The torn iron parts this far before the last of it gives; how far up the head is as it comes off. */
    static final float IRON_GAP = 3.4F;
    static final float NECK_SNAP_LIFT = 6.5F;
    /** The climber leans back into the pull. */
    static final float LEAN_BACK = 14.0F;
    static final float LEAN_BACK_HEAD = 9.0F;
    /** The golem leans to the pull, and trembles with it. */
    static final float ROLL_TO_PULL = 4.0F;
    static final float PITCH_TO_PULL = 3.5F;
    static final float TREMBLE = 0.7F;
    static final float FOLLOW_THROUGH = 5.0F;

    // --- Fighting back ---

    /** Its arms: swinging low, then up and over its shoulders, one after the other. */
    static final float ARM_LOW = -22.0F;
    static final float ARM_LOW_SWING = 16.0F;
    static final float ARM_OVER = -188.0F;
    static final float ARM_OVER_SWING = 14.0F;
    static final float ARM_OUT = 5.0F;
    static final float SWAT_PERIOD = 52.0F;
    static final float SWING_PERIOD = 10.0F;
    /** Its head off, they fall. */
    static final float LIMP_TICKS = 9.0F;

    // --- Camera ---

    /** The share of its roll the climber's view takes. */
    static final float CAMERA_ROLL_SHARE = 0.42F;
    static final float CAMERA_TREMBLE = 0.35F;
    /** As a hand goes for a part, the view turns to it: this far along its pull, by this share of the way per tick. */
    static final float LOOK_ALONG = 6.0F;
    static final float LOOK_SHARE = 0.2F;

    private ClimbAnimationTuning() {}
}
