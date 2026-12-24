package fr.nolimbsleft.client.mob;

import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayList;
import java.util.List;

/**
 * What the mod changed on a shared model for one draw (parts hidden or shown), to put back once it is
 * drawn: the models are shared by every mob of a kind. Filled by each generation's {@code MobModels}.
 */
public final class ModelChanges {

    private final List<ModelPart> hidden = new ArrayList<>();
    private final List<ModelPart> shown = new ArrayList<>();

    public void hide(ModelPart part) {
        if (!part.visible) return;
        part.visible = false;
        hidden.add(part);
    }

    public void show(ModelPart part) {
        if (part.visible) return;
        part.visible = true;
        shown.add(part);
    }

    /** Puts the model's parts back as vanilla left them. */
    public void undo() {
        for (ModelPart part : hidden) part.visible = true;
        for (ModelPart part : shown) part.visible = false;
    }
}
