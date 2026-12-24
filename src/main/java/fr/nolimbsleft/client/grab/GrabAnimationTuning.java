package fr.nolimbsleft.client.grab;

/**
 * How a grab looks ({@link GrabScene}): times in ticks, lengths in model pixels of the held player
 * (y down, z to their back: towards the grabber is -z), angles in degrees. The timing of the tear itself
 * is the server's ({@code grab.GrabTuning}).
 */
final class GrabAnimationTuning {

    // --- Grab and release ---

    /** The held player is lifted from where they stood to the grabber's hands, as the arms reach out for the body. */
    static final float LIFT_TICKS = 5.0F;
    /** Let go: the arms come back to their own motion, the held player's limbs too. */
    static final float RELEASE_TICKS = 6.0F;

    // --- Where the hands hold the body ---

    /** Height of the grip on the held player's ribs (down from the top of the torso). */
    static final float TORSO_GRIP_Y = 7.0F;
    /** The hand's end beside the torso: its half width (4) plus the hand's half thickness (2). */
    static final float TORSO_GRIP_SIDE = 6.0F;
    /** Fingers wrapping a little past the middle of the torso's depth. */
    static final float TORSO_GRIP_DEPTH = 0.6F;
    /** On a gripped limb, the hand's end sits this much on the grabber's side of its axis. */
    static final float LIMB_GRIP_FRONT = 1.2F;
    /** The hand moving to the limb rises off the body on its way (outwards). */
    static final float REACH_ARC = 2.5F;
    /** The grabber's arm stops short of straight: targets further than this share of its length pull the held body closer. */
    static final float ARM_REACH_SHARE = 0.96F;
    /** Nor closer to the shoulder than its fullest fold, with this margin. */
    static final float FOLD_MARGIN = 1.1F;

    // --- Dangling and struggling ---

    /** Legs hang a little forwards and apart, kicking. */
    static final float LEG_HANG_PITCH = -8.0F;
    static final float LEG_SPREAD = 6.0F;
    static final float LEG_KICK = 22.0F;
    static final float LEG_KICK_PERIOD = 13.0F;
    /** Arms flung up and out to the sides (clear of the grabber's head and hands), thrashing. */
    static final float ARM_RAISE = -35.0F;
    static final float ARM_SPREAD = 105.0F;
    static final float ARM_THRASH = 20.0F;
    static final float ARM_THRASH_PERIOD = 9.0F;
    /** The struggle grows this much while a limb is pulled. */
    static final float STRUGGLE_IN_TENSION = 1.8F;

    // --- Swinging with the grabber ---

    /** The body swings like a pendulum held at the ribs: its tilt per block/tick of the grabber's change of speed. */
    static final float SWING_GAIN = 70.0F;
    static final float SWING_STIFFNESS = 0.18F;
    static final float SWING_DAMPING = 0.22F;
    static final float SWING_MAX = 14.0F;
    /** The legs swing behind the body's tilt (share of the tilt). */
    static final float LEG_SWING_SHARE = 0.8F;

    // --- Tearing ---

