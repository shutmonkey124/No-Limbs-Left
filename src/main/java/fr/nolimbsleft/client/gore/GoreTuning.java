package fr.nolimbsleft.client.gore;

/**
 * Every setting of what a client shows when a limb or the head is torn off ({@link TearEffects}, {@link Blood},
 * {@link TornMesh}; the spine's own are in {@link SpineTuning}). Distances in blocks, speeds in blocks per tick, times in ticks unless named
 * otherwise; geometry of the torn ends in model pixels.
 */
public final class GoreTuning {

    private GoreTuning() {}

    // --- The torn end (TornMesh, model pixels) ---

    /** Texels of the gore texture per model pixel: twice the skin's, a little finer than the body. */
    public static final float GORE_TEXELS_PER_PIXEL = 2.0F;
    /** How far the skin's torn edge strays from the tear's height, up or down. */
    public static final float SKIN_JAG = 1.0F;
    /** Flaps of skin curling out from the edge: how many, and how long. */
    public static final int SKIN_FLAPS = 3;
    public static final float FLAP_MIN = 1.0F;
    public static final float FLAP_MAX = 2.0F;
    /** Tatters of cloth hanging from the outer layer: the chance of one on each side, and how long. */
    public static final float TATTERS = 0.55F;
    public static final float TATTER_MIN = 1.25F;
    public static final float TATTER_MAX = 2.75F;
    /** How far back from the tear blood soaks the skin and the cloth, how often it runs further, and by how much. */
    public static final float SOAK = 1.25F;
    public static final float SOAK_RUNS = 0.18F;
    public static final float SOAK_RUN = 3.0F;
    /** What soaked skin and cloth are multiplied by (RGB): near the tear, and at the soak's front. */
    public static final int STAIN_DEEP = 0xA83A34;
    public static final int STAIN_LIGHT = 0xD28A80;
    /** The same for a body under a shell ({@link BloodLook#ICHOR}). */
    public static final int ICHOR_DEEP = 0x6A9C78;
    public static final int ICHOR_LIGHT = 0xA6CCAE;
    /** How much of the skin's inside has no fat (-1: none, 1: all). */
    public static final float FAT_GAPS = 0.05F;
    /** What lies deep in the wound is darker: per pixel its neighbours stand over it, at most this much; and the foot of what stands out. */
    public static final float DEPTH_SHADE = 0.42F;
    public static final float DEPTH_SHADE_MAX = 0.5F;
    public static final float FOOT_SHADE = 0.68F;
    /** Band of raw, bloody skin along the torn edge. */
    public static final float WOUND_EDGE = 0.5F;
    /** How far the cloth's edge strays from the skin's (it tears elsewhere). */
    public static final float SLEEVE_JAG = 1.25F;
    /** Flesh bulges past the skin's edge by up to this much... */
    public static final float FLESH_BULGE = 1.0F;
    /** ...and some of its bundles even further; how wide the grooves between them are (half pixels). */
    public static final float BUNDLE_EXTRA = 0.25F;
    /** How dark the flesh is, so that the bone and the skin's edge read first. */
    public static final float MUSCLE_SHADE = 0.82F;
    public static final float GROOVE = 0.7F;
    /** The bone: its side (an arm's is thinner), and how far it sticks out past the skin's edge. */
    public static final float BONE_SIDE_ARM = 1.25F;
    public static final float BONE_SIDE_LEG = 1.5F;
    public static final float BONE_OUT_MIN = 2.25F;
    public static final float BONE_OUT_MAX = 2.75F;
    /** How slanted the break is, and how deep the marrow lies in it. */
    public static final float BONE_SLANT = 0.45F;
    public static final float MARROW_DEPTH = 0.3F;
    /** Share of the arms and legs that come out of their joint rather than break; the neck of the bone before its ball, and the ball's socket. */
    public static final float ARM_OUT_OF_JOINT = 0.0F;
    public static final float LEG_OUT_OF_JOINT = 0.35F;
    public static final float JOINT_NECK = 0.7F;
    /** The ball: its radius, and how many small blocks across. */
    public static final float JOINT_BALL = 1.0F;
    public static final int BALL_BLOCKS = 5;
    public static final float SOCKET_RADIUS = 1.1F;
    public static final float SOCKET_LIP = 1.45F;
    public static final float SOCKET_DEPTH = 1.5F;
    /** Tendons that hang and sway, besides the vessels and the sheets of tissue. */
    public static final int TENDONS = 1;
    /** How they move: never quite still, trailing what they hang from (a severed limb's speed, a body's swing); off the ground they lie on (model pixels). */
    public static final float STRAND_IDLE = 0.09F;
    public static final float STRAND_DRAG = 3.5F;
    public static final float STRAND_SWING = 0.7F;
    public static final float STRAND_LIFT = 0.1F;
    /** Strands of sinew standing out, and how far past the flesh. */
    public static final int SINEWS = 1;
    public static final float SINEW_OUT_MIN = 0.75F;
    public static final float SINEW_OUT_MAX = 1.75F;
    /** Lumps of flesh stuck on the edge, overhanging it. */
    public static final int CHUNKS = 2;
    public static final float CHUNK_MIN = 0.75F;
    public static final float CHUNK_MAX = 1.25F;

