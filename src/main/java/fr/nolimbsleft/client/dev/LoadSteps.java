package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.grab.GrabClient;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the mod costs: frames per second (uncapped), in the log, with a crowd in view, whole, then maimed,
 * with its limbs on the ground and its blood, then with a body being split, then lying in halves too. Only
 * on demand ({@code LIMBBYLIMB_AUTOTEST_FROM=load}): it proves nothing on its own, it is compared with
 * another version's.
 */
final class LoadSteps {

    private static final double X = 390.5;
    private static final double Y = -60.0;
    private static final double Z = 160.5;
    private static final String TAG = "nolimbsleft_load";
    private static final int BODIES = 10;
    /** The game counts its frames once a second: this many counts are averaged. */
    private static final int SECONDS = 12;
    private static final int UNCAPPED = 260;

    private static double sum;
    private static int counted;
    /** The best second: what else the machine does slows the others. */
    private static double best;

    private LoadSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("load", 40, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.framerateLimit().set(UNCAPPED);
            mc.options.enableVsync().set(false);
            //? if >=26.1 {
            /*// Nobody touches a key for minutes: not slowed down for that.
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            *///?}
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
        }));
        steps.add(new Step("load-shade", 40, () -> DevGame.command(mc, format("fill %d -52 %d %d -52 %d minecraft:smooth_stone",
                (int) X - 8, (int) Z - 4, (int) X + 8, (int) Z + 10))));
        steps.add(new Step("load-crowd", 60, () -> {
            for (int i = 0; i < BODIES; i++) summon(mc, X - 5.4 + 1.2 * i, Z + 5.0);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(X, Y + 3.0, Z - 1.5), new Vec3(X, Y + 0.6, Z + 4.0));
        }));
        measure(steps, mc, "whole");
        steps.add(new Step("load-maim", 100, () -> {
            for (String limb : new String[] {"right_arm", "left_arm", "left_leg"}) DevGame.command(mc, "limb @e[tag=" + TAG + "] " + limb + " remove");
        }));
        measure(steps, mc, "maimed");
        steps.add(new Step("load-far", 10, () -> DevCamera.lookAt(new Vec3(X, Y + 4.0, Z - 13.0), new Vec3(X, Y + 0.6, Z + 4.0))));
        measure(steps, mc, "maimed, from afar");
        steps.add(new Step("load-victim", 25, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            summon(mc, X, Z + 1.15);
        }));
        steps.add(new Step("load-grab", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the victim held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("load-view", 20, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(X, Y + 3.0, Z - 1.5), new Vec3(X, Y + 0.6, Z + 4.0));
        }));
        steps.add(new Step("load-split", 21, GrabClient::split));
        steps.add(new Step("load-splitting", 0, () -> log("splitting", mc.getFps())));
        steps.add(new Step("load-splitting-later", 20, () -> {}));
        steps.add(new Step("load-splitting-end", 80, () -> log("splitting, later", mc.getFps())));
        measure(steps, mc, "maimed and split");
        steps.add(new Step("load-shot", 0, () -> DevAutoTest.shot(mc, "load")));
        steps.add(new Step("load-behead", 100, () -> DevGame.command(mc, "limb @e[tag=" + TAG + "] head remove")));
        measure(steps, mc, "maimed corpses");
        steps.add(new Step("load-corpses-shot", 0, () -> {
            DevAutoTest.shot(mc, "load-corpses");
            Corpses.clear();
        }));
        measure(steps, mc, "corpses gone");
        steps.add(new Step("load-end", 5, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        return steps;
    }

    private static void measure(List<Step> steps, Minecraft mc, String what) {
        steps.add(new Step("load-measure", 20, () -> {
            sum = 0.0;
            counted = 0;
            best = 0.0;
        }));
        for (int i = 0; i < SECONDS; i++) {
            steps.add(new Step("load-count", 20, () -> {
                sum += mc.getFps();
                counted++;
                best = Math.max(best, mc.getFps());
            }));
        }
        steps.add(new Step("load-measured", 0, () -> {
            log(what, sum / counted);
            log(what + ", at best", best);
        }));
    }

    private static void log(String what, double fps) {
        DevAutoTest.log(format("load, %s: %.0f frames per second, %.3f ms a frame", what, fps, 1000.0 / fps));
    }

    private static void summon(Minecraft mc, double x, double z) {
        DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f {IsBaby:0b,NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\"]}",
                x, Y, z, TAG));
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
