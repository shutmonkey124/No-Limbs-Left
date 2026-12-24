package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.LimbBodies;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The limb wheel's layout and choice, whatever the version (the screens, {@code mc1.LimbWheelScreen} and
 * {@code mc26.LimbWheelScreen}, only draw it and pass the mouse on). Five sectors laid out the way the
 * grabber sees the held player, who faces them: the head on top, their right arm up on the left, their
 * left arm up on the right, the legs below; the other way round for an iron golem, held on to from behind. The cursor's direction from the centre picks a sector; in
 * the middle, none. By the ring's bottom left, a button drawn like the sectors splits the held body in
 * half instead. Sizes in GUI pixels.
 */
public final class LimbWheel {

    /** Clockwise from the top. */
    static final Limb[] SECTORS = {Limb.HEAD, Limb.LEFT_ARM, Limb.LEFT_LEG, Limb.RIGHT_LEG, Limb.RIGHT_ARM};
    /**
     * Where each sector starts and ends, as angles on screen (degrees, clockwise from the right, y down):
     * the head narrower than the limbs. As {@code tools/wheel_texture.py} draws them: keep both in step.
     */
    private static final float[][] SPANS = {{240.0F, 300.0F}, {300.0F, 375.0F}, {15.0F, 90.0F}, {90.0F, 165.0F}, {165.0F, 240.0F}};
    /** Each sector's texture covers the whole wheel's square, the sector drawn where it sits. */
    public static final int TEXTURE_SIZE = 256;
    /** The ring's outer radius on screen. */
    public static final int RADIUS = 74;
    /** Within this distance of the centre, nothing is picked. */
    private static final float DEAD_ZONE = 18.0F;
    /** Where a sector's label sits from the centre. */
    public static final float LABEL_RADIUS = 52.0F;

    public static final int COLOR_IDLE = 0xC0181818;
    public static final int COLOR_HOVERED = 0xF0A01818;
    public static final int COLOR_MISSING = 0x60181818;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_MISSING = 0xFF808080;

    /** The split button, by the ring's bottom left: its right edge and top from the centre, its size. */
    private static final int SPLIT_RIGHT = -56;
    private static final int SPLIT_TOP = 58;
    private static final int SPLIT_WIDTH = 96;
    private static final int SPLIT_HEIGHT = 18;

    /** A quick click of the use button (let go within this) leaves the wheel open, to choose with a click. */
    private static final long QUICK_CLICK_MILLIS = 300;

    private final LivingEntity held;
    private final long openedAt = System.currentTimeMillis();
    @Nullable
    private Limb forced;

    public LimbWheel(LivingEntity held) {
        this.held = held;
    }

    public int sectorCount() {
        return SECTORS.length;
    }

    public Limb sector(int index) {
        // Climbed on, the body is seen from behind: its right on the right.
        return LimbBodies.plan(held).hold() == BodyPlan.Hold.CLIMBED ? SECTORS[(SECTORS.length - index) % SECTORS.length] : SECTORS[index];
    }

    /** Sector {@code index}'s texture ({@code tools/wheel_texture.py}). */
    public static ResourceLocation texture(int index) {
        return NoLimbsLeft.id("textures/gui/limb_wheel_" + SECTORS[index].id() + ".png");
    }

    /** The middle of sector {@code index}'s direction, as an angle on screen (radians, clockwise from the right, y down). */
    public static float sectorAngle(int index) {
        return (float) Math.toRadians((SPANS[index][0] + SPANS[index][1]) / 2.0F);
    }

    public boolean isAvailable(Limb limb) {
        return LimbBodies.plan(held).canTear(limb) && LimbPresence.isPresent(held, limb);
    }

    /** The limb under a cursor {@code dx}, {@code dy} from the centre (y down), if it can be taken. */
    @Nullable
    public Limb hovered(double dx, double dy) {
        if (forced != null) return forced;
        if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return null;
        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
        for (int i = 0; i < SECTORS.length; i++) {
            float into = ((angle - SPANS[i][0]) % 360.0F + 360.0F) % 360.0F;
            if (into < SPANS[i][1] - SPANS[i][0]) return isAvailable(sector(i)) ? sector(i) : null;
        }
        return null;
    }

    /** The use button is let go over {@code hovered}: whether that ends the wheel (else it stays open after a quick click). */
    public boolean closesOnRelease(@Nullable Limb hovered) {
        return hovered != null || System.currentTimeMillis() - openedAt > QUICK_CLICK_MILLIS;
    }

    /** For the automatic test: shows {@code limb} as hovered whatever the cursor. */
    public void forceHover(@Nullable Limb limb) {
        forced = limb;
    }

    /** The choice is made (the button let go, or a click): tear {@code limb} off, or nothing. */
    public void choose(@Nullable Limb limb) {
        if (limb != null && isAvailable(limb)) GrabClient.tear(limb);
    }

    /** Whether the wheel must close by itself: no longer holding that player, or a tear or a split began. */
    public boolean isStale(Player local) {
        GrabClient.Hold hold = GrabClient.holding(local);
        return hold == null || hold.heldId != held.getId() || hold.tearing != null || hold.splitting || !held.isAlive();
    }

    /** Whether the split button can be pressed now ({@link GrabClient#canSplit}). */
    public boolean canSplit(Player local) {
        return GrabClient.canSplit(local, held);
    }

    /** The split button is pressed: split the held body in half. */
    public void split(Player local) {
        if (canSplit(local)) GrabClient.split();
    }

    /** Where the split button sits, from the wheel's centre (x, y, width, height): by the ring's bottom left, clear of it. */
    public static int[] splitButton() {
        return new int[] {SPLIT_RIGHT - SPLIT_WIDTH, SPLIT_TOP, SPLIT_WIDTH, SPLIT_HEIGHT};
    }

    /** Whether a cursor {@code dx}, {@code dy} from the centre (y down) is over the split button. */
    public static boolean overSplit(double dx, double dy) {
        int[] b = splitButton();
        return dx >= b[0] && dx < b[0] + b[2] && dy >= b[1] && dy < b[1] + b[3];
    }

    /** The split button's colour, as the sectors': hovered, idle, or out of reach. */
    public int splitColor(Player local, boolean hovered) {
        return !canSplit(local) ? COLOR_MISSING : hovered ? COLOR_HOVERED : COLOR_IDLE;
    }

    /** What {@code limb} is called on the body held: a spider's are pairs of legs. */
    public String labelKey(Limb limb) {
        return "gui.nolimbsleft.wheel." + (GrabTuning.tearsLegs(LimbBodies.plan(held), limb) ? "spider." : "") + limb.id();
    }
}
