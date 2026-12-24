package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.grab.GrabTuning;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A player split in half by another, on two clients ({@code LIMBBYLIMB_AUTOTEST_LAN=split-host} and
 * {@code split-guest}, run as {@link GrabSteps}): the host grabs the guest, in helmet and chestplate, and
 * splits them. Each side films the same ticks of its own clock (the guest from the victim's camera) and
 * checks that the halves are kept, the guest dead, and back whole. Screenshots {@code split-lan-*}.
 */
final class SplitLanSteps {

    private static final String GUEST = "Temoin";
    private static final int TIMEOUT = 20 * 120;
    private static final double X = 60.5;
    private static final double Y = -60.0;
    private static final double Z = 60.5;
    private static final int[] MOMENTS = {
            GrabTuning.SPLIT_LOWER_TICKS + 2, GrabTuning.SPLIT_TEAR_TICK + 7, GrabTuning.SPLIT_TEAR_TICK + 13, GrabTuning.SPLIT_TEAR_TICK + 24,
            GrabTuning.SPLIT_TEAR_TICK + 34, GrabTuning.SPLIT_TEAR_TICK + 42, GrabTuning.SPLIT_APART_TICK + 4, GrabTuning.SPLIT_LAID_TICK - 2,
            GrabTuning.SPLIT_LAID_TICK + 4
    };

    private SplitLanSteps() {}

    static List<Step> host(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("split-host", 0, () -> {
            DevGame.gameRule(mc, "sendCommandFeedback", false);
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            if (!DevGame.publish(mc, LanSyncSteps.PORT)) DevAutoTest.fail("could not open the world to LAN on port " + LanSyncSteps.PORT);
            DevAutoTest.waitUntil("the guest to join", TIMEOUT, () -> other(mc) != null);
        }));
        steps.add(new Step("split-host-place", 60, () -> {
            DevGame.command(mc, "gamemode survival " + GUEST);
            DevGame.command(mc, "item replace entity " + GUEST + " armor.head with minecraft:golden_helmet");
            DevGame.command(mc, "item replace entity " + GUEST + " armor.chest with minecraft:leather_chestplate");
            DevGame.command(mc, String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f 0 0", X, Y, Z));
            DevGame.command(mc, String.format(Locale.ROOT, "tp %s %.1f %.1f %.2f 180 0", GUEST, X, Y, Z + 1.15));
        }));
        steps.add(new Step("split-host-grab", 0, () -> {
            DevGame.hideHud(mc, true);
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the host to hold the guest", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("split-host-film", 25, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(X + 0.9, Y + 2.0, Z + 4.4), new Vec3(X, Y + 1.0, Z + 1.5));
        }));
        steps.add(new Step("split-host-split", 0, () -> GrabClient.split()));
        film(steps, mc, "host");
        steps.add(new Step("split-host-dead", 0, () -> DevAutoTest.waitUntil("the guest let go", 60, () -> GrabClient.timing(mc.player) == null)));
        // Let go a moment before its death is heard of: still alive then, but not back.
        steps.add(new Step("split-host-died", 0, () -> DevAutoTest.waitUntil("the guest dead", 60, () -> other(mc) == null || !other(mc).isAlive())));
        steps.add(new Step("split-host-back", 0, () -> DevAutoTest.waitUntil("the guest back", TIMEOUT, () -> other(mc) != null && other(mc).isAlive())));
        steps.add(new Step("split-host-back-look", 10, () -> {
            if (other(mc) != null && SplitRemains.hides(other(mc))) DevAutoTest.fail("the respawned guest is not drawn");
            DevGame.command(mc, String.format(Locale.ROOT, "tp %s %.1f %.1f %.2f 180 0", GUEST, X, Y, Z + 2.2));
        }));
        steps.add(new Step("split-host-back-shot", 0, () -> DevAutoTest.shot(mc, "split-lan-host-back")));
        steps.add(new Step("split-host-leave", 0, () -> DevAutoTest.waitUntil("the guest to leave", TIMEOUT, () -> other(mc) == null)));
        return steps;
    }

    static List<Step> guest(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("split-guest", 0, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevAutoTest.waitUntil("the guest being split", TIMEOUT, () -> GrabClient.isBeingSplit(mc.player));
        }));
        film(steps, mc, "guest");
        steps.add(new Step("split-guest-dead", 20, () -> DevAutoTest.waitUntil("the guest dead", 80, () -> mc.player.isDeadOrDying())));
        steps.add(new Step("split-guest-respawn", 100, () -> {
            DevAutoTest.shot(mc, "split-lan-guest-dead");
            mc.player.respawn();
            DevGame.closeScreen(mc);
        }));
        steps.add(new Step("split-guest-respawned", 0, () -> {
            if (!mc.player.isAlive()) DevAutoTest.fail("the guest did not respawn");
            DevAutoTest.shot(mc, "split-lan-guest-back");
        }));
        return steps;
    }

    private static void film(List<Step> steps, Minecraft mc, String side) {
        for (int moment : MOMENTS) {
            String name = "split-lan-" + side + "-" + moment;
            steps.add(new Step(name, 0, () -> DevAutoTest.waitUntil("tick " + moment + " of the split", 120, () -> since(mc) >= moment)));
            steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("split-lan-" + side + "-kept", 0, () -> {
            if (SplitRemains.count() != 2) DevAutoTest.fail("the guest's two halves not kept on the ground (" + SplitRemains.count() + ")");
        }));
    }

    private static float since(Minecraft mc) {
        for (Player player : mc.level.players()) {
            GrabClient.Timing timing = GrabClient.timing(player);
            if (timing != null && !Float.isNaN(timing.sinceSplit())) return timing.sinceSplit();
        }
        return -1.0F;
    }

    @Nullable
    private static Player other(Minecraft mc) {
        for (Player player : mc.level.players()) if (player != mc.player) return player;
        return null;
    }
}
