package fr.nolimbsleft.server;

import fr.nolimbsleft.config.ConfigFile;

/**
 * The server's settings, {@code config/nolimbsleft-server.properties} (the integrated server's in single
 * player). Read when first needed, then again whenever the file changes; written by the client's
 * settings screen when this server is the client's own ({@code client.config.SettingsScreen}).
 */
public final class ServerConfig {

    public static final int MIN_SEVERED_LIMB_SECONDS = 1;
    public static final int MAX_SEVERED_LIMB_SECONDS = 3600;

    private static final String SEVERED_LIMB_SECONDS = "severed_limb_seconds";
    private static final String ALLOW_GRABBING = "allow_grabbing";
    private static final String GRAB_LONG_ARMS = "grab_long_arms";
    private static final String DECAPITATION_KILLS = "decapitation_kills";
    private static final ConfigFile FILE = new ConfigFile("nolimbsleft-server", "No Limbs Left, server settings.")
            .define(SEVERED_LIMB_SECONDS, "60", "Seconds a torn-off limb lies on the ground before it sinks away (" + MIN_SEVERED_LIMB_SECONDS + " to " + MAX_SEVERED_LIMB_SECONDS + ").")
            .define(ALLOW_GRABBING, "true", "Whether players can grab each other, lift the one held and tear their limbs off (true or false).")
            .define(GRAB_LONG_ARMS, "true", "Whether a grabber's arms grow long while holding someone, who is held further away and seen whole (true or false).")
            .define(DECAPITATION_KILLS, "true", "Whether losing the head kills (true), once a grabber who tore it off is done with it, or the player lives on headless until they respawn (false).");

    private ServerConfig() {}

    public static int severedLimbSeconds() {
        return FILE.getInt(SEVERED_LIMB_SECONDS, MIN_SEVERED_LIMB_SECONDS, MAX_SEVERED_LIMB_SECONDS);
    }

    public static int severedLimbTicks() {
        return severedLimbSeconds() * 20;
    }

    /** @param seconds from {@link #MIN_SEVERED_LIMB_SECONDS} to {@link #MAX_SEVERED_LIMB_SECONDS} */
    public static void setSeveredLimbSeconds(int seconds) {
        FILE.set(SEVERED_LIMB_SECONDS, Integer.toString(seconds));
    }

    public static boolean allowGrabbing() {
        return FILE.getBoolean(ALLOW_GRABBING);
    }

    public static void setAllowGrabbing(boolean allowed) {
        FILE.set(ALLOW_GRABBING, Boolean.toString(allowed));
    }

    public static boolean grabLongArms() {
        return FILE.getBoolean(GRAB_LONG_ARMS);
    }

    public static void setGrabLongArms(boolean longArms) {
        FILE.set(GRAB_LONG_ARMS, Boolean.toString(longArms));
    }

    public static boolean decapitationKills() {
        return FILE.getBoolean(DECAPITATION_KILLS);
    }

    public static void setDecapitationKills(boolean kills) {
        FILE.set(DECAPITATION_KILLS, Boolean.toString(kills));
    }
}
