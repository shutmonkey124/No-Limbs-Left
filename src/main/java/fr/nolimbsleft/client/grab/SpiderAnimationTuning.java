package fr.nolimbsleft.client.grab;

/**
 * How a held spider looks ({@link SpiderScene}), where it differs from the others ({@link GrabAnimationTuning}): times in ticks, lengths
 * in its model's pixels, angles in degrees. How it is held up and when its legs go are the server's too ({@code grab.GrabTuning}).
 */
final class SpiderAnimationTuning {

    /** Where the hands hold it: under the thorax, on each side of its middle. */
    static final float GRIP_X = 3.0F;
    static final float GRIP_Y = 19.4F;
    static final float GRIP_Z = 0.5F;
    /** With arms of normal length: where they reach, under its neck. */
    static final float SHORT_GRIP_Z = -5.0F;
    /** Tearing, the other hand pushes there instead: up and across against the thorax. */
    static final float BRACE_X = 1.4F;
    static final float BRACE_Y = 18.9F;
    static final float BRACE_Z = -1.5F;

    /** Its legs, by their order on a side (front pair, hind pair): how far back they point, spread out, thrashing up and down and to and fro. */
    static final float[] LEG_BACK = {-38.0F, -8.0F, 42.0F, 18.0F};
    static final float LEG_DOWN = 22.0F;
    static final float THRASH = 30.0F;
    static final float SWEEP = 17.0F;
    /** Each leg beats in its own time: the shortest, and how much longer the others'. */
    static final float THRASH_PERIOD = 5.2F;
    static final float THRASH_PERIOD_MORE = 3.1F;
    /** Dead, they curl in under it. */
    static final float CURL_BACK_SHARE = 0.55F;
    static final float CURL_DOWN = 74.0F;
    /** How long it takes them, from the head coming off. */
    static final float CURL_TICKS = 26.0F;
    static final float DEAD_TWITCH = 0.16F;

    /** The body bucks in the hands. */
    static final float BUCK_PITCH = 5.5F;
    static final float BUCK_PITCH_PERIOD = 6.1F;
    static final float BUCK_ROLL = 6.0F;
    static final float BUCK_ROLL_PERIOD = 8.3F;
    static final float BUCK_LIFT = 0.7F;
    /** Its head snaps at the hands (radians). */
    static final float HEAD_TOSS = 0.22F;

    /** Pulled at a leg, it turns that side to the pull, and leans (degrees). */
    static final float LEG_TWIST = 9.0F;
    static final float LEG_LEAN = 6.0F;
    /** Where the hand has a leg, down from the hip; further with arms of normal length. */
    static final float LEG_GRIP = 7.0F;
    static final float SHORT_LEG_GRIP = 10.0F;
    /** Then the spider comes no nearer than this for the hands to reach (blocks): its head would be in the grabber's eyes. */
    static final double SHORT_PULL_IN = 0.16;
    /** The leg gone, the hand carries on this far; less when it goes straight on to the next. */
    static final float LEG_FOLLOW = 5.0F;
    static final float NEXT_LEG_FOLLOW = 3.0F;

    /** The hand on top of the head (its own space, the top of the head to its back). */
    static final float HEAD_GRIP_Y = -4.0F;
    static final float HEAD_GRIP_Z = 5.0F;
    /** Of the way the others are let down as their head comes off, how much a spider is. */
    static final float HEAD_DROP_SHARE = 0.45F;
    /** With arms of normal length: that, how much less far up the head goes once off, how far to the hand's side; and the hand under its jaw. */
    static final float SHORT_HEAD_DROP_SHARE = 0.15F;
    static final float SHORT_HEAD_LIFT_SHARE = 0.2F;
    static final float SHORT_HEAD_ASIDE = 7.0F;
    static final float SHORT_HEAD_GRIP_X = 3.0F;
    static final float SHORT_HEAD_GRIP_Z = -4.7F;

    private SpiderAnimationTuning() {}
}