    // --- A broken bone or stick (TornMesh, model pixels): a skeleton's limb, an armour stand's ---

    /** The bone's edge: how ragged, how slanted, its points, and how deep it is hollow. */
    public static final float SNAP_JAG = 0.75F;
    public static final float SNAP_SLANT = 0.75F;
    public static final int BONE_POINTS = 2;
    public static final float MARROW_HOLLOW = 1.5F;
    /** The wood's: how uneven its splinters are, the share of long ones, and how long. */
    public static final float SPLINTER_JAG = 1.0F;
    public static final float LONG_SPLINTERS = 0.25F;
    public static final float LONG_SPLINTER = 2.5F;
    /** Cracks running back from the break: the chance of one on each side, how long, how dark. */
    public static final float CRACKS = 0.7F;
    public static final float CRACK_LENGTH = 3.5F;
    public static final float CRACK_SHADE = 0.5F;

    // --- Far away (TornMesh.seenFrom) ---

    /** Beyond this (blocks, for a player's size) a piece is drawn in fewer faces, and whole again nearer than that. */
    public static final float COARSE_FROM = 13.5F;
    public static final float COARSE_BACK_AT = 12.0F;

    // --- The torn neck (TornMesh, model pixels) ---

    /** The neck: 4 pixels across, in the middle of the torso's top. */
    public static final float NECK_WIDTH = 4.0F;
    /** How high the collar of neck left on the torso stands (its ragged edge strays half as much as a limb's). */
    public static final float NECK_STUMP = 1.5F;
    public static final float NECK_JAG = 0.5F;
    /** A creeper's skin torn round its neck, more ragged; how far the powder has sunk in it. */
    public static final float HUSK_JAG = 1.0F;
    public static final float POWDER_SUNK = 0.75F;
    /** The hole the spine left in the collar has its floor this high: above the torso's outer layer, which would hide it. */
    public static final float NECK_HOLE_FLOOR = 0.35F;
    /** Under a torn-off head, the neck starts this far inside the head, and the spine's socket is this deep. */
    public static final float NECK_INSIDE = 0.5F;
    public static final float NECK_SOCKET = 0.5F;

    // --- The stump on the body (mc26.Stumps, model pixels) ---

    /** Share of the missing limb's swing a stump still follows. */
    public static final float STUMP_SWING = 0.25F;
    /** Blood run down the torso under a torn arm: off the skin by, wide, long. */
    public static final float RUN_LIFT = 0.3F;
    public static final float RUN_WIDTH = 3.5F;
    public static final float RUN_LENGTH = 6.5F;

    // --- The tear (TearEffects) ---

