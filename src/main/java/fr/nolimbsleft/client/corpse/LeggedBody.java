package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.ragdoll.Ragdoll;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** A dead trunk on legs, for its {@link Corpse}: its {@link LeggedRagdoll}, read as its model is posed. */
final class LeggedBody implements LimpBody {

    private final LeggedRagdoll boxes;
    private final LeggedMeasures measures;
    private final BodyPose start;
    private final double pixel;
    /** From its lowest corner to the ground (model pixels). */
    private final double gap;
    private final double reach;

    LeggedBody(LeggedRagdoll boxes, LeggedMeasures measures, BodyPose start, double pixel, double gap) {
        this.boxes = boxes;
        this.measures = measures;
        this.start = start;
        this.pixel = pixel;
        this.gap = gap;
        double widest = 0.0;
        for (LeggedMeasures.Piece piece : measures.trunk()) for (int axis = 0; axis < 3; axis++) widest = Math.max(widest, piece.half(axis));
        this.reach = widest * pixel;
    }

    @Override
    public Ragdoll ragdoll() {
        return boxes.ragdoll;
    }

    @Override
    public void giveWay() {
        boxes.giveWay();
    }

    @Override
    public void ticked() {}

    @Override
    public Vector3d feet(double partial, Quaternionf turn) {
        return boxes.feet(partial, turn);
    }

    @Override
    public void pose(BodyPose drawn, double partial, float settled) {
        int parts = measures.parts();
        drawn.fit(parts + 1);
        // What it has lost, and its neck, go back to rest.
        for (int i = 0; i <= parts; i++) {
            if (i == parts || boxes.boxes[i] == null) drawn.loosen(i, start, 1.0F - settled);
            else drawn.turnPart(i, boxes.partTurn(i, partial));
            if (i >= parts) continue;
            drawn.pivots[i] = measures.part(i).pivot();
            drawn.depths[i] = i < measures.trunk().length ? 0.0F : CorpseTuning.LEG_LIFT * (i - measures.trunk().length) * settled;
        }
    }

    @Override
    public Vector3d place(double partial) {
        Vector3d place = boxes.boxes[0].position(partial, new Vector3d());
        place.y = boxes.lowest(partial);
        return place;
    }

    @Override
    public Vector3d toWorld(double x, double y, double z, double partial) {
        return boxes.toWorld(x, y, z, partial);
    }

    @Override
    public double ground(double partial) {
        return boxes.lowest(partial) - gap * pixel;
    }

    @Override
    public double reach() {
        return reach;
    }
}
