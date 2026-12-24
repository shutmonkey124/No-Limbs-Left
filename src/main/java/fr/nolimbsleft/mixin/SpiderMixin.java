package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.MobHandicaps;
import net.minecraft.world.entity.monster.Spider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Server side, every loader and version: a spider without legs does not climb walls ({@link MobHandicaps#canClimb}). */
@Mixin(Spider.class)
public abstract class SpiderMixin {

    @ModifyVariable(method = "setClimbing", at = @At("HEAD"), argsOnly = true)
    private boolean nolimbsleft$needsLegs(boolean climbing) {
        return climbing && MobHandicaps.canClimb((Spider) (Object) this);
    }
}
