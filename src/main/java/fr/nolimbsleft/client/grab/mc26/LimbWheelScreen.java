package fr.nolimbsleft.client.grab.mc26;

import com.mojang.blaze3d.platform.InputConstants;
import fr.nolimbsleft.client.grab.LimbWheel;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The limb wheel on screen (26.x; twin of {@code mc1.LimbWheelScreen}): opened while holding the use
 * button with someone held, it frees the cursor over the game, which keeps running behind it. Letting
 * the button go over a sector, or clicking one, tears that limb off; in the middle, or with Escape,
 * nothing (a quick click leaves it open, to choose with a click). The button by the ring's bottom left
 * splits the held body in half instead (clicked, or the use button let go over it). Layout and choice: {@link LimbWheel}.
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

    @Override
    public void extractBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The game stays in view: no blur, no darkening.
    }

    @Override
    public void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = height / 2;
        Limb hovered = hoveredAt(mouseX, mouseY);
        int r = LimbWheel.RADIUS;
        for (int i = 0; i < wheel.sectorCount(); i++) {
            Limb limb = wheel.sector(i);
            int color = !wheel.isAvailable(limb) ? LimbWheel.COLOR_MISSING : limb == hovered ? LimbWheel.COLOR_HOVERED : LimbWheel.COLOR_IDLE;
            graphics.blit(RenderPipelines.GUI_TEXTURED, LimbWheel.texture(i), cx - r, cy - r, 0.0F, 0.0F, 2 * r, 2 * r,
                    LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE, LimbWheel.TEXTURE_SIZE, color);
        }
        for (int i = 0; i < wheel.sectorCount(); i++) {
            Limb limb = wheel.sector(i);
            float angle = LimbWheel.sectorAngle(i);
            int x = cx + Math.round(Mth.cos(angle) * LimbWheel.LABEL_RADIUS);
            int y = cy + Math.round(Mth.sin(angle) * LimbWheel.LABEL_RADIUS) - font.lineHeight / 2;
            graphics.centeredText(font, Component.translatable(wheel.labelKey(limb)), x, y,
                    wheel.isAvailable(limb) ? LimbWheel.TEXT : LimbWheel.TEXT_MISSING);
        }
        boolean overSplit = LimbWheel.overSplit(mouseX - cx, mouseY - cy);
        boolean canSplit = minecraft.player != null && wheel.canSplit(minecraft.player);
        int[] b = LimbWheel.splitButton();
        graphics.fill(cx + b[0], cy + b[1], cx + b[0] + b[2], cy + b[1] + b[3], minecraft.player == null ? LimbWheel.COLOR_MISSING
                : wheel.splitColor(minecraft.player, overSplit));
        graphics.centeredText(font, Component.translatable("gui.nolimbsleft.wheel.split"), cx + b[0] + b[2] / 2, cy + b[1] + (b[3] - font.lineHeight) / 2 + 1,
                canSplit ? LimbWheel.TEXT : LimbWheel.TEXT_MISSING);
        Component middle = overSplit && canSplit ? Component.translatable("gui.nolimbsleft.wheel.split.go")
                : hovered == null ? Component.translatable("gui.nolimbsleft.wheel.cancel") : Component.translatable("gui.nolimbsleft.wheel.tear");
        graphics.centeredText(font, middle, cx, cy - font.lineHeight / 2, LimbWheel.TEXT);
        graphics.centeredText(font, title, cx, cy - r - 8 - font.lineHeight, LimbWheel.TEXT);
        graphics.centeredText(font, Component.translatable(!overSplit ? "gui.nolimbsleft.wheel.hint"
                : canSplit ? "gui.nolimbsleft.wheel.split.tooltip" : "gui.nolimbsleft.wheel.split.unavailable"), cx, cy + r + 8, LimbWheel.TEXT_MISSING);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (overSplit(event.x(), event.y())) {
                split();
                return true;
            }
            Limb limb = hoveredAt(event.x(), event.y());
            if (wheel.closesOnRelease(limb)) confirm(limb);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (overSplit(event.x(), event.y())) {
                split();
                return true;
            }
            Limb limb = hoveredAt(event.x(), event.y());
            if (limb != null) confirm(limb);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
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
