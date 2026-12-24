package fr.nolimbsleft.mixin.client.mc1.body;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.nolimbsleft.client.dev.mc1.TestSkin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=1.20.2 {
import net.minecraft.client.resources.PlayerSkin;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Client side, every loader (1.x), automatic test only: the local player can be given another skin
 * (see {@link TestSkin}), to check the first-person body with the other kind of arms. Inactive outside
 * the test. Twin of {@code mc26.body.AbstractClientPlayerMixin}.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    //? if >=1.20.2 {
    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private PlayerSkin nolimbsleft$testSkin(PlayerSkin skin) {
        return (Object) this instanceof LocalPlayer ? TestSkin.orElse(skin) : skin;
    }
    //?} else {
    /*@ModifyReturnValue(method = "getSkinTextureLocation", at = @At("RETURN"))
    private ResourceLocation nolimbsleft$testSkin(ResourceLocation texture) {
        return (Object) this instanceof LocalPlayer ? TestSkin.textureOrElse(texture) : texture;
    }

    @ModifyReturnValue(method = "getModelName", at = @At("RETURN"))
    private String nolimbsleft$testModel(String modelName) {
        return (Object) this instanceof LocalPlayer ? TestSkin.modelNameOrElse(modelName) : modelName;
    }
    *///?}
}
