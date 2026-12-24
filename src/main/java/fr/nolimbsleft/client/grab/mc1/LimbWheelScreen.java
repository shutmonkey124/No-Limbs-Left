package fr.nolimbsleft.client.grab.mc1;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.nolimbsleft.client.grab.LimbWheel;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The limb wheel on screen (1.20.1 to 1.21.x; twin of {@code mc26.LimbWheelScreen}): opened while
 * holding the use button with someone held, it frees the cursor over the game, which keeps running
 * behind it. Letting the button go over a sector, or clicking one, tears that limb off; in the middle, or
 * with Escape, nothing (a quick click leaves it open, to choose with a click). The button by the ring's bottom
 * left splits the held body in half instead (clicked, or the use button let go over it). Layout and choice: {@link LimbWheel}.
 */
public final class LimbWheelScreen extends Screen {

    private final LimbWheel wheel;

    public LimbWheelScreen(LivingEntity held) {
        super(Component.translatable("gui.nolimbsleft.wheel.title"));
        this.wheel = new LimbWheel(held);
    }

    /** For the automatic test. */
    public LimbWheel wheel() {
        return wheel;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (minecraft.player == null || wheel.isStale(minecraft.player)) onClose();
    }

    /** Splits the held body in half and closes (the button, or the automatic test). */
    public void split() {
        if (minecraft.player != null) wheel.split(minecraft.player);
        onClose();
    }

    /** Without {@code super.render}: no background, the game stays in view (no blur, no darkening). */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = height / 2;
        Limb hovered = hoveredAt(mouseX, mouseY);
        int r = LimbWheel.RADIUS;
        for (int i = 0; i < wheel.sectorCount(); i++) {
            Limb limb = wheel.sector(i);
            int color = !wheel.isAvailable(limb) ? LimbWheel.COLOR_MISSING : limb == hovered ? LimbWheel.COLOR_HOVERED : LimbWheel.COLOR_IDLE;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            graphics.blit(LimbWheel.texture(i), cx - r, cy - r, 2 * r, 2 * r, 0.0F, 0.0F, LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE,
                    LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        for (int i = 0; i < wheel.sectorCount(); i++) {
            Limb limb = wheel.sector(i);
            float angle = LimbWheel.sectorAngle(i);
            int x = cx + Math.round(Mth.cos(angle) * LimbWheel.LABEL_RADIUS);
            int y = cy + Math.round(Mth.sin(angle) * LimbWheel.LABEL_RADIUS) - font.lineHeight / 2;
            graphics.drawCenteredString(font, Component.translatable(wheel.labelKey(limb)), x, y,
                    wheel.isAvailable(limb) ? LimbWheel.TEXT : LimbWheel.TEXT_MISSING);
        }
        boolean overSplit = LimbWheel.overSplit(mouseX - cx, mouseY - cy);
        boolean canSplit = minecraft.player != null && wheel.canSplit(minecraft.player);
        int[] b = LimbWheel.splitButton();
        graphics.fill(cx + b[0], cy + b[1], cx + b[0] + b[2], cy + b[1] + b[3], minecraft.player == null ? LimbWheel.COLOR_MISSING
                : wheel.splitColor(minecraft.player, overSplit));
        graphics.drawCenteredString(font, Component.translatable("gui.nolimbsleft.wheel.split"), cx + b[0] + b[2] / 2, cy + b[1] + (b[3] - font.lineHeight) / 2 + 1,
                canSplit ? LimbWheel.TEXT : LimbWheel.TEXT_MISSING);
        Component middle = overSplit && canSplit ? Component.translatable("gui.nolimbsleft.wheel.split.go")
                : hovered == null ? Component.translatable("gui.nolimbsleft.wheel.cancel") : Component.translatable("gui.nolimbsleft.wheel.tear");
        graphics.drawCenteredString(font, middle, cx, cy - font.lineHeight / 2, LimbWheel.TEXT);
        graphics.drawCenteredString(font, title, cx, cy - r - 8 - font.lineHeight, LimbWheel.TEXT);
        graphics.drawCenteredString(font, Component.translatable(!overSplit ? "gui.nolimbsleft.wheel.hint"
                : canSplit ? "gui.nolimbsleft.wheel.split.tooltip" : "gui.nolimbsleft.wheel.split.unavailable"), cx, cy + r + 8, LimbWheel.TEXT_MISSING);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (overSplit(mouseX, mouseY)) {
                split();
                return true;
            }
            Limb limb = hoveredAt(mouseX, mouseY);
            if (wheel.closesOnRelease(limb)) confirm(limb);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            if (overSplit(mouseX, mouseY)) {
                split();
                return true;
            }
            Limb limb = hoveredAt(mouseX, mouseY);
            if (limb != null) confirm(limb);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Chooses {@code limb} (null: nothing) and closes. */
    public void confirm(@Nullable Limb limb) {
        wheel.choose(limb);
        onClose();
    }

    /** The sector under the cursor; none over the split button, which is outside the ring. */
    @Nullable
    private Limb hoveredAt(double mouseX, double mouseY) {
        return overSplit(mouseX, mouseY) ? null : wheel.hovered(mouseX - width / 2.0, mouseY - height / 2.0);
    }

    private boolean overSplit(double mouseX, double mouseY) {
        return LimbWheel.overSplit(mouseX - width / 2.0, mouseY - height / 2.0);
    }
}
