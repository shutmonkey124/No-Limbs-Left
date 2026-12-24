package fr.nolimbsleft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.nolimbsleft.client.corpse.Corpses;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader and version: the corpses kept on the ground, whose entities the level no longer
 * has, are among those the game draws ({@link Corpses#withKept}), so in a shader pack's shadows too. Vanilla
 * asks for them only to draw them.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    @ModifyReturnValue(method = "entitiesForRendering", at = @At("RETURN"))
    private Iterable<Entity> nolimbsleft$corpses(Iterable<Entity> own) {
        return Corpses.withKept(own);
    }
}
