package fr.nolimbsleft.client.mob.mc1;

import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.client.pose.mc1.BentLimbs;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.mixin.client.IllagerModelAccessor;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;

/**
 * The parts of a mob's model that can be lost (1.x): head, body, arms and legs, as every humanoid model
 * names them (zombies, skeletons, piglins, endermen, armour stands, and their armour and outer layers),
 * and the illager's, whose arms are crossed in one part most of the time, and the
 * villagers' and the witch's, whose separate arms are the mod's ({@link SeparateArms}). A humanoid model's parts hang
 * from nothing ({@code root} null) and their outer layers (hat, a piglin's sleeves) are parts of their
 * own beside them ({@link #outerLayer}). The player model is a humanoid model (and a piglin's is one):
 * which entity it draws tells a player apart ({@code client.pose.mc1}). Twin of {@code mc26.MobParts}.
 */
public record MobParts(@Nullable ModelPart root, ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm,
                       ModelPart rightLeg, ModelPart leftLeg, @Nullable ModelPart crossedArms, @Nullable HumanoidModel<?> humanoid) {

    /** {@code model}'s parts, or null for a model without them. */
    @Nullable
    public static MobParts of(EntityModel<?> model) {
        if (model instanceof HumanoidModel<?> humanoid) {
            return new MobParts(null, humanoid.head, humanoid.body, humanoid.rightArm, humanoid.leftArm, humanoid.rightLeg, humanoid.leftLeg,
                    null, humanoid);
        }
        if (model instanceof IllagerModel<?> illager && illager.root().hasChild("body")) {
            IllagerModelAccessor parts = (IllagerModelAccessor) illager;
            return new MobParts(illager.root(), illager.getHead(), illager.root().getChild("body"), parts.nolimbsleft$rightArm(),
                    parts.nolimbsleft$leftArm(), parts.nolimbsleft$rightLeg(), parts.nolimbsleft$leftLeg(), parts.nolimbsleft$crossedArms(), null);
        }
        if (model instanceof net.minecraft.client.model.WardenModel<?> warden) return WardenParts.drawing(warden);
        if (model instanceof IronGolemModel<?> golem) {
            ModelPart root = golem.root();
            return new MobParts(root, root.getChild("head"), root.getChild("body"), root.getChild("right_arm"), root.getChild("left_arm"),
                    root.getChild("right_leg"), root.getChild("left_leg"), null, null);
        }
        if (model instanceof CreeperModel<?> creeper) {
            // Its feet stand for limbs: the front ones for arms.
            ModelPart root = creeper.root();
            return new MobParts(root, root.getChild("head"), root.getChild("body"), root.getChild("right_front_leg"), root.getChild("left_front_leg"),
                    root.getChild("right_hind_leg"), root.getChild("left_hind_leg"), null, null);
        }
        if (model instanceof HierarchicalModel<?> hierarchical && model instanceof SeparateArms.Holder holder && hierarchical.root().hasChild("arms") && hierarchical.root().hasChild("body")) {
            SeparateArms arms = holder.nolimbsleft$separateArms();
            ModelPart root = hierarchical.root();
            return new MobParts(root, root.getChild("head"), root.getChild("body"), arms.right(), arms.left(), root.getChild("right_leg"),
                    root.getChild("left_leg"), root.getChild("arms"), null);
        }
        return null;
    }

    public ModelPart part(Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> rightArm;
            case LEFT_ARM -> leftArm;
            case RIGHT_LEG -> rightLeg;
            case LEFT_LEG -> leftLeg;
            case HEAD -> head;
        };
    }

    /** The outer layer beside {@code limb} that goes with it (hidden, posed), or the limb itself when it has none apart. */
    public ModelPart outerLayer(Limb limb) {
        return humanoid != null ? BentLimbs.outerLayer(humanoid, limb) : part(limb);
    }

    /** The outer layers follow their limbs again, once the mod posed them (vanilla copied them before). */
    public void copyOuterLayers() {
        if (humanoid == null) return;
        for (Limb limb : Limb.values()) outerLayer(limb).copyFrom(part(limb));
        // A piglin's.
        if (humanoid instanceof PlayerModel<?> player) player.jacket.copyFrom(player.body);
    }
}
