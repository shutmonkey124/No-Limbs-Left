package fr.nolimbsleft;

import net.minecraft.resources.ResourceLocation;

import java.nio.file.Path;

/**
 * The mod's identity, shared by every loader. The loader entry points live in
 * {@code fr.nolimbsleft.platform.<loader>}: they only wire the loader's events and networking to the
 * mod's own classes.
 */
public final class NoLimbsLeft {

    public static final String MOD_ID = "nolimbsleft";

    private static boolean development;
    private static Path configDirectory = Path.of("config");

    private NoLimbsLeft() {}

    /**
     * Set by the loader's glue first thing, before any other class of the mod is loaded: whether the
     * game runs in the development environment (runClient, runAutotest), never in an installed game.
     */
    public static void setDevelopment(boolean inDevelopment) {
        development = inDevelopment;
    }

    /** Development tools (the movement stats panel) exist only then. */
    public static boolean isDevelopment() {
        return development;
    }

    /** Set by the loader's glue first thing: the game's {@code config} folder, where the mod's settings files go. */
    public static void setConfigDirectory(Path directory) {
        configDirectory = directory;
    }

    public static Path configDirectory() {
        return configDirectory;
    }

    public static ResourceLocation id(String path) {
        //? if >=1.21 {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
        //?} else {
        /*return new ResourceLocation(MOD_ID, path);
        *///?}
    }
}
