package fr.nolimbsleft.limb;

/**
 * Settings of the torn-off limb or head, the same on the server and the clients ({@link SeveredLimb}), and
 * of the spine a torn-off head pulls out with it. Speeds in blocks per tick, angles in radians, sizes in
 * model pixels; how long it lies there is the server's setting ({@code server.ServerConfig}).
 */
public final class LimbTuning {

    // --- Blows struck on what is left of a body ---

    /** How far a player strikes (blocks from the eyes), and how much wider than it is they find it. */
    public static final double BLOW_REACH = 3.0;
    public static final double BLOW_MARGIN = 0.06;
    /** A blow struck too soon after the last keeps this share of its strength, and one struck sprinting has this much more. */
    public static final double BLOW_TIRED = 0.2;
    public static final double BLOW_SPRINTING = 1.4;
    /** A player strikes no more often than this (ticks). */
    public static final int BLOWS_APART = 2;

    private LimbTuning() {}

    /** How far down a torso its waist is, where a dead body folds (share of its height). */
    public static final float WAIST = 7.0F / 12.0F;

    // --- Thrown off the body ---

    /** Away from the body, from the shoulder or hip it was torn from. */
    public static final double THROW_SPEED = 0.2;
    /** Upwards, so that it flies a little before falling. */
    public static final double THROW_UP = 0.2;
    /** Random part added to each axis (plus or minus). */
    public static final double THROW_SPREAD = 0.05;
    /** Share of the player's own motion the limb keeps. */
    public static final double CARRIED_MOTION = 0.8;

    // --- Flight, landing and rest (the physics are the ragdolls': ragdoll.RagdollTuning) ---

    /** It keeps this far from what it touches (model pixels): the outer layer over the skin, a head's hat. */
    public static final float LIMB_GAP = 0.25F;
    public static final float HEAD_GAP = 0.5F;
    /** A baby's head, against its body's size. */
    public static final double BABY_HEAD = 1.5;
    /** Spin it is thrown off with, radians per tick. */
    public static final float MIN_SPIN = 0.3F;
    public static final float MAX_SPIN = 0.6F;
    /** Nobody pushes it for this long after it is torn off (ticks): it comes out of their own body, or hand. */
    public static final int PUSH_GRACE = 6;
    /** Walked into at least this fast (blocks per tick), it goes: as the ragdolls have it. */
    public static final double KICK_SPEED = 0.03;
    /** The fastest a player pushes it, on the server: a late packet brings two ticks' way at once, and a cheat any. */
    public static final double MAX_PUSH_SPEED = 0.36;
    public static final double MOVED_AFAR = 3.0;
    /** A head whose neck points this much up or down (cosine) tips over, its spine pulling it this many times as hard as its weight holds it. */
    public static final double TIP_UPRIGHT = 0.72;
    public static final double TIP = 1.3;
    /** How fast what hangs from it follows its motion (share per tick). */
    public static final double DRIFT_FOLLOW = 0.4;

    // --- The clients keeping to the server's ---

    /** While it moves, the server tells where it is this often (ticks), and more often while someone kicks it. */
    public static final int SYNC_TICKS = 5;
    public static final int KICKED_SYNC_TICKS = 2;
    /** Not pushed for this long, being pushed again is a new kick. */
    public static final int KICK_APART = 4;
    /** The server's place and the client's own this near (blocks, radians) are the same: nothing is put right. */
    public static final double SAME_PLACE = 0.02;
    public static final double SAME_ANGLE = 0.06;
    /** A client waits this long (ticks) for the server to see its own player's kick, before it does as the server says. */
    public static final int KICK_WAIT = 20;
    /** Ahead of the server by at most this (ticks), a client goes over what it did since again, from where the server says it was. */
    public static final int MAX_REPLAY = 12;
    /** What is put right is drawn as a gap that closes: the share of it left after a tick. Further than this (blocks), it is not closed but jumped. */
    public static final double CORRECTION_KEPT = 0.78;
    public static final double MAX_CORRECTION = 6.0;

    // --- A head: thrown off the body by the limb command (pulled off by a grabber, see grab.GrabTuning) ---

    /** Up out of the neck, faster than a limb: the spine whips out after it. */
    public static final double HEAD_THROW_UP = 0.38;
    /** Sideways, a random direction. */
    public static final double HEAD_THROW_SIDE = 0.12;

    // --- The spine that comes out with the head ---

    /** Vertebrae from the skull down to the pelvis, and the distance from one to the next. */
    public static final int SPINE_VERTEBRAE = 12;
    public static final float SPINE_PITCH = 1.15F;
    /** The spine runs this far towards the back from the middle of the neck and torso. */
    public static final float SPINE_DEPTH = 0.5F;

    // --- Going away ---

    /** Ticks it takes to sink into the ground at the end of its time. */
    public static final int SINK_TICKS = 60;
    /** Ticks over which it loses its colour before the end. */
    public static final float DECAY_TICKS = 300.0F;
    /** How deep it sinks, blocks (deeper than it is thick). */
    public static final float SINK_DEPTH = 0.3F;
}
