package fr.nolimbsleft.limb;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * How a body that can lose its limbs is built ({@link LimbBodies#plan}), on both sides: which of its parts can be torn off, how it
 * is held, and whether it can be split in half. {@link Limb} names the parts of every plan, each plan saying which of its own
 * they are.
 */
public enum BodyPlan {
    /** Built like a player: a head, two arms, two legs. Lifted. */
    HUMANOID(EnumSet.allOf(Limb.class), Hold.LIFTED, true),
    /** An iron golem: the same parts, but far too heavy to lift; the grabber climbs on it. */
    GOLEM(EnumSet.allOf(Limb.class), Hold.CLIMBED, false),
    /**
     * A spider: each limb is a pair of neighbouring legs on one side, {@link Limb#RIGHT_ARM} and {@link Limb#LEFT_ARM} the two
     * front ones, {@link Limb#RIGHT_LEG} and {@link Limb#LEFT_LEG} the two hind ones.
     */
    SPIDER(EnumSet.allOf(Limb.class), Hold.LIFTED, false),
    /** A creeper: only its head comes off. Its feet keep the names of limbs (front: arms, hind: legs), for its model alone. */
    CREEPER(EnumSet.of(Limb.HEAD), Hold.LIFTED, false);

    /** How a grabber holds a body. */
    public enum Hold {
        /** Off the ground, in front of them, riding them. */
        LIFTED,
        /** It stays on its feet: the grabber hangs on to it. */
        CLIMBED
    }

    private final Set<Limb> tearable;
    private final Hold hold;
    private final boolean splits;

    BodyPlan(EnumSet<Limb> tearable, Hold hold, boolean splits) {
        this.tearable = Collections.unmodifiableSet(tearable);
        this.hold = hold;
        this.splits = splits;
    }

    /** The parts that can be torn off. */
    public Set<Limb> tearable() {
        return tearable;
    }

    public boolean canTear(Limb limb) {
        return tearable.contains(limb);
    }

    public Hold hold() {
        return hold;
    }

    /** Whether a grabber can split it in half. */
    public boolean splits() {
        return splits;
    }
}