    /** Anticipation: the hand pushes the limb in (pixels along the pull, negative: into the body). */
    static final float WINDUP_PUSH = -1.4F;
    /** Of the push, the share the body goes back with. */
    static final float BODY_PUSH_SHARE = 0.45F;
    /** The pull takes up the slack over this long. */
    static final float SLACK_TICKS = 2.5F;
    /** Pulled as hard as it goes, the body is dragged this far (pixels): this share of it by the strain, the rest as the limb opens. */
    static final float ARM_DRAG = 2.2F;
    static final float LEG_DRAG = 2.7F;
    static final float STRAIN_DRAG_SHARE = 0.65F;
    /** Each time the joint gives, the body springs back from the pull (pixels), once or twice (ticks). */
    static final float GIVE_RECOIL = 1.0F;
    static final float GIVE_RECOIL_PERIOD = 4.5F;
    /** The limb's own give before its joint does (pixels). */
    static final float LIMB_STRETCH = 1.3F;
    /** How far out of its joint the limb is as the last of it gives (pixels): flesh, longest at the hip; a crack in bone or wood. */
    static final float ARM_GAP = 5.8F;
    static final float LEG_GAP = 6.2F;
    static final float CRACK_GAP = 1.4F;
    /** Out of its joint, the limb slips aside (pixels) and hangs askew (degrees), by the time it is open by this share. */
    static final float JOINT_SLIP = 0.45F;
    static final float JOINT_ASKEW = 7.0F;
    static final float CRACK_SLIP = 0.3F;
    static final float CRACK_ASKEW = 11.0F;
    static final float SLIP_OPENING = 0.3F;
    /** The least it slips, so that no face of the limb lies in the same plane as what is left on the body. */
    static final float SLIP_MIN = 0.04F;
    /** The grabber braces over this long: feet apart (radians, forwards and out), hips lower (pixels), the other hand pushing on the body. */
    static final float BRACE_TICKS = 5.0F;
    static final float BRACE_STEP = 0.42F;
    static final float BRACE_SPREAD = 0.08F;
    static final float BRACE_DROP = 0.9F;
    /** Moving this fast (vanilla's walk animation speed), the grabber walks instead of bracing. */
    static final float BRACE_WALK_SPEED = 0.35F;
    /** Where the other hand pushes, tearing an arm (on the chest, towards that shoulder) or a leg (on the hip): pixels, x on the hand's side. */
    static final float BRACE_CHEST_X = 1.2F;
    static final float BRACE_CHEST_Y = 4.5F;
    static final float BRACE_HIP_X = 2.6F;
    static final float BRACE_HIP_Y = 10.0F;
    static final float BRACE_FRONT = -2.4F;
    /** The held body's head thrown back by the pain, and tossed from side to side (radians). */
    static final float AGONY_BACK = 0.5F;
    static final float AGONY_ROLL = 0.3F;
    static final float AGONY_TOSS = 0.16F;
    /** The limb gone, the body sways back from the pull, and what is left of the limb back to rest: damped swings (ticks). */
    static final float SNAP_SWAY_DAMPING = 3.2F;
    static final float SNAP_SWAY_PERIOD = 9.0F;
    static final float STUMP_RETURN_DAMPING = 2.4F;
    static final float STUMP_RETURN_PERIOD = 8.0F;
    /** The body turns its torn side towards the pull, and leans. */
    static final float TENSION_TWIST = 14.0F;
    static final float TENSION_LEAN = 7.0F;
    /** Shaking at the height of the tension (pixels, degrees) and how fast (cycles per tick). */
    static final float SHAKE_PIXELS = 0.35F;
    static final float SHAKE_DEGREES = 2.2F;
    static final float SHAKE_FREQUENCY = 0.62F;
    /** After the snap the hand carries on this far along the pull, then comes back. */
    static final float FOLLOW_THROUGH = 6.5F;
    /** With arms of normal length: already stretched out at the snap, any further would bring the body into the grabber. */
    static final float SHORT_FOLLOW_THROUGH = 1.0F;
    /** A torn-off limb goes on from where the hand had it if it shows up within this long of the snap. */
    static final int HAND_OVER_TICKS = 3;
    /** If the limb has not gone this long after its snap was due, the tear is over all the same. */
    static final float SNAP_WAIT_TICKS = 20.0F;

    // --- Tearing the head off ---

    /** The scene over and the body not let go (word of it late, or it lives on headless), it comes back up in this long. */
    static final int HEAD_RISE_TICKS = 8;

