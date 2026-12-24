package fr.nolimbsleft.client.render.mc26;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.UUID;

/**
 * A player's skin by their UUID (26.x): this client's, or the default one for the UUID if it does not
 * know them. Twin of {@code mc1.PlayerSkins}, same API.
 */
public final class PlayerSkins {

    private PlayerSkins() {}

    public static Identifier texture(UUID player) {
        return skin(player).body().texturePath();
    }

    /** Whether {@code player} has slim arms. */
    public static boolean slim(UUID player) {
        return skin(player).model() == PlayerModelType.SLIM;
    }

    private static PlayerSkin skin(UUID player) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(player);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(player);
    }
}
