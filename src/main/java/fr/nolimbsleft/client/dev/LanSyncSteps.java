package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The limbs synced between two real clients over LAN: the host ({@code runAutotest}) opens its world
 * to LAN, the guest ({@code runClient2}) joins it, both with {@code <MOD ID>_AUTOTEST_LAN} set to
 * {@code host} or {@code guest}. The host takes limbs from both and moves the guest; each side checks
 * what it received about itself and about the other:
 * <ol>
 *   <li>a change reaches the player and the other player who sees them;</li>
 *   <li>a change made while the guest is in another dimension reaches it when it comes back and starts
 *       seeing the host again (tracking), and the guest keeps its own state across the dimension change;</li>
 *   <li>the guest gets every limb back after respawning.</li>
 * </ol>
 * Each side waits for what the other does (with a time limit); screenshots {@code lan-*}.
 */
final class LanSyncSteps {

    static final int PORT = 25599;
    private static final String GUEST = "Temoin";
    /** Ticks for the other client to see a change: the guest checks within this, the host waits this long. */
    private static final int SETTLE = 100;
    private static final int JOIN_TIMEOUT = 20 * 180;

    private static LocalPlayer beforeDeath;

    private LanSyncSteps() {}

    static List<Step> host(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("lan-host", 0, () -> {
            DevGame.gameRule(mc, "doImmediateRespawn", true);
            DevGame.gameRule(mc, "sendCommandFeedback", false);
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            if (!DevGame.publish(mc, PORT)) DevAutoTest.fail("could not open the world to LAN on port " + PORT);
            DevAutoTest.log("waiting for " + GUEST + " on port " + PORT);
            DevAutoTest.waitUntil("the guest to join", JOIN_TIMEOUT, () -> other(mc) != null);
        }));
        steps.add(new Step("lan-host-face", 40, () -> {
            DevGame.command(mc, "tp @s 130.5 -60 15.5 0 0");
            DevGame.command(mc, "gamemode creative " + GUEST);
            DevGame.command(mc, "tp " + GUEST + " 130.5 -60 19.5 180 0");
        }));
        // 1. A change reaches the player and those who see them.
        steps.add(new Step("lan-host-remove", 3, () -> {
            limb(mc, "@s", "right_arm", "remove");
            limb(mc, "@s", "right_leg", "remove");
            limb(mc, "@s", "left_leg", "remove");
            limb(mc, GUEST, "left_arm", "remove");
            DevAutoTest.waitUntil("the guest's left arm to go, seen by the host", SETTLE,
                    () -> missing(other(mc)).equals(EnumSet.of(Limb.LEFT_ARM)));
        }));
        steps.add(new Step("lan-host-sees-guest", SETTLE, () -> {
            expect("the host's own limbs", missing(mc.player), EnumSet.of(Limb.RIGHT_ARM, Limb.RIGHT_LEG, Limb.LEFT_LEG));
            DevAutoTest.shot(mc, "lan-host-sees-guest");
        }));
        // 2. Away in the Nether, the guest misses a change; it learns it when it sees the host again.
        steps.add(new Step("lan-host-nether", 60, () -> DevGame.command(mc, "execute in minecraft:the_nether run tp " + GUEST + " 0 128 0")));
        steps.add(new Step("lan-host-restore", 20, () -> limb(mc, "@s", "right_arm", "restore")));
        // The guest loads the Overworld again before checking: leave it time.
        steps.add(new Step("lan-host-back", 2 * SETTLE, () ->
                DevGame.command(mc, "execute in minecraft:overworld run tp " + GUEST + " 130.5 -60 19.5 180 0")));
        // 3. A respawn gives every limb back.
        steps.add(new Step("lan-host-kill", 0, () -> {
            DevGame.command(mc, "kill " + GUEST);
            DevAutoTest.waitUntil("the guest whole again after respawning, seen by the host", 2 * SETTLE,
                    () -> other(mc) != null && missing(other(mc)).isEmpty());
        }));
        steps.add(new Step("lan-host-wait-leave", 0, () -> {
            DevAutoTest.waitUntil("the guest to leave", JOIN_TIMEOUT, () -> other(mc) == null);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    static List<Step> guest(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("lan-guest", 3, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevAutoTest.waitUntil("the host's limbs to go", JOIN_TIMEOUT,
                    () -> missing(other(mc)).equals(EnumSet.of(Limb.RIGHT_ARM, Limb.RIGHT_LEG, Limb.LEFT_LEG)));
        }));
        steps.add(new Step("lan-guest-sees-host", 0, () -> {
            expect("the guest's own limbs", missing(mc.player), EnumSet.of(Limb.LEFT_ARM));
            DevAutoTest.shot(mc, "lan-guest-sees-host");
            DevAutoTest.waitUntil("the guest to reach the Nether", JOIN_TIMEOUT, () -> mc.level.dimension() == Level.NETHER);
        }));
        steps.add(new Step("lan-guest-nether", 0, () -> {
            expect("the guest's own limbs in the Nether", missing(mc.player), EnumSet.of(Limb.LEFT_ARM));
            DevAutoTest.waitUntil("the guest to see the host again", JOIN_TIMEOUT,
                    () -> mc.level.dimension() == Level.OVERWORLD && other(mc) != null);
        }));
        steps.add(new Step("lan-guest-back", 0, () -> DevAutoTest.waitUntil("the host's right arm back", SETTLE,
                () -> missing(other(mc)).equals(EnumSet.of(Limb.RIGHT_LEG, Limb.LEFT_LEG)))));
        steps.add(new Step("lan-guest-back-check", 2, () ->
                expect("the guest's own limbs back from the Nether", missing(mc.player), EnumSet.of(Limb.LEFT_ARM))));
        steps.add(new Step("lan-guest-back-shot", 0, () -> {
            DevAutoTest.shot(mc, "lan-guest-sees-host-back");
            beforeDeath = mc.player;
            DevAutoTest.waitUntil("the guest to respawn", JOIN_TIMEOUT, () -> mc.player != beforeDeath);
        }));
        steps.add(new Step("lan-guest-respawned", 0, () -> DevAutoTest.waitUntil("the guest's limbs back after respawning", SETTLE,
                () -> missing(mc.player).isEmpty())));
        steps.add(new Step("lan-guest-done", 0, () -> beforeDeath = null));
        return steps;
    }

    /** The other player of the two, if this client sees them. */
    @Nullable
    private static Player other(Minecraft mc) {
        for (Player player : mc.level.players()) if (player != mc.player) return player;
        return null;
    }

    private static Set<Limb> missing(@Nullable Player player) {
        Set<Limb> missing = EnumSet.noneOf(Limb.class);
        if (player == null) return missing;
        for (Limb limb : Limb.values()) if (!LimbPresence.isPresent(player, limb)) missing.add(limb);
        return missing;
    }

    private static void expect(String what, Set<Limb> missing, Set<Limb> expected) {
        DevAutoTest.log(what + ": missing " + missing);
        if (!missing.equals(expected)) DevAutoTest.fail(what + ": missing " + missing + ", expected " + expected);
    }

    private static void limb(Minecraft mc, String target, String limb, String action) {
        DevGame.command(mc, "limb " + target + " " + limb + " " + action);
    }
}
