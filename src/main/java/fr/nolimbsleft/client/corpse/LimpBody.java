package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.ragdoll.Ragdoll;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * What a {@link Corpse} asks of the boxes a dead body falls as, however it is built: like a player ({@link HumanoidBody}), or a
 * trunk on legs ({@link LeggedBody}). {@code partial}: how far through the {@link #ragdoll}'s last tick. World coordinates, in blocks.
 */
interface LimpBody {

    Ragdoll ragdoll();

    /** Just before each tick of the {@link #ragdoll}: nothing holds the body up any more. */
    void giveWay();

    /** Just after each of them. */
    void ticked();

    /** Where the body's model stands, between its soles; the model's turn left in {@code turn}. */
    Vector3d feet(double partial, Quaternionf turn);

    /** How each part of the model is turned and placed in it; {@code settled}: how far it is from the pose it died in to its own (0 to 1). */
    void pose(BodyPose drawn, double partial, float settled);

    /** Under the middle of its trunk. */
    Vector3d place(double partial);

    /** A place in the model at rest (model pixels), on its trunk. */
    Vector3d toWorld(double x, double y, double z, double partial);

    /** The height of what its trunk lies on. */
    double ground(double partial);

    /** How far its boxes reach around their middles, for its size. */
    double reach();
}
