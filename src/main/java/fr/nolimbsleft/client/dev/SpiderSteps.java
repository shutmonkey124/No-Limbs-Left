package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//? if >=26.1 {
/*import fr.nolimbsleft.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.nolimbsleft.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * Spiders losing their legs and head: a row of them standing on what they have left, and one walking; one grabbed, two pairs of its legs
 * and its head torn off, filmed from the front, the side and the grabber's eyes, and its body at rest; a cave spider grabbed; one let go
 * between the two legs of a pair. {@code FROM=spider UNTIL=spider-end}, screenshots {@code spider-*}.
 */
final class SpiderSteps {

    static final String PREFIX = "spider";

    private static final double X = 420.5;
    private static final double Y = -60.0;
    private static final double Z = 60.5;
    private static final String TAG = "nolimbsleft_spider";
    /** What each spider of the row loses. */
    private static final String[][] ROW = {{}, {"right_arm"}, {"right_arm", "right_leg"}, {"right_arm", "left_arm"}, {"right_arm", "right_leg", "left_leg"}, {"all"}};
    private static final double SPACING = 3.0;
    private static final double GRAB_X = X - 12.0;

    @Nullable
    private static LivingEntity held;

    private SpiderSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(PREFIX, 30, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            // What they drop would end up in the hand filmed.
            DevGame.gameRule(mc, "doMobLoot", false);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 10", X, Y, Z - 5.0));
        }));
        row(steps, mc);
        grab(steps, mc, "spider", "");
        grab(steps, mc, "cave_spider", "-cave");
        letGoBetween(steps, mc);
        steps.add(new Step(PREFIX + "-end", 5, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "difficulty peaceful");
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /** A row of spiders facing north, each on fewer legs. */
    private static void row(List<Step> steps, Minecraft mc) {
        steps.add(new Step(PREFIX + "-row", 20, () -> {
            for (int i = 0; i < ROW.length; i++) summon(mc, "spider", X + i * SPACING, Z, "NoAI:1b,", "row" + i);
        }));
        steps.add(new Step(PREFIX + "-row-torn", 60, () -> {
            for (int i = 0; i < ROW.length; i++) {
                for (String limb : ROW[i]) DevGame.command(mc, "limb @e[tag=" + TAG + "_row" + i + "] " + limb + " remove");
            }
        }));
        steps.add(new Step(PREFIX + "-row-check", 0, () -> {
            int pieces = 0;
            for (Entity entity : mc.level.entitiesForRendering()) if (entity instanceof SeveredLimb) pieces++;
            if (pieces != 24) DevAutoTest.fail("the row lost 12 pairs of legs, not " + pieces / 2.0);
            for (int i = 0; i < ROW.length; i++) {
                LivingEntity spider = at(mc, X + i * SPACING, Z);
                if (spider == null) DevAutoTest.fail("spider " + i + " is gone");
            }
        }));
        for (int i = 0; i < ROW.length; i++) {
            Vec3 spider = new Vec3(X + i * SPACING, Y, Z);
            shot(steps, mc, "row" + i + "-front", spider.add(0.9, 1.1, -2.2), spider.add(0.0, 0.4, 0.0), 2);
            shot(steps, mc, "row" + i + "-side", spider.add(2.3, 0.9, 0.2), spider.add(0.0, 0.4, 0.2), 2);
        }
        shot(steps, mc, "row3-back", new Vec3(X + 3 * SPACING + 1.0, Y + 1.2, Z + 2.8), new Vec3(X + 3 * SPACING, Y + 0.4, Z), 2);
        shot(steps, mc, "row1-stumps", new Vec3(X + SPACING + 0.95, Y + 0.95, Z - 0.75), new Vec3(X + SPACING + 0.3, Y + 0.45, Z), 2);
        steps.add(new Step(PREFIX + "-leg-find", 2, () -> {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof SeveredLimb leg && Math.abs(leg.getX() - X - SPACING) < 1.5) DevCamera.lookAt(leg.position().add(0.5, 0.7, -0.6), leg.position());
            }
        }));
        steps.add(new Step(PREFIX + "-leg-shot", 0, () -> DevAutoTest.shot(mc, "spider-leg")));
        // Walking on what is left: the AI's own walk, towards the player.
        steps.add(new Step(PREFIX + "-walk", 50, () -> {
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            Blood.clear();
            summon(mc, "spider", X + 1.0, Z + 7.0, "", "walk");
            summon(mc, "spider", X + 4.0, Z + 7.0, "", "walk2");
            summon(mc, "spider", X - 2.0, Z + 7.0, "", "walk3");
            summon(mc, "spider", X - 5.0, Z + 7.0, "", "walk4");
            DevGame.command(mc, "limb @e[tag=" + TAG + "_walk4] left_leg remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + "_walk] right_arm remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + "_walk2] right_arm remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + "_walk2] right_leg remove");
            DevGame.command(mc, "gamemode survival");
            for (String walker : new String[] {"walk", "walk2", "walk3", "walk4"}) {
                DevGame.command(mc, "damage @e[tag=" + TAG + "_" + walker + ",limit=1] 1 minecraft:player_attack by @p");
            }
        }));
        for (int i = 0; i < 3; i++) {
            steps.add(new Step(PREFIX + "-walk-look" + i, 1, () -> {
                LivingEntity walker = tagless(mc);
                if (walker == null) return;
                for (Entity entity : mc.level.entitiesForRendering()) {
                    if (entity instanceof Spider spider) DevAutoTest.log(format("walker at %.2f %.2f, speed %.3f", spider.getX(), spider.getZ(), spider.getAttributeValue(Attributes.MOVEMENT_SPEED)));
                }
                DevCamera.lookAt(walker.position().add(2.0, 1.1, -2.0), walker.position().add(0.4, 0.4, 0.0));
            }));
            String name = "spider-walk" + i;
            steps.add(new Step(PREFIX + "-walk-shot" + i, 5, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step(PREFIX + "-walk-end", 5, () -> {
            DevGame.command(mc, "gamemode creative");
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            Blood.clear();
        }));
    }

    /** One grabbed, a front pair, the hind pair of the other side, then the head torn off it. */
    private static void grab(List<Step> steps, Minecraft mc, String kind, String suffix) {
        String name = "held" + suffix;
        take(steps, mc, kind, name);
        // From the side, a little in front of the grabber: both are seen.
        Vec3 middle = new Vec3(GRAB_X, Y + 1.25, Z + 1.0);
        Vec3 side = middle.add(2.9, 0.4, -0.5);
        Vec3 behind = middle.add(1.5, 0.9, -2.9);
        shot(steps, mc, name + "-side", side, middle, 1);
        shot(steps, mc, name + "-three-quarter", behind, middle, 1);
        shot(steps, mc, name + "-far-side", middle.add(-1.6, 0.7, 2.6), middle, 1);
        eyes(steps, mc, name + "-eyes");
        steps.add(new Step(PREFIX + "-" + name + "-wheel", 4, () -> DevGame.openScreen(mc, new LimbWheelScreen(held))));
        steps.add(new Step(PREFIX + "-" + name + "-wheel-shot", 1, () -> {
            DevAutoTest.shot(mc, "spider-" + name + "-wheel");
            DevGame.closeScreen(mc);
        }));
        film(steps, mc, name + "-front-legs", Limb.RIGHT_ARM, side, middle, 4, 9, 15, 19, 22, 24, 27, 32, 35, 37, 40, 46);
        film(steps, mc, name + "-hind-legs", Limb.LEFT_LEG, null, middle, 9, 16, 21, 24, 28, 33, 36, 39, 45);
        shot(steps, mc, name + "-two-pairs", behind, middle, 1);
        film(steps, mc, name + "-head", Limb.HEAD, side, middle, 8, 16, 22, 26, 29, 31, 36, 44, 51, 53, 56);
        steps.add(new Step(PREFIX + "-" + name + "-dead", 0, () -> DevAutoTest.waitUntil("the spider dead and let go", 60,
                () -> GrabClient.timing(mc.player) == null && (held == null || held.isDeadOrDying()))));
        for (int i = 0; i < 4; i++) {
            shot(steps, mc, name + "-corpse" + i, new Vec3(GRAB_X - 2.0, Y + 1.5, Z - 0.6), new Vec3(GRAB_X, Y + 0.3, Z + 1.4), i == 3 ? 60 : 4);
        }
        shot(steps, mc, name + "-corpse-front", new Vec3(GRAB_X + 2.6, Y + 1.7, Z + 1.0), new Vec3(GRAB_X, Y + 0.2, Z + 2.2), 1);
        shot(steps, mc, name + "-corpse-far", new Vec3(GRAB_X - 1.4, Y + 1.5, Z + 4.4), new Vec3(GRAB_X, Y + 0.2, Z + 2.2), 1);
        steps.add(new Step(PREFIX + "-" + name + "-head-find", 2, () -> {
            if (Corpses.count() == 0) DevAutoTest.fail("no corpse of the " + kind);
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof SeveredLimb head && head.limb().isHead()) DevCamera.lookAt(head.position().add(-0.8, 0.7, -0.9), head.position().add(0.0, 0.2, 0.0));
            }
        }));
        steps.add(new Step(PREFIX + "-" + name + "-head-shot", 0, () -> DevAutoTest.shot(mc, "spider-" + name + "-head-landed")));
    }

    /** Let go with only the first leg of the pair torn off: the second must fall too. */
    private static void letGoBetween(List<Step> steps, Minecraft mc) {
        take(steps, mc, "spider", "between");
        steps.add(new Step(PREFIX + "-between-tear", GrabTuning.SPIDER_FIRST_SNAP_TICK + 7, () -> GrabClient.tear(Limb.LEFT_ARM)));
        steps.add(new Step(PREFIX + "-between-let-go", 6, () -> {
            if (held == null || LimbPresence.isPresent(held, Limb.LEFT_ARM)) DevAutoTest.fail("the first leg is not off yet");
            DevAutoTest.press(KeyBindings.GRAB);
        }));
        steps.add(new Step(PREFIX + "-between-check", 0, () -> {
            int legs = 0;
            for (Entity entity : mc.level.entitiesForRendering()) if (entity instanceof SeveredLimb leg && held != null && leg.owner().equals(held.getUUID())) legs++;
            if (legs != 2) DevAutoTest.fail(legs + " legs fell, not both of the pair");
            if (GrabClient.timing(mc.player) != null) DevAutoTest.fail("still held");
        }));
        shot(steps, mc, "between-let-go", new Vec3(GRAB_X - 2.6, Y + 1.3, Z - 0.4), new Vec3(GRAB_X, Y + 0.4, Z + 1.4), 1);
    }

    private static void take(List<Step> steps, Minecraft mc, String kind, String name) {
        steps.add(new Step(PREFIX + "-" + name, 20, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            Corpses.clear();
            Blood.clear();
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 %d", GRAB_X, Y, Z, kind.equals("spider") ? 14 : 25));
            summon(mc, kind, GRAB_X, Z + reach(kind), "NoAI:1b,", "grab");
        }));
        steps.add(new Step(PREFIX + "-" + name + "-take", 0, () -> {
            held = at(mc, GRAB_X, Z + reach(kind));
            if (held == null) DevAutoTest.fail("no " + kind + " to grab");
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the " + kind + " held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step(PREFIX + "-" + name + "-held", 12, () -> {}));
    }

    /** How far ahead one stands to be grabbed: a cave spider is low. */
    private static double reach(String kind) {
        return kind.equals("spider") ? 1.6 : 1.0;
    }

    /** {@code limb} torn off, shot so many {@code ticks} into the tear, from {@code from} (null: the grabber's eyes). */
    private static void film(List<Step> steps, Minecraft mc, String name, Limb limb, @Nullable Vec3 from, Vec3 at, int... ticks) {
        steps.add(new Step(PREFIX + "-" + name, 0, () -> {
            if (from == null) DevCamera.lookAt(null, Vec3.ZERO);
            else DevCamera.lookAt(from, at);
            mc.options.setCameraType(from == null ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            GrabClient.tear(limb);
            DevAutoTest.waitUntil("the tear", 20, () -> {
                GrabClient.Timing timing = GrabClient.timing(mc.player);
                return timing != null && timing.tearing() == limb;
            });
        }));
        for (int tick : ticks) {
            steps.add(new Step(PREFIX + "-" + name + "-wait" + tick, 0, () -> DevAutoTest.waitUntil("tick " + tick, 60, () -> {
                GrabClient.Timing timing = GrabClient.timing(mc.player);
                return timing == null || timing.tearing() == null || timing.sinceTear() >= tick;
            })));
            steps.add(new Step(PREFIX + "-" + name + "-shot" + tick, 0, () -> DevAutoTest.shot(mc, format("spider-%s-%02d", name, tick))));
        }
        steps.add(new Step(PREFIX + "-" + name + "-done", 6, () -> DevAutoTest.waitUntil("the end of the tear", 60, () -> {
            GrabClient.Timing timing = GrabClient.timing(mc.player);
            return timing == null || timing.tearing() == null;
        })));
    }

    private static void shot(List<Step> steps, Minecraft mc, String name, Vec3 from, Vec3 at, int wait) {
        steps.add(new Step(PREFIX + "-" + name, wait, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(from, at);
        }));
        steps.add(new Step(PREFIX + "-" + name + "-shot", 0, () -> DevAutoTest.shot(mc, "spider-" + name)));
    }

    private static void eyes(List<Step> steps, Minecraft mc, String name) {
        steps.add(new Step(PREFIX + "-" + name, 3, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        steps.add(new Step(PREFIX + "-" + name + "-shot", 0, () -> DevAutoTest.shot(mc, "spider-" + name)));
    }

    private static void summon(Minecraft mc, String kind, double x, double z, String extra, String name) {
        DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {%sPersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\",\"%s_%s\"]}",
                kind, x, Y, z, extra, TAG, TAG, name));
    }

    @Nullable
    private static LivingEntity at(Minecraft mc, double x, double z) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof Spider spider && Math.abs(spider.getX() - x) < 0.3 && Math.abs(spider.getZ() - z) < 0.3) return spider;
        }
        return null;
    }

    /** The spider walking on six legs. */
    @Nullable
    private static LivingEntity tagless(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof Spider spider && !LimbPresence.isPresent(spider, Limb.RIGHT_ARM) && LimbPresence.isPresent(spider, Limb.RIGHT_LEG)) return spider;
        }
        return null;
    }

    private static String format(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
