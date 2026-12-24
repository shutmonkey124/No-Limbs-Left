package fr.nolimbsleft.ragdoll;

/**
 * The joints of a body built like a player, with how far each goes. Every box at rest has the body's axes (+x its
 * right, +y up, +z its back); the boxes are placed first, the joint is given where it is then (world). The child comes last.
 */
public final class BodyJoints {

    private BodyJoints() {}

    /** The forearm bends forward: {@link Joint#bend} from 0 up. */
    public static Joint elbow(Ragdoll ragdoll, RigidBox upperArm, RigidBox forearm, double x, double y, double z) {
        return ragdoll.join(upperArm, forearm, x, y, z).hinge(0.0, RagdollTuning.ELBOW_MAX, RagdollTuning.LIMB_DAMPING)
                .rest(RagdollTuning.ELBOW_REST, RagdollTuning.REST_PULL);
    }

    /** The shin bends backward: {@link Joint#bend} from 0 down. */
    public static Joint knee(Ragdoll ragdoll, RigidBox thigh, RigidBox shin, double x, double y, double z) {
        return ragdoll.join(thigh, shin, x, y, z).hinge(-RagdollTuning.KNEE_MAX, 0.0, RagdollTuning.LIMB_DAMPING)
                .rest(-RagdollTuning.KNEE_REST, RagdollTuning.REST_PULL);
    }

    public static Joint shoulder(Ragdoll ragdoll, RigidBox chest, RigidBox upperArm, boolean right, double x, double y, double z) {
        return ragdoll.join(chest, upperArm, x, y, z).cone(right ? 0.65 : -0.65, -0.5, -0.55, -1.0,
                RagdollTuning.SHOULDER_CONE, RagdollTuning.SHOULDER_TWIST, RagdollTuning.LIMB_DAMPING);
    }

    public static Joint hip(Ragdoll ragdoll, RigidBox pelvis, RigidBox thigh, boolean right, double x, double y, double z) {
        return ragdoll.join(pelvis, thigh, x, y, z).cone(right ? 0.18 : -0.18, -0.75, -0.6, -1.0,
                RagdollTuning.HIP_CONE, RagdollTuning.HIP_TWIST, RagdollTuning.LIMB_DAMPING)
                .rest(right ? 0.12 : -0.12, -1.0, -0.12, RagdollTuning.REST_PULL);
    }

    /** An iron limb on its trunk: it hardly gives, any way. */
    public static Joint rivet(Ragdoll ragdoll, RigidBox trunk, RigidBox limb, double x, double y, double z) {
        return ragdoll.join(trunk, limb, x, y, z).cone(0.0, -1.0, 0.0, -1.0, RagdollTuning.RIVET_CONE, RagdollTuning.RIVET_TWIST, RagdollTuning.RIVET_DAMPING);
    }

    /** The chest on the pelvis: it folds forward much further than back. */
    public static Joint waist(Ragdoll ragdoll, RigidBox pelvis, RigidBox chest, double x, double y, double z) {
        return ragdoll.join(pelvis, chest, x, y, z).cone(0.0, 0.88, -0.47, 1.0,
                RagdollTuning.WAIST_CONE, RagdollTuning.WAIST_TWIST, RagdollTuning.TRUNK_DAMPING)
                .rest(0.0, 1.0, 0.0, RagdollTuning.REST_PULL);
    }

    public static Joint neck(Ragdoll ragdoll, RigidBox chest, RigidBox head, double x, double y, double z) {
        return ragdoll.join(chest, head, x, y, z).cone(0.0, 0.97, -0.2, 1.0,
                RagdollTuning.NECK_CONE, RagdollTuning.NECK_TWIST, RagdollTuning.TRUNK_DAMPING);
    }
}
