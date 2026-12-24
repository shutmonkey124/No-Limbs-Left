package fr.nolimbsleft.client.gore;

/** How the halves of a body split in half look ({@link SplitMesh}, {@link SplitRelief}, {@link SplitStrandMesh}): lengths in model pixels, angles in radians. */
final class SplitTuning {

    // --- The cut's relief (SplitRelief) ---

    /** The side of a cell of the cut: half a pixel, as the torn limbs' columns. */
    static final float CELL = 0.5F;
    /** What is deeper in the cut is darker: this much per pixel, down to this. */
    static final float DEPTH_SHADE = 0.45F;
    static final float DARKEST = 0.35F;
    /** Broken ends of ribs stick out of the cut this far, those of the skull less. */
    static final float RIB_OUT_MIN = 0.35F;
    static final float RIB_OUT_MAX = 1.15F;
    static final float SPLINTER_OUT = 0.7F;
    /** Share of the skull's edge, and of the spine, that is splintered. */
    static final float SPLINTERS = 0.05F;

    // --- The skin and clothes peeling off the edge (SplitMesh) ---

    /** A flap at most every this many steps of the edge, up to this long (cloth: longer), once the halves have opened over this. */
    static final int FLAP_STEPS = 6;
    static final float FLAP_LENGTH = 1.5F;
    static final float CLOTH_FLAP_LENGTH = 1.9F;
    static final float FLAP_OPENS = 4.0F;
    /** It curls outwards: its first half this far off the skin's plane, its end further. */
    static final float FLAP_CURL = 0.65F;
    static final float FLAP_CURL_END = 1.75F;
    /** The raw inside of a skin flap, this far off its skin. */
    static final float FLAP_THICKNESS = 0.07F;

    // --- The web of tissue at the bottom of the tear (SplitMesh) ---

    /** It holds until the halves are this far apart, more or less. */
    static final float WEB_GAP = 0.75F;

    // --- The strands (SplitStrandMesh) ---

    static final int STRAND_SEGMENTS = 6;
    static final int END_SEGMENTS = 5;
    /** Stretched, a strand thins in its middle by up to this share of its width. */
    static final float NECKING = 0.78F;
    /** Slack, it sags; a loop of gut hangs this much longer than the gap. */
    static final float GUT_SLACK = 1.6F;
    /** Snapped, each end shrinks back to this share of its length over this long (ticks), at most this long (pixels). */
    static final float RECOIL_SHARE = 0.8F;
    static final float RECOIL_TICKS = 1.2F;
    static final float END_LONGEST = 4.2F;
    static final float GUT_LONGEST = 5.0F;
    /** It then swings about the way it hangs: from how far (radians), how fast it settles, its period (ticks), how much later each segment follows. */
    static final float SWING_FROM = 1.15F;
    static final float SWING_DAMPING = 2.6F;
    static final float SWING_PERIOD = 5.0F;
    static final float SWING_LAG = 0.35F;

    private SplitTuning() {}
}