    /** Where the tearing hand's end grips the head (the head's own pixels, the neck at 0): this far over its top. */
    static final float HEAD_GRIP_OVER = 0.8F;
    static final float HEAD_GRIP_Z = 0.0F;
    /** Or by the jaw, when the top is out of reach: with arms of normal length, or a neck higher than this (model pixels). */
    static final float JAW_GRIP_Y = -1.6F;
    static final float JAW_GRIP_Z = -4.7F;
    static final float HIGH_NECK = -6.0F;
    static final float LEG_LENGTH = 12.0F;
    /** The head nods forwards as it is pushed down, is pulled back as the neck strains (radians). */
    static final float HEAD_WINDUP_NOD = 0.15F;
    static final float HEAD_TILT_BACK = 0.4F;
    /** The neck is wrenched round while it holds, further with its crack (radians), easing off (ticks). */
    static final float HEAD_WRENCH = 0.32F;
    static final float HEAD_WRENCH_CRACK = 0.55F;
    static final float HEAD_WRENCH_EASE = 6.0F;
    /** Each time the neck gives, the head slips back by this much (pixels), and the body drops from the pull. */
    static final float HEAD_SLIP_BACK = 0.7F;
    static final float HEAD_BODY_RECOIL = 1.4F;
    /** The body hangs from the head: how far the strain drags it up (pixels). */
    static final float HEAD_BODY_DRAG = 2.0F;
    /** A neck of bone or wood only gives this much before it cracks, and is this far up when it breaks (pixels). */
    static final float NECK_CREAK = 0.5F;
    static final float NECK_CRACK_LIFT = 4.4F;
    /** What is left of the neck's strands draws back this long after the head came off, over as long. */
    static final float NECK_SHREDS_TICKS = 5.0F;
    /** Once off, the head comes back upright over this long, wobbling on the spine (radians, a damped swing). */
    static final float HEAD_SETTLE_TICKS = 5.0F;
    static final float HEAD_WOBBLE = 0.2F;
    static final float HEAD_WOBBLE_PERIOD = 7.0F;
    static final float HEAD_WOBBLE_DAMPING_TICKS = 8.0F;
    /** The spine catching drags the body up, and pulls the head back; popping out, it drops the body (pixels, radians). */
    static final float SPINE_HEAVE = 2.2F;
    static final float SPINE_RECOIL = 1.6F;
    static final float SPINE_STRAIN_NOD = 0.16F;
    /** With arms of normal length, the torn-off head goes this far aside (pixels), out of the grabber's sight, over this long. */
    static final float HEAD_ASIDE = 9.5F;
    static final float HEAD_ASIDE_TICKS = 5.0F;
    /** The spine out, the head sinks in the hand (pixels), over this long. */
    static final float HEAD_SAG = 1.8F;
    static final float HEAD_SAG_TICKS = 4.0F;
    /** Before the throw, the hand swings back over this long, this far away from the throw and down (pixels), the head turning with it (radians). */
    static final float HEAD_SWING_BACK_TICKS = 4.0F;
    static final float HEAD_SWING_BACK = 4.5F;
    static final float HEAD_SWING_BACK_DOWN = 2.0F;
    static final float HEAD_SWING_BACK_ROLL = 0.35F;
    /** The throw: the hand carries on this far the throw's way (pixels). */
    static final float HEAD_FOLLOW_THROUGH = 9.0F;
    /** The grabber turns away with the swing back, then with the throw (degrees). */
    static final float THROW_WIND_TURN = 13.0F;
    static final float THROW_TURN = 18.0F;
    /** After the throw, the hand still shows the head this long if the thrown one has not shown up yet. */
    static final float HEAD_HOLD_WAIT = 20.0F;
    /** Where the other hand pushes the body down: on its shoulder (pixels, x on the hand's side). */
    static final float BRACE_SHOULDER_X = 3.4F;
    static final float BRACE_SHOULDER_Y = 1.6F;
    /** The held body's arms reach up beside its head for the hand (degrees), trembling. */
    static final float CLUTCH_PITCH = -166.0F;
    static final float CLUTCH_SPREAD = -7.0F;
    static final float CLUTCH_TREMBLE = 9.0F;
    /** Limp, the arms and legs still jerk with each heave of the spine (degrees). */
    static final float HEAVE_JERK = 26.0F;
    /** Headless, the body goes limp over this long: the arms drop, only twitching (share of the struggle left). */
    static final float LIMP_TICKS = 6.0F;
    static final float ARM_LIMP_RAISE = -6.0F;
    static final float ARM_LIMP_SPREAD = 14.0F;
    static final float LIMP_TWITCH = 0.35F;

    // --- Splitting the body in half (the timing is the server's) ---

