package fr.nolimbsleft.client.camera;

/**
 * Settings of the victim's camera ({@link VictimCamera}). Distances in blocks, angles in degrees, times
 * in client ticks.
 */
public final class CameraTuning {

    /** How far from the scene the camera stands, at most (pulled in by the blocks around). */
    public static final double DISTANCE = 3.6;
    /** How far above the scene's level it looks down from. */
    public static final double ELEVATION = 12.0;
    /** How far round from the grabber's side towards the victim's face. */
    public static final double SIDE_ANGLE = 15.0;
    /** What it looks at, this much above the middle between the grabber's eyes and the victim's. */
    public static final double TARGET_RAISE = 0.2;
    /** While a neck tears, it comes this much closer (share of the way), looking lower, at the neck; then back out with the head. */
    public static final double CLOSER = 0.3;
    public static final double CLOSE_LOWER = 0.2;
    /** The camera keeps this far from the blocks, as vanilla's third person does. */
    public static final double WALL_MARGIN = 0.1;

    /** How long the camera takes to leave the eyes for its place, and to come back. */
    public static final int TRANSITION_TICKS = 12;
    /** How far from the eyes the way out starts: outside the head, never seen from inside. */
    public static final double HEAD_CLEARANCE = 0.45;
    /** How quickly the camera turns with the grabber (share of the way each tick). */
    public static final float FOLLOW_TURN = 0.2F;
    /** Once the scene is over without the head, how long the camera waits for the death the server sends before coming back. */
    public static final int DEATH_WAIT_TICKS = 20;

    private CameraTuning() {}
}
