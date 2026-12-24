package fr.nolimbsleft.client.config;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.server.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

//? if <1.20.2 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

/**
 * The mod's settings screen: the client's settings ({@link ClientConfig}) and the server's
 * ({@link ServerConfig}), each change written to its file at once, as an edit of the file would be.
 * The server's can be changed when that server is this client's own (single player, or hosting a LAN
 * world) or before joining any world; on another server they are only listed, greyed out. Opened by its
 * key ({@link KeyBindings#SETTINGS}, {@link #openOnKey}) and from the loaders' mod lists (the glue in
 * {@code platform.*}). The same screen on every version: only vanilla widgets.
 */
public final class SettingsScreen extends Screen {

    private static final String PREFIX = "config.nolimbsleft.";
    private static final int ROW_WIDTH = 260;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_STEP = 24;
    private static final int NUMBER_WIDTH = 50;
    private static final int TEXT_COLOR = 0xFFE0E0E0;
    private static final int INVALID_TEXT_COLOR = 0xFFFF5555;

    @Nullable
    private final Screen parent;
    private final Map<String, AbstractWidget> widgets = new HashMap<>();
    private int left;

    public SettingsScreen(@Nullable Screen parent) {
        super(Component.translatable(PREFIX + "title"));
        this.parent = parent;
    }

    /** Called each tick: opens the screen when its key was pressed in game. */
    public static void openOnKey(Minecraft minecraft) {
        while (KeyBindings.SETTINGS.consumeClick()) minecraft.setScreen(new SettingsScreen(null));
    }

    @Override
    protected void init() {
        widgets.clear();
        left = (width - ROW_WIDTH) / 2;
        int y = 12;
        y = text(title, y) + 8;

        y = text(Component.translatable(PREFIX + "client"), y);
        y = toggle(y, "gore", ClientConfig.gore(), ClientConfig::setGore);
        y = toggle(y, "first_person_body", ClientConfig.firstPersonBody(), ClientConfig::setFirstPersonBody);

        y = text(Component.translatable(PREFIX + "server"), y + 8);
        if (serverIsOwn()) {
            y = toggle(y, "allow_grabbing", ServerConfig.allowGrabbing(), ServerConfig::setAllowGrabbing);
            y = toggle(y, "grab_long_arms", ServerConfig.grabLongArms(), ServerConfig::setGrabLongArms);
            y = toggle(y, "decapitation_kills", ServerConfig.decapitationKills(), ServerConfig::setDecapitationKills);
            y = severedLimbSeconds(y);
        } else {
            y = text(Component.translatable(PREFIX + "server.remote").withStyle(ChatFormatting.GRAY), y);
            for (String key : new String[] {"allow_grabbing", "grab_long_arms", "decapitation_kills", "severed_limb_seconds"}) y = remote(y, key);
        }

        Button done = Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 100, Math.max(height - 28, y + 4), 200, ROW_HEIGHT).build();
        widgets.put("done", done);
        addRenderableWidget(done);
    }

    /**
     * Whether the server's settings file is the one this client's server reads: in single player or
     * hosting on LAN, or before any world (the next one opened will read it).
     */
    private boolean serverIsOwn() {
        return minecraft.level == null || minecraft.hasSingleplayerServer();
    }

    /** A line of text, centered; returns the top of the next row. */
    private int text(Component text, int y) {
        int textWidth = font.width(text);
        addRenderableWidget(new StringWidget((width - textWidth) / 2, y, textWidth, font.lineHeight, text, font));
        return y + font.lineHeight + 4;
    }

    private int toggle(int y, String key, boolean value, Consumer<Boolean> setter) {
        Tooltip tooltip = tooltip(key);
        CycleButton<Boolean> button = CycleButton.onOffBuilder(value)
                .withTooltip(on -> tooltip)
                .create(left, y, ROW_WIDTH, ROW_HEIGHT, Component.translatable(PREFIX + key), (cycle, on) -> setter.accept(on));
        widgets.put(key, button);
        addRenderableWidget(button);
        return y + ROW_STEP;
    }

    /** The label, then a number field: written whenever it holds a valid number, shown in red otherwise. */
    private int severedLimbSeconds(int y) {
        String key = "severed_limb_seconds";
        Component label = Component.translatable(PREFIX + key);
        Tooltip tooltip = tooltip(key);
        int labelWidth = ROW_WIDTH - NUMBER_WIDTH - 6;
        StringWidget text = new StringWidget(left, y + (ROW_HEIGHT - font.lineHeight) / 2 + 1, Math.min(font.width(label), labelWidth), font.lineHeight, label, font);
        text.setTooltip(tooltip);
        addRenderableWidget(text);
        EditBox field = new EditBox(font, left + ROW_WIDTH - NUMBER_WIDTH, y, NUMBER_WIDTH, ROW_HEIGHT, label);
        field.setMaxLength(Integer.toString(ServerConfig.MAX_SEVERED_LIMB_SECONDS).length());
        field.setValue(Integer.toString(ServerConfig.severedLimbSeconds()));
        field.setTooltip(tooltip);
        field.setResponder(typed -> {
            Integer seconds = seconds(typed);
            field.setTextColor(seconds == null ? INVALID_TEXT_COLOR : TEXT_COLOR);
            if (seconds != null) ServerConfig.setSeveredLimbSeconds(seconds);
        });
        widgets.put(key, field);
        addRenderableWidget(field);
        return y + ROW_STEP;
    }

    @Nullable
    private static Integer seconds(String typed) {
        try {
            int seconds = Integer.parseInt(typed.strip());
            return seconds >= ServerConfig.MIN_SEVERED_LIMB_SECONDS && seconds <= ServerConfig.MAX_SEVERED_LIMB_SECONDS ? seconds : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A server setting this client cannot change: its name, greyed out, and why. */
    private int remote(int y, String key) {
        Button button = Button.builder(Component.translatable(PREFIX + "server.set_by_server", Component.translatable(PREFIX + key)), pressed -> {})
                .bounds(left, y, ROW_WIDTH, ROW_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable(PREFIX + "server.remote.tooltip")))
                .build();
        button.active = false;
        addRenderableWidget(button);
        return y + ROW_STEP;
    }

    private static Tooltip tooltip(String key) {
        return Tooltip.create(Component.translatable(PREFIX + key + ".tooltip"));
    }

    /** For the automatic test: the switch or field of a setting (its key in the file), or the {@code done} button. */
    @Nullable
    public AbstractWidget widget(String key) {
        return widgets.get(key);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    //? if <1.20.2 {
    /*@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Since 1.20.2 the screen draws its background itself.
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }
    *///?}
}
