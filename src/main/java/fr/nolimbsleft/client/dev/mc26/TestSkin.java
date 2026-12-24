package fr.nolimbsleft.client.dev.mc26;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The skin the automatic test gives the local player (26.x, read by {@code mixin.client.mc26.body.AbstractClientPlayerMixin}):
 * none outside the test. The test's player has the default skin its name gives, whose arms may be wide
 * or slim: {@link #forceOtherArms} gives it the other kind. Twin of {@code mc1.TestSkin}, same API.
 */
public final class TestSkin {

    @Nullable
    private static PlayerSkin override;

    private TestSkin() {}

    public static PlayerSkin orElse(PlayerSkin skin) {
        return override != null ? override : skin;
    }

    /** Gives {@code player} a default skin with the other kind of arms than it has now. */
    public static void forceOtherArms(AbstractClientPlayer player) {
        PlayerModelType model = player.getSkin().model() == PlayerModelType.SLIM ? PlayerModelType.WIDE : PlayerModelType.SLIM;
        for (long i = 0; ; i++) {
            PlayerSkin skin = DefaultPlayerSkin.get(new UUID(0L, i));
            if (skin.model() == model) {
                override = skin;
                return;
            }
        }
    }

    public static void clear() {
        override = null;
    }
}
