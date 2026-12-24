package fr.nolimbsleft.client.render.mc1;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

//? if >=1.20.2 {
import net.minecraft.client.resources.PlayerSkin;
//?}

import java.util.UUID;

/**
 * A player's skin by their UUID (1.x): this client's, or the default one for the UUID if it does not
 * know them. Twin of {@code mc26.PlayerSkins}, same API.
 */
public final class PlayerSkins {

    private PlayerSkins() {}

    public static ResourceLocation texture(UUID player) {
        PlayerInfo info = info(player);
        //? if >=1.20.2 {
        return (info != null ? info.getSkin() : DefaultPlayerSkin.get(player)).texture();
        //?} else {
        /*return info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(player);
        *///?}
    }

    /** Whether {@code player} has slim arms. */
    public static boolean slim(UUID player) {
        PlayerInfo info = info(player);
        //? if >=1.20.2 {
        return (info != null ? info.getSkin() : DefaultPlayerSkin.get(player)).model() == PlayerSkin.Model.SLIM;
        //?} else {
        /*return "slim".equals(info != null ? info.getModelName() : DefaultPlayerSkin.getSkinModelName(player));
        *///?}
    }

    @Nullable
    private static PlayerInfo info(UUID player) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection == null ? null : connection.getPlayerInfo(player);
    }
}
