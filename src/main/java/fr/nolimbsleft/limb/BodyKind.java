package fr.nolimbsleft.limb;

/**
 * What a body that can lose its limbs is made of ({@link LimbBodies#kind}): what its wounds show, what a
 * tear sounds like, and what losing its head does. Common: the server decides the deaths, the clients
 * draw and play the rest; a torn-off limb carries its body's kind ({@link SeveredLimb#bodyKind}).
 */
public enum BodyKind {
    /** Players, zombies, piglins, illagers, endermen: they bleed, and a torn-off head pulls the spine out. */
    FLESH(true, true, true, true),
    /** Skeletons, bone through and through: no blood, broken bone and bone shards; the head pulls the spine out. */
    BONE(false, true, true, true),
    /** Armour stands, wooden sticks: splinters, no spine, nothing to kill. */
    WOOD(false, false, false, false),
    /** Iron golems: plates over a cast core, stiff and heavy; nothing runs out of them, but losing the head puts out what moves them. */
    IRON(false, true, false, false),
    /** Spiders: a brittle shell, pale flesh in it and dark green blood; no bone, no spine, legs that do not go limp. */
    CHITIN(true, true, false, false),
    /** Creepers, a leafy husk full of gunpowder: it stretches and tears, but powder pours out of it; no spine. */
    POWDER(false, true, false, false);

    private final boolean bleeds;
    private final boolean alive;
    private final boolean spine;
    private final boolean bends;

    BodyKind(boolean bleeds, boolean alive, boolean spine, boolean bends) {
        this.bleeds = bleeds;
        this.alive = alive;
        this.spine = spine;
        this.bends = bends;
    }

    /** Whether its wounds are flesh: blood, bone and sinew (with the client's gore setting on). */
    public boolean bleeds() {
        return bleeds;
    }

    /** Whether it lives, so dies without its head (players aside: {@code api.LimbRules}). */
    public boolean isAlive() {
        return alive;
    }

    /** Whether its head comes off with a spine to pull out. */
    public boolean hasSpine() {
        return spine;
    }

    /** Whether its limbs have elbows and knees that give, and its trunk a waist, once it is limp. */
    public boolean bends() {
        return bends;
    }

    /** Whether it is soft inside: it tears, shreds hanging, where bone and wood crack. */
    public boolean isSoft() {
        return this == FLESH || this == CHITIN;
    }

    /** Whether it stretches before it tears, soft inside or not. */
    public boolean stretches() {
        return isSoft() || this == POWDER;
    }
}
