package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.Limb;

/**
 * The boxes a trunk on legs is made of, at rest, in its model's space (model pixels: x to the body's left, y down, z to its back).
 *
 * @param trunk the boxes of its trunk, stiff together: first the one its legs hang from, and its head
 * @param legs  its legs, a box each
 * @param limbs which {@link Limb} each leg goes with once torn off, null for one that stays
 */
record LeggedMeasures(Piece[] trunk, Piece[] legs, Limb[] limbs) {

    /**
     * A part of the model.
     *
     * @param box   x0, y0, z0, x1, y1, z1, from its pivot
     * @param pivot where it hangs from
     */
    record Piece(float[] box, float[] pivot) {

        double middle(int axis) {
            return (box[axis] + box[3 + axis]) / 2.0;
        }

        double half(int axis) {
            return (box[3 + axis] - box[axis]) / 2.0;
        }
    }

    int parts() {
        return trunk.length + legs.length;
    }

    /** The trunk's boxes, then the legs. */
    Piece part(int i) {
        return i < trunk.length ? trunk[i] : legs[i - trunk.length];
    }
}
