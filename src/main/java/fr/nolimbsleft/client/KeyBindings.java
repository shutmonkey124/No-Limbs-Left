package fr.nolimbsleft.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

import java.util.List;

//? if neoforge {
import net.neoforged.neoforge.client.settings.KeyConflictContext;
//?} else if forge {
/*import net.minecraftforge.client.settings.KeyConflictContext;
*///?}

/**
 * The mod's key bindings, configurable in Options > Controls. The codes refer to physical keys (GLFW
 * before 26.1, SDL scancodes since): pick letters that are at the same place on AZERTY and QWERTY
 * keyboards. Registered by the loader's glue ({@link #ALL}, and since 26.1 the {@link #CATEGORY}).
 */
public final class KeyBindings {

    //? if >=26.1 {
    /*// Since 26.1 a category is an object, registered by the loader's glue (translation key.category.nolimbsleft.main).
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(fr.nolimbsleft.NoLimbsLeft.id("main"));
    *///?} else {
    public static final String CATEGORY = "key.categories.nolimbsleft";
    //?}

    /** B: show or hide the player's own body in first person. */
    public static final KeyMapping TOGGLE_BODY = key("key.nolimbsleft.toggle_body", InputConstants.KEY_B);

    /** G: free in vanilla, same place on AZERTY and QWERTY: grab the player in front, or let go. */
    public static final KeyMapping GRAB = key("key.nolimbsleft.grab", InputConstants.KEY_G);

    /** K: free in vanilla, same place on AZERTY and QWERTY: open the mod's settings screen. */
    public static final KeyMapping SETTINGS = key("key.nolimbsleft.settings", InputConstants.KEY_K);

    public static final List<KeyMapping> ALL = List.of(TOGGLE_BODY, GRAB, SETTINGS);

    private KeyBindings() {}

    /** The key currently bound to {@code mapping} (the loaders expose it differently). */
    public static InputConstants.Key boundKey(KeyMapping mapping) {
        //? if neoforge || forge {
        return mapping.getKey();
        //?} else {
        /*return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mapping);
        *///?}
    }

    /** In game only (on NeoForge and Forge, the key may then share its code with one used in menus). */
    private static KeyMapping key(String name, int keyCode) {
        //? if neoforge || forge {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, keyCode, CATEGORY);
        //?} else {
        /*return new KeyMapping(name, InputConstants.Type.KEYSYM, keyCode, CATEGORY);
        *///?}
    }
}
