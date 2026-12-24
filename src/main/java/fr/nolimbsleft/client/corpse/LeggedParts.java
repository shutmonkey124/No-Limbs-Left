package fr.nolimbsleft.client.corpse;

import fr.nolimbsleft.client.gore.ModelShapes;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/**
 * The parts of a model that is a trunk on legs, for its corpse: {@code trunk} first the part its legs and head hang from, {@code legs}
 * in the order of its {@link LeggedBuild}. All beside each other in the model. Found by each generation's {@code client.mob.LeggedModels}.
 */
public record LeggedParts(List<ModelPart> trunk, List<Leg> legs, ModelPart head) {

    /** @param limb what it is lost with, null if it never is */
    public record Leg(ModelPart part, @Nullable Limb limb) {}

    /** As {@link LeggedMeasures#part} counts them, then the head. */
    int count() {
        return trunk.size() + legs.size() + 1;
    }

    ModelPart part(int i) {
        if (i < trunk.size()) return trunk.get(i);
        int leg = i - trunk.size();
        return leg < legs.size() ? legs.get(leg).part() : head;
    }

    /** The boxes of the model; null if a part has none. */
    @Nullable
    LeggedMeasures measure() {
        LeggedMeasures.Piece[] pieces = new LeggedMeasures.Piece[count() - 1];
        for (int i = 0; i < pieces.length; i++) {
            ModelPart.Cube cube = ModelShapes.firstCube(part(i));
            if (cube == null) return null;
            Vector3f pivot = ModelShapes.pivot(part(i));
            pieces[i] = new LeggedMeasures.Piece(new float[] {cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ},
                    new float[] {pivot.x, pivot.y, pivot.z});
        }
        LeggedMeasures.Piece[] trunks = new LeggedMeasures.Piece[trunk.size()];
        LeggedMeasures.Piece[] hanging = new LeggedMeasures.Piece[legs.size()];
        System.arraycopy(pieces, 0, trunks, 0, trunks.length);
        System.arraycopy(pieces, trunks.length, hanging, 0, hanging.length);
        return new LeggedMeasures(trunks, hanging, legs.stream().map(Leg::limb).toArray(Limb[]::new));
    }
}
