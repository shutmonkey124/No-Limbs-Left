package fr.nolimbsleft.platform.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import fr.nolimbsleft.client.config.SettingsScreen;

/**
 * Mod Menu's entry point ({@code modmenu} in {@code fabric.mod.json}): its Config button opens the mod's
 * settings screen. Mod Menu is optional: without it, Fabric never loads this class.
 */
public final class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SettingsScreen::new;
    }
}
