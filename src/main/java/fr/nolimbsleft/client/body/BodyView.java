package fr.nolimbsleft.client.body;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.Hud;
import fr.nolimbsleft.client.KeyBindings;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Whether the player sees their own body in first person: as the client setting
 * {@code first_person_body} says ({@link ClientConfig}, on by default), switched for the session by its
 * key ({@link KeyBindings#TOGGLE_BODY}, read each tick by {@code ClientEvents}) until the setting changes
 * again. Since 26.1 the body itself is drawn by {@code body.mc26.FirstPersonBody}, which also reports
 * here whether it was drawn.
 */
public final class BodyView {

    private static boolean setting = true;
    private static boolean enabled = true;
    private static boolean drawn;
    private static Vec3 shift = Vec3.ZERO;

    private BodyView() {}

    public static void tick(Minecraft mc) {
        boolean configured = ClientConfig.firstPersonBody();
        if (configured != setting) {
            setting = configured;
            enabled = configured;
        }
        while (KeyBindings.TOGGLE_BODY.consumeClick()) {
            enabled = !enabled;
            if (mc.player != null) {
                Hud.actionBar(mc.player, Component.translatable(enabled ? "message.nolimbsleft.body_shown" : "message.nolimbsleft.body_hidden"));
            }
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /** Was the body part of the last frame the game drew? */
    public static boolean isDrawn() {
        return drawn;
    }

    /** Sets whether the body is drawn this frame, and how far it is moved from the player's place to sit under the camera (world). */
    public static void setDrawn(boolean drawnThisFrame, Vec3 shiftThisFrame) {
        drawn = drawnThisFrame;
        shift = shiftThisFrame;
    }

    /** How far the body was moved from the player's place in the last frame (world, zero when not drawn). */
    public static Vec3 shift() {
        return shift;
    }
}
