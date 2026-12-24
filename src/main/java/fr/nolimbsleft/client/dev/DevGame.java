package fr.nolimbsleft.client.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The few game operations the automatic test needs whose shape changed across versions (commands,
 * joining a server, screens and buttons, screenshots): the steps call these instead of the game.
 */
final class DevGame {

    private DevGame() {}

    /** Runs a command as the player would type it. */
    static void command(Minecraft mc, String command) {
        //? if >=26.1 {
        /*mc.getConnection().sendCommand(command);
        *///?} else {
        mc.getConnection().sendUnsignedCommand(command);
        //?}
    }

    /** Sets a game rule, named as before 26.1 (since, the rules have new snake_case names). */
    static void gameRule(Minecraft mc, String rule, boolean value) {
        //? if >=26.1 {
        /*rule = switch (rule) {
            case "doDaylightCycle" -> "advance_time";
            case "doMobSpawning" -> "spawn_mobs";
            case "sendCommandFeedback" -> "send_command_feedback";
            case "doImmediateRespawn" -> "immediate_respawn";
            default -> rule;
        };
        *///?}
        command(mc, "gamerule " + rule + " " + value);
    }

    /** Opens the single-player world to LAN on {@code port}, commands allowed, players in survival. */
    static boolean publish(Minecraft mc, int port) {
        //? if >=26.1 {
        /*return mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, port);
        *///?} else {
        return mc.getSingleplayerServer().publishServer(net.minecraft.world.level.GameType.SURVIVAL, true, port);
        //?}
    }

    /** Joins a server, as from the multiplayer screen. */
    static void join(Minecraft mc, String address) {
        //? if >=1.20.5 {
        ServerData server = new ServerData("LAN", address, ServerData.Type.LAN);
        ConnectScreen.startConnecting(DevGame.screen(mc), mc, ServerAddress.parseString(address), server, false, null);
        //?} else {
        /*ServerData server = new ServerData("LAN", address, true);
        ConnectScreen.startConnecting(DevGame.screen(mc), mc, ServerAddress.parseString(address), server, false);
        *///?}
    }

    /** Whether the last join failed (its screen says why, with no server to join). */
    static boolean failedToJoin(Minecraft mc) {
        return screen(mc) instanceof DisconnectedScreen;
    }

    @Nullable
    static Screen screen(Minecraft mc) {
        //? if >=26.1 {
        /*return mc.gui.screen();
        *///?} else {
        return mc.screen;
        //?}
    }

    static void closeScreen(Minecraft mc) {
        openScreen(mc, null);
    }

    static void openScreen(Minecraft mc, @Nullable Screen screen) {
        //? if >=26.1 {
        /*mc.gui.setScreen(screen);
        *///?} else {
        mc.setScreen(screen);
        //?}
    }

    /** Presses a button as Enter would with the button focused. */
    static void press(AbstractButton button) {
        //? if >=26.1 {
        /*button.onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
        *///?} else {
        button.onPress();
        //?}
    }

    /** Where the camera was for the last frame drawn. */
    static Vec3 cameraPosition(Minecraft mc) {
        //? if >=26.1 {
        /*return mc.gameRenderer.mainCamera().position();
        *///?} else {
        return mc.gameRenderer.getMainCamera().getPosition();
        //?}
    }

    /** Hides the HUD and the hand, as F1 does (or shows them again). */
    static void hideHud(Minecraft mc, boolean hidden) {
        //? if >=26.1 {
        /*if (mc.gui.hud.isHidden() != hidden) mc.gui.hud.toggle();
        *///?} else {
        mc.options.hideGui = hidden;
        //?}
    }

    static void shot(Minecraft mc, String name) {
        //? if >=26.1 {
        /*Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, message -> {});
        *///?} else {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), message -> {});
        //?}
    }
}
