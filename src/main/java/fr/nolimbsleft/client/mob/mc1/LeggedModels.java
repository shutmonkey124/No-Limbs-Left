package fr.nolimbsleft.client.mob.mc1;

import fr.nolimbsleft.client.corpse.LeggedParts;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The models that are a trunk on legs, not a humanoid's (1.x), as their corpses are posed ({@link LeggedParts}). Twin of {@code mc26.LeggedModels}. */
public final class LeggedModels {

    private LeggedModels() {}

    /** {@code model}'s parts, null if it is built like a player. */
    @Nullable
    public static LeggedParts of(EntityModel<?> model) {
        return model instanceof CreeperModel<?> creeper ? creeper(creeper.root()) : null;
    }

    private static LeggedParts creeper(ModelPart root) {
        return new LeggedParts(List.of(root.getChild("body")), List.of(foot(root, "right_front_leg"), foot(root, "left_front_leg"),
                foot(root, "right_hind_leg"), foot(root, "left_hind_leg")), root.getChild("head"));
    }

    /** A creeper's feet stay on. */
    private static LeggedParts.Leg foot(ModelPart root, String name) {
        return new LeggedParts.Leg(root.getChild(name), null);
    }
}