    /** Drops in the first burst, and their speed out of the wound. */
    public static final int BURST_DROPS = 70;
    /** Out of a spider's leg. */
    public static final int THIN_BURST_DROPS = 34;
    public static final double BURST_SPEED_MIN = 0.12;
    public static final double BURST_SPEED_MAX = 0.42;
    /** Spread of the burst around its direction (radians). */
    public static final double BURST_CONE = 0.9;
    /** Bits of flesh in the burst, which stay where they land. */
    public static final int BURST_BITS = 5;
    /** A bone or a stick that breaks instead: shards out of the break, their speed along its way, and their spread. */
    public static final int SHARDS = 14;
    public static final double SHARD_SPEED = 0.12;
    public static final double SHARD_SPREAD = 0.18;
    /** An iron golem's plates torn open: how far their edge strays, how deep it is dark behind them, how far the broken core stands out (model pixels). */
    public static final float IRON_JAG = 0.9F;
    public static final float IRON_NECK_JAG = 0.5F;
    public static final float IRON_TONGUE = 1.5F;
    public static final float IRON_HOLLOW = 2.5F;
    public static final float IRON_CORE_OUT = 1.0F;
    /** How wide its core is, of the limb; how much of it is cracks. */
    public static final float IRON_CORE_SHARE = 0.5F;
    public static final float IRON_CORE_CRACKS = 0.42F;
    /** Plates bent out of the tear: how many, how long; and vines hanging from it. */
    public static final int IRON_FLAPS = 4;
    public static final float IRON_FLAP_MIN = 1.0F;
    public static final float IRON_FLAP_MAX = 2.25F;
    public static final int VINES = 2;
    public static final float VINE_MIN = 2.0F;
    public static final float VINE_MAX = 4.0F;
    public static final float IRON_NECK_WIDTH = 5.0F;
    /** What moves it glows in its core this brightly (block light), and pulses this slowly (ticks); put out, only this much of its colour is left. */
    public static final int EMBER_LIGHT = 13;
    public static final float EMBER_PERIOD = 38.0F;
    public static final float EMBER_OUT = 0.22F;
    /** Iron's sparks, faster. */
    public static final double SPARK_SPEED = 0.35;
    public static final double SPARK_SPREAD = 0.7;
    /** The body's jolt: lean away from the wound, then sway back (degrees, a damped swing). */
    public static final float JOLT_ROLL_DEGREES = 16.0F;
    public static final float JOLT_PITCH_DEGREES = 7.0F;
    public static final float JOLT_DAMPING_TICKS = 4.0F;
    public static final float JOLT_PERIOD_TICKS = 9.0F;
    public static final int JOLT_TICKS = 16;
    /** Height of the body's pivot for the jolt: the hips (blocks). */
    public static final float JOLT_PIVOT_HEIGHT = 0.7F;

    // --- Bleeding afterwards (Blood) ---

    /** Spurts with each heartbeat, weaker each time, for this long. */
    public static final int SPURT_TICKS = 70;
    public static final int HEARTBEAT_TICKS = 11;
    public static final int SPURT_DROPS = 12;
    public static final double SPURT_SPEED = 0.22;
    /** The heart beats half as fast after this long. */
    public static final float HEART_SLOWS_TICKS = 110.0F;
    /** Drips are likelier just after a beat, for this long, by this much; and less between beats. */
    public static final int PULSE_TICKS = 4;
    public static final float PULSE_DRIPS = 1.6F;
    public static final float BETWEEN_DRIPS = 0.25F;
    /** Then dripping, slower and slower, until this long after the tear. */
    public static final int DRIP_TICKS = 200;
    /** Chance of a drop per tick when dripping starts. */
    public static final float DRIP_CHANCE = 0.5F;
    /** A torn-off limb leaves a trail while it moves, during this long after it was thrown. */
    public static final int TRAIL_TICKS = 120;
    public static final float TRAIL_CHANCE = 0.6F;
    /** It feeds the pool under it every so often, and smears the ground when its torn end is dragged further than this in a tick (blocks). */
    public static final int SEVERED_POOL_TICKS = 5;
    public static final double SMEAR_STEP = 0.02;
    public static final float SMEAR_WIDTH = 0.2F;

