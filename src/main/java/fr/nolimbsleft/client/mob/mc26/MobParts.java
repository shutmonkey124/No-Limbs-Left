package fr.nolimbsleft.client.mob.mc26;

import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.mixin.client.IllagerModelAccessor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.model.monster.illager.IllagerModel;
import net.minecraft.client.model.player.PlayerModel;
import org.jetbrains.annotations.Nullable;

/**
 * The parts of a mob's model that can be lost (26.x): head, body, arms and legs, as every humanoid model
 * names them (zombies, skeletons, piglins, endermen, armour stands, and their armour and outer layers),
 * and the illager's, whose arms are crossed in one part most of the time, and the
 * villagers' and the witch's, whose separate arms are the mod's ({@link SeparateArms}). Not the player model: players
 * keep their own pose and drawing ({@code client.pose.mc26}).
 */
public record MobParts(ModelPart root, ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm,
                       ModelPart rightLeg, ModelPart leftLeg, @Nullable ModelPart crossedArms) {

    /** {@code model}'s parts, or null for a model without them (or a player's). */
    @Nullable
    public static MobParts of(Model<?> model) {
        if (model instanceof PlayerModel) return null;
        if (model instanceof HumanoidModel<?> humanoid) {
            return new MobParts(humanoid.root(), humanoid.head, humanoid.body, humanoid.rightArm, humanoid.leftArm, humanoid.rightLeg,
                    humanoid.leftLeg, null);
        }
        if (model instanceof IllagerModel<?> illager && illager.root().hasChild("body")) {
            IllagerModelAccessor parts = (IllagerModelAccessor) illager;
            return new MobParts(illager.root(), illager.getHead(), illager.root().getChild("body"), parts.nolimbsleft$rightArm(),
                    parts.nolimbsleft$leftArm(), parts.nolimbsleft$rightLeg(), parts.nolimbsleft$leftLeg(), parts.nolimbsleft$crossedArms());
        }
        if (model instanceof IronGolemModel golem) {
            ModelPart root = golem.root();
            return new MobParts(root, root.getChild("head"), root.getChild("body"), root.getChild("right_arm"), root.getChild("left_arm"),
                    root.getChild("right_leg"), root.getChild("left_leg"), null);
        }
        if (model instanceof CreeperModel creeper) {
            // Its feet stand for limbs: the front ones for arms.
            ModelPart root = creeper.root();
            return new MobParts(root, root.getChild("head"), root.getChild("body"), root.getChild("right_front_leg"), root.getChild("left_front_leg"),
                    root.getChild("right_hind_leg"), root.getChild("left_hind_leg"), null);
        }
        if (model instanceof SeparateArms.Holder holder && model.root().hasChild("arms") && model.root().hasChild("body")) {
            SeparateArms arms = holder.nolimbsleft$separateArms();
            ModelPart root = model.root();
            return new MobParts(root, root.getChild("head"), root.getChild("body"), arms.right(), arms.left(), root.getChild("right_leg"),
                    root.getChild("left_leg"), root.getChild("arms"));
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
}
