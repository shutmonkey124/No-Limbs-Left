package fr.nolimbsleft.client.corpse;

/** How a headless body gives way, falls and lies (client): times in ticks, angles in radians, sizes in model pixels. */
final class CorpseTuning {

    /** Its trunk this upright (the cosine), a body has legs to give way: for so long, each knee a little more every tick, no two the same. */
    static final double STANDING = 0.6;
    static final int GIVE_WAY_TICKS = 6;
    static final double BUCKLE = 0.035;
    /** Meanwhile its trunk goes one way, this much faster every tick, folds and turns; at most this far from straight back or forwards. */
    static final double LEAN = 0.022;
    static final double SLUMP = 0.016;
    static final double TURN_ASIDE = 0.014;
    static final double LEAN_ASIDE = 1.2;
    /** A body of iron does not fold: it topples over, forwards, pushed so for this long, this much faster every tick: faster, it would hop. */
    static final int TOPPLE_TICKS = 9;
    static final double TOPPLE = 0.014;
    /** It is raised at most this far as it starts, off the ground it leans into (blocks). */
    static final double MOST_LIFT = 0.12;
    /** A trunk on legs turns about its feet as it goes over: this much for a speed of one (radians per block, for a player's size). */
    static final double TIP = 1.2;
    /** A long trunk steeper than this (the sine) is on end; how often it goes over onto its back. */
    static final double ON_END = 0.42;
    static final float ON_BACK_CHANCE = 0.65F;
    /** Its trunk's boxes give this much against each other (radians), and its joints slow their turning by so much (share per tick). */
    static final double TRUNK_GIVE = 0.12;
    static final double TRUNK_DAMPING = 0.5;
    static final double LEG_DAMPING = 0.35;
    /** How often a body falls forwards, when nothing pushes it back. */
    static final float FACE_DOWN_CHANCE = 0.5F;
    /** Its limbs come to where they hang at rest, whatever the pose it died in had done with them, in this long. */
    static final int SETTLE_TICKS = 12;
    /** Moving faster than this from one frame to another, it was put there, not moving. */
    static final double MOST_SPEED = 1.5;
    static final double MOST_SPIN = 0.6;
    /** The speed it had is measured over at least this long. */
    static final float SPEED_TICKS = 1.0F;

    /** Its lowest point sits this far above the ground, outer clothes and armour under it: not in the plane of the ground's top. */
    static final float GROUND_GAP = 0.55F;
    static final float ARMOUR_THICKNESS = 1.3F;

    /**
     * How far each limb is drawn from where it hangs, along the body's depth, on the side that is up (in the order of
     * {@code Limb.LIMBS}): lying flat, a limb turned into the torso or another limb would have its faces in the same plane as theirs. No two of these differ
     * by as much as two of what they are drawn with do (sleeves 0.25, leggings 0.4 and 0.5, boots 0.9, chestplate 1).
     */
    static final float[] LIMB_LIFTS = {0.08F, 0.4F, 0.04F, 0.37F};
    /** The same for a trunk's legs, each this much further than the one before. */
    static final float LEG_LIFT = 0.04F;
    /** Bodies lying across each other are not at the same height either: one of so many, this far apart. */
    static final int BODY_LIFTS = 8;
    static final float BODY_LIFT_STEP = 0.05F;

    /** A blow this hard makes a thud (blocks per tick), and not again for so long. */
    static final double THUD_SPEED = 0.22;
    static final int THUD_EVERY = 12;
    /** Fallen this far, out of the world: gone (blocks). */
    static final double LOST_BELOW = 128.0;

    /** At most this many bodies are kept: beyond, the oldest sink away. */
    static final int MAX_CORPSES = 48;
    /** Where a body was last drawn holds for this long (ticks). */
    static final long LAST_DRAWN_TICKS = 4L;

    private CorpseTuning() {}
}