    // --- Drops and splatters (Blood) ---

    public static final double DROP_GRAVITY = 0.045;
    public static final double DROP_DRAG = 0.985;
    /** A drop's size (blocks, a cube). */
    public static final float DROP_MIN = 0.016F;
    public static final float DROP_MAX = 0.048F;
    /** A drop is drawn longer by this much per block per tick, at most this many times its size; its tail only this near (blocks). */
    public static final float DROP_STRETCH = 4.5F;
    public static final float DROP_STRETCH_MAX = 1.5F;
    public static final double DROP_TAIL_DISTANCE = 16.0;
    /** A drop still flying after this long is dropped. */
    public static final int DROP_LIFE = 160;
    /** The splatter a drop leaves is this many times its size, a little more the faster it lands. */
    public static final float SPLAT_SCALE = 7.0F;
    public static final float SPLAT_SPEED_SCALE = 6.0F;
    public static final float SPLAT_MAX = 0.6F;
    /** Landing at a slant (share of its speed along the face) and this fast along it, a drop leaves a streak; faster than this, a fine spray. */
    public static final double STREAK_SLANT = 0.6;
    public static final double STREAK_SPEED = 0.1;
    public static final double SPRAY_SPEED = 0.3;
    /** Drips down a wall, from splatters at least this big: how often, how long (blocks), how wide, how slowly (ticks). */
    public static final float RUN_FROM = 0.16F;
    public static final float RUN_CHANCE = 0.5F;
    public static final float RUN_MIN = 0.2F;
    public static final float RUN_MAX = 1.1F;
    public static final float RUN_DRIP_WIDTH = 0.12F;
    public static final float RUN_TICKS = 45.0F;
    /** Pools: how wide (blocks) for one drop, growing as the root of their number, at most this; how fast they spread (share per tick); how near a drop joins one. */
    public static final float POOL_SCALE = 0.17F;
    public static final float POOL_MAX = 1.4F;
    public static final float POOL_SPREAD = 0.035F;
    public static final double POOL_JOIN = 0.18;
    /** Blood stays fresh this long, then dries over that long (seconds). */
    public static final float WET_SECONDS = 8.0F;
    public static final float DRY_SECONDS = 25.0F;
    /** How long splatters and bits of flesh stay, then how long they take to fade, seconds. */
    public static final int SPLAT_SECONDS = 40;
    public static final int SPLAT_FADE_SECONDS = 8;
    /** Bits of flesh bounce this much off what they hit. */
    public static final double BIT_BOUNCE = 0.3;
    /** At most this many drops flying and splatters lying: the oldest go first. */
    public static final int MAX_DROPS = 900;
    public static final int MAX_SPLATTERS = 500;
    public static final int MAX_RUNS = 80;
    public static final int MAX_POOLS = 48;
    /** Splatters are only made, and drawn, this close to the camera (blocks). */
    public static final double DRAW_DISTANCE = 64.0;

    /**
     * How often blood on blocks checks the block is still there (ticks), and how far off its face a
     * splatter (or a bit) is when it falls off one that went (blocks).
     */
    public static final int SUPPORT_CHECK_TICKS = 4;
    public static final double FALLEN_OFF = 0.02;

    // --- A body split in half, on the ground ---

    /** How long its halves lie there (ticks), sinking into the ground at the end, how long and how deep (blocks). */
    public static final int SPLIT_REMAINS_TICKS = 1200;
    public static final float SPLIT_SINK_TICKS = 40.0F;
    public static final float SPLIT_SINK_DEPTH = 0.45F;
    /** Blood spreads under each: more of it this often, for this long (ticks), this many drops' worth, this far around the cut at the end (blocks). */
    public static final int SPLIT_POOL_EVERY = 7;
    public static final int SPLIT_POOL_TICKS = 130;
    public static final float SPLIT_POOL_MIN = 1.2F;
    public static final float SPLIT_POOL_MAX = 3.0F;
    public static final float SPLIT_POOL_REACH = 0.42F;
}
