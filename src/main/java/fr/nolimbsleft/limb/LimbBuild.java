package fr.nolimbsleft.limb;

/**
 * How thick and long a body's limbs and head are (model pixels), for the physics of what is torn off it ({@link LimbRagdoll}),
 * on both sides: the models themselves are known to the clients only, which draw the piece resting on what they
 * really see of it ({@code client.gore.SeveredLimbDrawing}).
 */
public enum LimbBuild {
    /** Players, and most mobs. */
    PLAYER(4.0F, 12.0F, 12.0F, 8.0F),
    SKELETON(2.0F, 12.0F, 12.0F, 8.0F),
    ENDERMAN(2.0F, 30.0F, 30.0F, 8.0F),
    ARMOR_STAND(2.0F, 12.0F, 11.0F, 2.0F),
    GOLEM(8.0F, 10.0F, GolemBody.DENSITY, GolemBody.ARM, GolemBody.LEG),
    SPIDER(2.0F, 16.0F, 16.0F, 8.0F),
    // Append only: the ordinal travels with the severed entity.
    WARDEN(16.0F, 16.0F, 1.0F, new Box(8, 8, 0, 28), new Box(6, 6, 0, 13));

    /** Length of a player's limb. */
    private static final float PLAYER_LENGTH = 12.0F;
    /** Height of a head's middle, down from the neck. */
    static final float HEAD_MIDDLE = -4.0F;

    /**
     * An arm's or a leg's box: how wide and deep it is, how far above its pivot (up is negative) it begins, and how long it is.
     */
    record Box(float width, float depth, float top, float length) {}

    private final float headWidth;
    private final float headHeight;
    private final float density;
    private final Box arm;
    private final Box leg;

    LimbBuild(float thickness, float armLength, float legLength, float headWidth) {
        this(headWidth, 8.0F, 1.0F, new Box(thickness, thickness, Limb.RIGHT_ARM.topY(), armLength),
                new Box(thickness, thickness, Limb.RIGHT_LEG.topY(), legLength));
    }

    /** {@code density}: how many times as heavy as flesh. */
    LimbBuild(float headWidth, float headHeight, float density, Box arm, Box leg) {
        this.headWidth = headWidth;
        this.headHeight = headHeight;
        this.density = density;
        this.arm = arm;
        this.leg = leg;
    }

    public static LimbBuild byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : PLAYER;
    }

    Box box(Limb limb) {
        return limb.isArm() ? arm : leg;
    }

    float headWidth() {
        return headWidth;
    }

    float headDepth() {
        return this == WARDEN ? 10.0F : headWidth;
    }

    float headHeight() {
        return headHeight;
    }

    /** Height of the head's middle, down from the neck. */
    public float headMiddle() {
        return -headHeight / 2.0F;
    }

    /** How many times as heavy as flesh it is. */
    public float density() {
        return density;
    }

    private float length(Limb limb) {
        return box(limb).length();
    }

    /** Heights down from the shoulder or hip pivot: where {@code limb} is torn off, bends and ends. */
    public float tearY(Limb limb) {
        return box(limb).top() + (limb.tearY() - limb.topY()) * Math.min(1.0F, length(limb) / PLAYER_LENGTH);
    }

    /** The height of a torn-off limb's place ({@link LimbState#place}): its joint, or the middle of one that does not bend, or of a head. */
    public float placeY(Limb limb, boolean bends) {
        return limb.isHead() ? headMiddle() : bends ? jointY(limb) : (tearY(limb) + endY(limb)) / 2.0F;
    }

    float jointY(Limb limb) {
        return box(limb).top() + (limb.jointY() - limb.topY()) * length(limb) / PLAYER_LENGTH;
    }

    float endY(Limb limb) {
        return box(limb).top() + length(limb);
    }
}
