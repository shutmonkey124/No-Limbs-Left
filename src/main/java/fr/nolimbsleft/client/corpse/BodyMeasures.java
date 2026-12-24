package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.limb.Limb;

/**
 * The boxes a body's own model is made of, at rest, in its space (model pixels: x to the body's left, y down, z to its back).
 *
 * @param torso      its torso's box: x0, y0, z0, x1, y1, z1
 * @param torsoPivot where its torso hangs from
 * @param waist      how high it folds
 * @param limbs      each limb's box ({@link Limb#LIMBS}), from where it hangs, as {@code torso}
 * @param pivots     where each limb hangs from
 * @param joints     how far down from there it bends
 */
record BodyMeasures(float[] torso, float[] torsoPivot, float waist, float[][] limbs, float[][] pivots, float[] joints) {

    /** A player's body, with wide arms: for a body never drawn. */
    static BodyMeasures player() {
        int count = Limb.LIMBS.size();
        float[][] limbs = new float[count][];
        float[][] pivots = new float[count][];
        float[] joints = new float[count];
        for (Limb limb : Limb.LIMBS) {
            int i = limb.ordinal();
            float x = limb.axisX(false);
            limbs[i] = new float[] {x - 2.0F, limb.topY(), -2.0F, x + 2.0F, limb.topY() + 12.0F, 2.0F};
            pivots[i] = new float[] {limb.pivot().x(), limb.pivot().y(), limb.pivot().z()};
            joints[i] = limb.jointY();
        }
        return new BodyMeasures(new float[] {-4.0F, 0.0F, -2.0F, 4.0F, 12.0F, 2.0F}, new float[3], 7.0F, limbs, pivots, joints);
    }
}
