package fr.nolimbsleft.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** The mod's short messages to the player, shown above the hotbar. */
public final class Hud {

    private Hud() {}

    public static void actionBar(Player player, Component message) {
        //? if >=26.1 {
        /*player.sendOverlayMessage(message);
        *///?} else {
        player.displayClientMessage(message, true);
        //?}
    }
}
