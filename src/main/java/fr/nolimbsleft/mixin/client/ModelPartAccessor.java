package fr.nolimbsleft.mixin.client;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

/** Client side, every loader: the boxes and children of a model part (see {@code client.render.mcX.ModelGeometry}). */
@Mixin(ModelPart.class)
public interface ModelPartAccessor {

    @Accessor("cubes")
    List<ModelPart.Cube> nolimbsleft$cubes();

    @Accessor("children")
    Map<String, ModelPart> nolimbsleft$children();
}