    /** Where the hands' ends take the skull, on each side of it: its half width (4) plus the hand's half thickness (2), and its middle's height. */
    static final float SPLIT_GRIP_SIDE = 6.0F;
    static final float SPLIT_GRIP_Y = -4.5F;
    /** The hands squeeze the skull this much before pulling, and ease off over the first ticks of the tear. */
    static final float SPLIT_SQUEEZE = 0.7F;
    static final float SPLIT_SQUEEZE_TICKS = 6.0F;
    /**
     * How far the top of each half turns away from the other (radians), reached early in the tear: as it
     * runs on down, the same turn spreads over a longer half, whose arc flattens.
     */
    static final float SPLIT_TIP = 1.0F;
    static final float SPLIT_TIP_SHARE = 0.6F;
    /** Held, the halves bend this much further at the height of the strain, and shake (radians). */
    static final float SPLIT_STRAIN_TIP = 0.28F;
    static final float SPLIT_TREMBLE = 0.035F;
    /** Given way, they spring back: a damped swing (radians, ticks). */
    static final float SPLIT_RECOIL = -0.16F;
    static final float SPLIT_RECOIL_DAMPING = 2.5F;
    static final float SPLIT_RECOIL_PERIOD = 4.0F;
    /** The view kicks each time the body gives way (degrees of roll), less as the halves land. */
    static final float SPLIT_CAMERA_GIVE = 1.1F;
    static final float SPLIT_CAMERA_LAND = 0.7F;
    /** Never bent tighter than this radius at the hinge (pixels): the halves' outer sides would fold into themselves. */
    static final float SPLIT_MIN_RADIUS = 5.0F;
    /**
     * Apart, each half falls this far to its side (radians: propped on its arm), one this much after the
     * other, hits the ground after this long, and has straightened to this bend.
     */
    static final float SPLIT_FALL_ANGLE = 1.37F;
    static final float SPLIT_FALL_DELAY = 1.2F;
    static final float SPLIT_IMPACT_TICKS = 7.5F;
    static final float SPLIT_REST_TIP = 0.2F;
    /** The hands let go of the halves over this long once apart. */
    static final float SPLIT_LET_GO_TICKS = 5.0F;
    /** The body goes limp as the tear comes down past the neck (where the hinge is, pixels, and over how far). */
    static final float SPLIT_LIMP_FROM = -2.0F;
    static final float SPLIT_LIMP_OVER = 8.0F;
    /** Limp, the arms make up for this share of their half's turn: they hang down from it. */
    static final float SPLIT_ARM_HANG = 0.85F;
    /** And trail behind it as it swings: this many times what it turned in this long. */
    static final float SPLIT_TRAIL = 0.9F;
    static final float SPLIT_TRAIL_TICKS = 1.5F;
    /** The legs jerk each time the body gives way, and shake against the pull before that (degrees). */
    static final float SPLIT_LEG_JERK = 15.0F;
    static final float SPLIT_LEG_BRACE = 5.0F;
    /** Lying on the ground, an arm is thrown forwards this far (the other half as far back), a leg a little (degrees). */
    static final float SPLIT_ARM_REST = 55.0F;
    static final float SPLIT_LEG_REST = 7.0F;
    /**
     * Straining at the skull, each hand slips once, this long into the tear: it slides up this far
     * (pixels), and takes hold again.
     */
    static final float SPLIT_SLIP_RIGHT = 4.5F;
    static final float SPLIT_SLIP_LEFT = 11.5F;
    static final float SPLIT_SLIP = 2.2F;
    static final float SPLIT_REGRIP_TICKS = 2.5F;
    /** Blood comes out of the front of the body at the tear, this far in front of the cut's middle (pixels). */
    static final float SPLIT_TEAR_FRONT = 2.2F;

    // --- Camera ---

    /** The view shakes this much (degrees of roll) while pulling, kicks at the snap and settles. */
    static final float CAMERA_TENSION_ROLL = 0.35F;
    static final float CAMERA_SNAP_ROLL = 1.6F;
    /** And less each time a limb's joint gives before that. */
    static final float CAMERA_GIVE_ROLL = 0.8F;
    static final float CAMERA_SNAP_TICKS = 8.0F;

    private GrabAnimationTuning() {}
}
