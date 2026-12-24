package fr.nolimbsleft.client.dev.mc1;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

//? if >=1.20.2 {
import net.minecraft.client.resources.PlayerSkin;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * The skin the automatic test gives the local player (1.x, read by {@code mixin.client.mc1.body.AbstractClientPlayerMixin}):
 * none outside the test. The test's player has the default skin its name gives, whose arms may be wide
 * or slim: {@link #forceOtherArms} gives it the other kind. Twin of {@code mc26.TestSkin}, same API.
 */
public final class TestSkin {

    /** The default skin of this UUID stands in for the player's own, or null. */
    @Nullable
    private static UUID override;

    private TestSkin() {}

    /** Gives {@code player} a default skin with the other kind of arms than it has now. */
    public static void forceOtherArms(AbstractClientPlayer player) {
        boolean slim = slim(player);
        for (long i = 0; ; i++) {
            UUID id = new UUID(0L, i);
            if (slimDefault(id) != slim) {
                override = id;
                return;
            }
        }
    }

    public static void clear() {
        override = null;
    }

    //? if >=1.20.2 {
    public static PlayerSkin orElse(PlayerSkin skin) {
        return override != null ? DefaultPlayerSkin.get(override) : skin;
    }

    private static boolean slim(AbstractClientPlayer player) {
        return player.getSkin().model() == PlayerSkin.Model.SLIM;
    }

    private static boolean slimDefault(UUID id) {
        return DefaultPlayerSkin.get(id).model() == PlayerSkin.Model.SLIM;
    }
    //?} else {
    /*public static ResourceLocation textureOrElse(ResourceLocation texture) {
        return override != null ? DefaultPlayerSkin.getDefaultSkin(override) : texture;
    }

    public static String modelNameOrElse(String modelName) {
        return override != null ? DefaultPlayerSkin.getSkinModelName(override) : modelName;
    }

    private static boolean slim(AbstractClientPlayer player) {
        return "slim".equals(player.getModelName());
    }

    private static boolean slimDefault(UUID id) {
        return "slim".equals(DefaultPlayerSkin.getSkinModelName(id));
    }
    *///?}
}
