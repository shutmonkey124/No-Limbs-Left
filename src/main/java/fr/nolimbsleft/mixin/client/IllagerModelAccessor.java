package fr.nolimbsleft.mixin.client;

import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Client side, every loader: an illager's limbs, private to its model (see {@code client.mob.mcX.MobParts}). */
@Mixin(IllagerModel.class)
public interface IllagerModelAccessor {

    @Accessor("arms")
    ModelPart nolimbsleft$crossedArms();

    @Accessor("rightArm")
    ModelPart nolimbsleft$rightArm();

    @Accessor("leftArm")
    ModelPart nolimbsleft$leftArm();

    @Accessor("rightLeg")
    ModelPart nolimbsleft$rightLeg();

    @Accessor("leftLeg")
    ModelPart nolimbsleft$leftLeg();
}
