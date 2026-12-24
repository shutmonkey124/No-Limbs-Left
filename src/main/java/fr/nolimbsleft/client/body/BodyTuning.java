package fr.nolimbsleft.client.body;

/**
 * Settings of the first-person body (see {@code body.mc26.FirstPersonBody}). Lengths in blocks, for a
 * player of scale 1 (they follow the player's scale).
 */
public final class BodyTuning {

    /**
     * How far in front of the neck the model's eyes are: the face of the head, 4 model pixels at the
     * player model's 0.9375 scale.
     */
    public static final double EYE_FORWARD = 4 / 16.0 * 0.9375;
    /** How high above the neck the eyes are: the standing eye height (1.62) minus the neck's (24 model pixels). */
    public static final double EYE_ABOVE_NECK = 1.62 - 24 / 16.0 * 0.9375;
    /**
     * How much of the gaze's pitch the neck bends (the eyes turn the rest): bending the head carries the
     * eyes forward of the chest, so the body moves back under the camera as the player looks down.
     */
    public static final float NECK_SHARE_OF_PITCH = 0.5F;

    private BodyTuning() {}
}
