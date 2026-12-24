package fr.nolimbsleft.mixin.client.mc26.body;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.nolimbsleft.client.dev.mc26.TestSkin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Client side, every loader (26.x), automatic test only: the local player can be given another skin
 * (see {@link TestSkin}), to check the first-person body with slim arms. Inactive outside the test.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private PlayerSkin nolimbsleft$testSkin(PlayerSkin skin) {
        return (Object) this instanceof LocalPlayer ? TestSkin.orElse(skin) : skin;
    }
}
