package fr.nolimbsleft.client.render;

import net.minecraft.client.Minecraft;

/** The frame's partial tick (of the game's time, frozen while paused), as each version asks for it. */
public final class ClientTime {

    private ClientTime() {}

    public static float partialTick() {
        //? if >=26.1 {
        /*return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        *///?} else if >=1.21 {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        //?} else {
        /*return Minecraft.getInstance().getFrameTime();
        *///?}
    }
}
