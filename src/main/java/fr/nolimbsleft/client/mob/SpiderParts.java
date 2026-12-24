package fr.nolimbsleft.client.mob;

import fr.nolimbsleft.client.corpse.LeggedParts;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The parts of a spider's model (both render generations), {@code legs} in {@link SpiderBody}'s order: the counterpart, for
 * {@link fr.nolimbsleft.limb.BodyPlan#SPIDER}, of {@code MobParts}.
 */
public record SpiderParts(ModelPart root, ModelPart head, ModelPart thorax, ModelPart abdomen, ModelPart[] legs) {

    private static final String[] LEGS = {"right_front_leg", "right_middle_front_leg", "left_front_leg", "left_middle_front_leg",
            "right_hind_leg", "right_middle_hind_leg", "left_hind_leg", "left_middle_hind_leg"};

    /** {@code model}'s parts, or null if it is no spider's. */
    @Nullable
    public static SpiderParts of(Object model) {
        if (!(model instanceof SpiderModel)) return null;
        ModelPart root = ((SpiderModel) model).root();
        ModelPart[] legs = new ModelPart[SpiderBody.LEGS];
        for (int leg = 0; leg < legs.length; leg++) legs[leg] = root.getChild(LEGS[leg]);
        return new SpiderParts(root, root.getChild("head"), root.getChild("body0"), root.getChild("body1"), legs);
    }

    /** The same, as its corpse is posed. */
    public LeggedParts legged() {
        List<LeggedParts.Leg> hanging = IntStream.range(0, legs.length).mapToObj(leg -> new LeggedParts.Leg(legs[leg], SpiderBody.pair(leg))).toList();
        return new LeggedParts(List.of(thorax, abdomen), hanging, head);
    }
}
