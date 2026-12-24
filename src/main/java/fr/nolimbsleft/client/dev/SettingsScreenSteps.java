package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.config.SettingsScreen;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.server.ServerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The settings screen ({@link SettingsScreen}): opened by its key, the gore and grabbing switches and
 * the severed limbs' seconds changed through it, each seen by the settings at once and written to its
 * file with every other line kept; closed with Done, the files put back as they were. Then the loader's
 * mod list with the mod selected (its Config button). Screenshots {@code config-*}.
 */
final class SettingsScreenSteps {

    private static final String MOD_NAME = "No Limbs Left";
    /** More than the second {@code ConfigFile} waits before looking at a file again. */
    private static final int REREAD_TICKS = 30;

    private static boolean running;
    private static String clientFile = "";
    private static String serverFile = "";
    private static boolean gore;
    private static boolean grabbing;
    private static int seconds;

    private SettingsScreenSteps() {}

    /** Whether these steps are running: the test then goes on with their screens open. */
    static boolean isRunning() {
        return running;
    }

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("settings", 3, () -> {
            running = true;
            // Read first: a file is written with its defaults the first time it is needed.
            gore = ClientConfig.gore();
            grabbing = ServerConfig.allowGrabbing();
            seconds = ServerConfig.severedLimbSeconds();
            clientFile = DismemberSteps.read(DismemberSteps.clientSettingsFile());
            serverFile = DismemberSteps.read(DismemberSteps.serverSettingsFile());
            DevAutoTest.press(KeyBindings.SETTINGS);
        }));
        steps.add(new Step("settings-open", 5, () -> {
            if (!(DevGame.screen(mc) instanceof SettingsScreen)) DevAutoTest.fail("the settings key did not open the settings screen");
        }));
        steps.add(new Step("settings-shot", 2, () -> DevAutoTest.shot(mc, "config-screen")));
        steps.add(new Step("settings-change", 2, () -> {
            if (!(DevGame.screen(mc) instanceof SettingsScreen screen)) return;
            press(screen, "gore");
            check("gore", ClientConfig.gore() == !gore);
            checkFile(DismemberSteps.clientSettingsFile(), clientFile, "gore", Boolean.toString(!gore));
            press(screen, "allow_grabbing");
            check("allow_grabbing", ServerConfig.allowGrabbing() == !grabbing);
            checkFile(DismemberSteps.serverSettingsFile(), serverFile, "allow_grabbing", Boolean.toString(!grabbing));
            int typed = seconds == 42 ? 43 : 42;
            if (screen.widget("severed_limb_seconds") instanceof EditBox field) {
                field.setValue(Integer.toString(typed));
                check("severed_limb_seconds typed", ServerConfig.severedLimbSeconds() == typed);
                field.setValue("0");
                check("severed_limb_seconds out of range, kept", ServerConfig.severedLimbSeconds() == typed);
                field.setValue(Integer.toString(typed));
            } else {
                DevAutoTest.fail("no field for severed_limb_seconds");
            }
        }));
        steps.add(new Step("settings-changed-shot", 2, () -> DevAutoTest.shot(mc, "config-screen-changed")));
        steps.add(new Step("settings-done", REREAD_TICKS, () -> {
            if (DevGame.screen(mc) instanceof SettingsScreen screen) press(screen, "done");
            if (DevGame.screen(mc) != null) DevAutoTest.fail("Done did not close the settings screen");
            DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientFile);
            DismemberSteps.write(DismemberSteps.serverSettingsFile(), serverFile);
        }));
        steps.add(new Step("settings-restored", 10, () -> {
            check("files put back: gore", ClientConfig.gore() == gore);
            check("files put back: allow_grabbing", ServerConfig.allowGrabbing() == grabbing);
            check("files put back: severed_limb_seconds", ServerConfig.severedLimbSeconds() == seconds);
            check("the loader knows the settings screen", screenRegistered());
            DevGame.openScreen(mc, modList());
        }));
        steps.add(new Step("settings-mod-list", 10, () -> {
            Screen list = DevGame.screen(mc);
            if (list == null || !selectOwnEntry(list)) DevAutoTest.fail("the mod is not in the loader's mod list");
        }));
        steps.add(new Step("settings-mod-list-shot", 2, () -> DevAutoTest.shot(mc, "config-mod-list")));
        steps.add(new Step("settings-end", 2, () -> {
            DevGame.closeScreen(mc);
            running = false;
        }));
        return steps;
    }

    private static void press(SettingsScreen screen, String key) {
        if (screen.widget(key) instanceof AbstractButton button) DevGame.press(button);
        else DevAutoTest.fail("no button for " + key);
    }

    /** The setting's line in the file is {@code key=value}, every other line as it was. */
    private static void checkFile(Path file, String before, String key, String value) {
        String[] was = before.split("\n", -1);
        String[] now = DismemberSteps.read(file).split("\n", -1);
        if (was.length != now.length) {
            DevAutoTest.fail(file.getFileName() + ": " + was.length + " lines before, " + now.length + " after");
            return;
        }
        for (int i = 0; i < was.length; i++) {
            boolean setting = was[i].startsWith(key + "=");
            String expected = setting ? key + "=" + value : was[i];
            if (!now[i].equals(expected)) DevAutoTest.fail(file.getFileName() + " line " + (i + 1) + ": \"" + now[i] + "\", expected \"" + expected + "\"");
        }
        DevAutoTest.log(file.getFileName() + ": " + key + "=" + value + ", " + (was.length - 1) + " other lines kept");
    }

    private static void check(String what, boolean ok) {
        if (ok) DevAutoTest.log("ok: " + what);
        else DevAutoTest.fail(what);
    }

    /** Selects the mod in a mod list (any loader's: a selection list whose entry is named after the mod). */
    private static boolean selectOwnEntry(Screen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof ObjectSelectionList<?> list && select(list)) return true;
        }
        return false;
    }

    private static <E extends ObjectSelectionList.Entry<E>> boolean select(ObjectSelectionList<E> list) {
        for (E entry : list.children()) {
            if (entry.getNarration().getString().contains(MOD_NAME)) {
                //? if forge || neoforge && <26.1 {
                // These mod lists show a mod's details (and Config) only when its entry is clicked.
                entry.mouseClicked(0.0, 0.0, 0);
                //?} else {
                /*list.setSelected(entry);
                *///?}
                return true;
            }
        }
        return false;
    }

    /** The loader's list of mods: NeoForge's, Forge's, or Mod Menu's on Fabric. */
    private static Screen modList() {
        //? if neoforge && >=26.1 {
        /*return net.neoforged.neoforge.client.gui.modlist.ModListScreen.create(null);
        *///?} else if neoforge {
        return new net.neoforged.neoforge.client.gui.ModListScreen(null);
        //?} else if forge {
        /*return new net.minecraftforge.client.gui.ModListScreen(null);
        *///?} else {
        /*return com.terraformersmc.modmenu.api.ModMenuApi.createModsScreen(null);
        *///?}
    }

    /** Whether the loader will open the settings screen from its mod list (Mod Menu's entry point on Fabric). */
    private static boolean screenRegistered() {
        //? if neoforge {
        return net.neoforged.fml.ModList.get().getModContainerById(NoLimbsLeft.MOD_ID)
                .flatMap(mod -> net.neoforged.neoforge.client.gui.IConfigScreenFactory.getForMod(mod.getModInfo()))
                .map(factory -> factory.createScreen(null, null) instanceof SettingsScreen).orElse(false);
        //?} else if forge {
        /*return net.minecraftforge.fml.ModList.get().getModContainerById(NoLimbsLeft.MOD_ID)
                .flatMap(mod -> mod.getCustomExtension(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class))
                .map(factory -> factory.screenFunction().apply(null, null) instanceof SettingsScreen).orElse(false);
        *///?} else {
        /*return net.fabricmc.loader.api.FabricLoader.getInstance()
                .getEntrypointContainers("modmenu", com.terraformersmc.modmenu.api.ModMenuApi.class).stream()
                .anyMatch(entry -> entry.getProvider().getMetadata().getId().equals(NoLimbsLeft.MOD_ID)
                        && entry.getEntrypoint().getModConfigScreenFactory().create(null) instanceof SettingsScreen);
        *///?}
    }
}
