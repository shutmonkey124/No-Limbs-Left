package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.grab.GrabTuning;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestMannequin;
import fr.nolimbsleft.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.nolimbsleft.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * The split in half filmed every other tick, to judge its motion: only with the environment variable
 * {@code LIMBBYLIMB_AUTOTEST_SPLIT_FILM}, a list of {@code body/view} (and
 * {@code LIMBBYLIMB_AUTOTEST_FROM=film}). Bodies: {@code zombie}, {@code maimed}, {@code armoured},
 * {@code skeleton}, {@code vindicator}, {@code piglin}, {@code enderman}, {@code mannequin} (26.x), with
 * {@code -bloodless} for gore off, or the ground they fall on: {@code -ledge} (nothing half a block to either side),
 * {@code -steps} (down half a block at a time), {@code -wall} (close on one side), {@code -walked} (flat; then the player walks
 * through a half). Views: {@code front}, {@code back}, {@code side}, {@code first} (the
 * grabber's own). Screenshots {@code film-<body>-<view>-<tick>}, then the halves on the ground from
 * every side and close up, {@code film-<body>-<view>-laid-*}. Checks: two halves, that come to rest, near where they
 * fell, on the ground there.
 */
final class SplitFilm {

    private static final String FILMS = System.getenv().getOrDefault("LIMBBYLIMB_AUTOTEST_SPLIT_FILM", "");
    private static final int EVERY_TICKS = 2;
    private static final double X = 280.5;
    private static final double Y = -60.0;
    private static final double Z = 100.5;
    private static final Vec3 MIDDLE = new Vec3(X, Y + 1.0, Z + 1.5);
    private static final String TAG = "nolimbsleft_split_film";
    private static final String BLOODLESS = "-bloodless";

    private static final List<String> GROUNDS = List.of("-ledge", "-steps", "-wall", "-walked");
    /** Filmed from here on where the ground is what matters, and for this long after the body is let go. */
    private static final int FALL_FROM = GrabTuning.SPLIT_APART_TICK - 3;
    private static final int FILM_ON = 16;
    private static final int WALK_TICKS = 26;

    private static int filmed;
    private static int over;
    private static List<Vec3> before = List.of();

    private SplitFilm() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        if (FILMS.isEmpty()) return steps;
        steps.add(new Step("film", 40, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "clear @s");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
        }));
        // High up: shade against the sun, without darkening the ground.
        steps.add(new Step("film-shade", 40, () ->
                DevGame.command(mc, format("fill %d -52 %d %d -52 %d minecraft:smooth_stone", (int) X - 5, (int) Z - 4, (int) X + 5, (int) Z + 6))));
        for (String film : FILMS.split(",")) film(steps, mc, film.substring(0, film.indexOf('/')), film.substring(film.indexOf('/') + 1));
        steps.add(new Step("film-end", 5, () -> {
            ClientConfig.setGore(true);
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    private static void film(List<Step> steps, Minecraft mc, String body, String view) {
        String name = "film-" + body + "-" + view;
        steps.add(new Step(name + "-summon", 25, () -> {
            SplitRemains.clear();
            Blood.clear();
            ClientConfig.setGore(!body.contains(BLOODLESS));
            ground(mc, ground(body));
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
            summon(mc, body.replace(BLOODLESS, "").replace(ground(body), ""));
        }));
        steps.add(new Step(name + "-hold", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the " + body + " held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step(name + "-place", 25, () -> {
            if (view.equals("first")) return;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(switch (view) {
                case "front" -> new Vec3(X - 0.75, Y + 2.45, Z + 0.2);
                case "above" -> new Vec3(X, Y + 5.2, Z + 0.9);
                case "far" -> new Vec3(X + 0.6, Y + 2.6, Z + 6.0);
                case "side" -> new Vec3(X + 2.9, Y + 1.6, Z + 1.5);
                default -> new Vec3(X + 0.9, Y + 2.0, Z + 4.4);
            }, view.equals("far") ? new Vec3(X, Y - 0.1, Z + 1.5) : MIDDLE);
        }));
        steps.add(new Step(name + "-split", 0, () -> {
            filmed = ground(body).isEmpty() ? -1 : FALL_FROM;
            over = 0;
            GrabClient.split();
            DevAutoTest.watch(() -> frame(mc, name));
            DevAutoTest.waitUntil("the " + body + " split and let go", 200, () -> over > FILM_ON);
        }));
        steps.add(new Step(name + "-over", 0, () -> {
            DevAutoTest.watch(() -> {});
            DevAutoTest.waitUntil("the halves of the " + body + " still", 200, SplitRemains::areStill);
        }));
        steps.add(new Step(name + "-still", 2, () -> {
            if (SplitRemains.count() != 2) DevAutoTest.fail(SplitRemains.count() + " halves of the " + body);
            DevAutoTest.log("halves of " + name + " at " + SplitRemains.places());
            for (Vec3 place : SplitRemains.places()) {
                if (place.distanceTo(MIDDLE) > 6.0) DevAutoTest.fail("a half of the " + body + " went off to " + place);
            }
        }));
        if (ground(body).equals("-walked")) walk(steps, mc, name);
        look(steps, mc, name + "-laid-above", new Vec3(X, Y + 3.6, Z + 0.6));
        look(steps, mc, name + "-laid-behind", new Vec3(X - 0.4, Y + 1.5, Z + 4.4));
        look(steps, mc, name + "-laid-east", new Vec3(X + 0.15, Y + 0.8, Z + 0.7));
        look(steps, mc, name + "-laid-west", new Vec3(X - 0.15, Y + 0.8, Z + 0.7));
        look(steps, mc, name + "-laid-hip-east", new Vec3(X + 0.2, Y + 1.0, Z + 0.6));
        look(steps, mc, name + "-laid-hip-west", new Vec3(X - 0.2, Y + 1.0, Z + 0.6));
        look(steps, mc, name + "-laid-hip-back-east", new Vec3(X + 0.2, Y + 0.9, Z + 2.4));
        look(steps, mc, name + "-laid-hip-back-west", new Vec3(X - 0.2, Y + 0.9, Z + 2.4));
        steps.add(new Step(name + "-clear", 3, () -> {
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "clear @s");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
        }));
    }

    /** The player walks into the half on their left, and through it. */
    private static void walk(List<Step> steps, Minecraft mc, String name) {
        steps.add(new Step(name + "-walk", 5, () -> {
            before = SplitRemains.places();
            Vec3 half = before.get(0);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", half.x, Y, half.z - 2.2));
            DevCamera.lookAt(new Vec3(X - 3.0, Y + 2.2, Z + 2.0), new Vec3(half.x, Y + 0.3, half.z + 0.8));
        }));
        for (int i = 0; i < WALK_TICKS; i += 2) {
            int tick = i;
            steps.add(new Step(format("%s-walk-%02d", name, i), 1, () -> {
                mc.options.keyUp.setDown(tick < WALK_TICKS - 6);
                DevAutoTest.shot(mc, format("%s-walk-%02d", name, tick));
            }));
        }
        steps.add(new Step(name + "-walked", 0, () -> {
            mc.options.keyUp.setDown(false);
            DevAutoTest.waitUntil("the shoved half still", 200, SplitRemains::areStill);
        }));
        steps.add(new Step(name + "-walked-check", 0, () -> {
            double way = SplitRemains.places().get(0).distanceTo(before.get(0));
            DevAutoTest.log("a half walked through went " + format("%.2f", way));
            if (way < 0.05) DevAutoTest.fail("a half walked through did not move");
        }));
    }

    private static String ground(String body) {
        for (String ground : GROUNDS) if (body.endsWith(ground)) return ground;
        return "";
    }

    /** Lays the ground to either side of where the body is split. */
    private static void ground(Minecraft mc, String ground) {
        DevGame.command(mc, format("fill %d -60 %d %d -57 %d minecraft:air", (int) X - 6, (int) Z - 4, (int) X + 6, (int) Z + 6));
        DevGame.command(mc, format("fill %d -63 %d %d -62 %d minecraft:dirt", (int) X - 6, (int) Z - 4, (int) X + 6, (int) Z + 6));
        DevGame.command(mc, format("fill %d -61 %d %d -61 %d minecraft:grass_block", (int) X - 6, (int) Z - 4, (int) X + 6, (int) Z + 6));
        if (ground.equals("-wall")) strip(mc, 2, 2, -60, -58, "minecraft:smooth_stone");
        for (int side = -1; side <= 1; side += 2) {
            if (ground.equals("-ledge")) strip(mc, side, 5 * side, -61, -61, "minecraft:air");
            if (!ground.equals("-steps")) continue;
            strip(mc, side, side, -61, -61, "minecraft:smooth_stone_slab");
            strip(mc, 2 * side, 5 * side, -61, -61, "minecraft:air");
            strip(mc, 3 * side, 3 * side, -62, -62, "minecraft:smooth_stone_slab");
            strip(mc, 4 * side, 5 * side, -62, -62, "minecraft:air");
        }
    }

    private static void strip(Minecraft mc, int from, int to, int bottom, int top, String block) {
        DevGame.command(mc, format("fill %d %d %d %d %d %d %s", (int) X + Math.min(from, to), bottom, (int) Z - 4, (int) X + Math.max(from, to), top, (int) Z + 6, block));
    }

    private static void look(List<Step> steps, Minecraft mc, String name, Vec3 from) {
        steps.add(new Step(name, 3, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            double reach = name.contains("hip") ? 0.8 : 1.0;
            DevCamera.lookAt(from, name.endsWith("east") ? new Vec3(X + reach, Y + 0.1, Z + 1.5)
                    : name.endsWith("west") ? new Vec3(X - reach, Y + 0.1, Z + 1.5) : new Vec3(X, Y + 0.1, Z + 1.5));
        }));
        steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
    }

    /** One tick of the film: what was drawn during the last one. */
    private static void frame(Minecraft mc, String name) {
        GrabClient.Timing timing = GrabClient.timing(mc.player);
        if (timing == null && SplitRemains.count() > 0) over++;
        if (over == 0 && (timing == null || Float.isNaN(timing.sinceSplit()))) return;
        int tick = over > 0 ? GrabTuning.SPLIT_KILL_TICK + over : Math.round(timing.sinceSplit());
        // Every tick of the fall.
        if (tick <= filmed || tick % EVERY_TICKS != 0 && (tick < FALL_FROM || tick > GrabTuning.SPLIT_LAID_TICK)) return;
        filmed = tick;
        DevAutoTest.shot(mc, format("%s-%03d", name, tick));
    }

    private static void summon(Minecraft mc, String body) {
        String nbt = "{NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"" + TAG + "\"]}";
        String target = "@e[tag=" + TAG + ",limit=1,sort=nearest]";
        double z = Z + 1.15;
        switch (body) {
            //? if >=26.1 {
            /*case "mannequin" -> TestMannequin.summon(mc, X, Y, z, TAG);
            *///?}
            case "maimed", "armoured" -> {
                DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f %s", X, Y, z, nbt.replace("{", "{IsBaby:0b,")));
                if (body.equals("maimed")) {
                    DevGame.command(mc, "limb " + target + " right_arm remove");
                    DevGame.command(mc, "limb " + target + " left_leg remove");
                } else {
                    DevGame.command(mc, "item replace entity " + target + " armor.head with minecraft:iron_helmet");
                    DevGame.command(mc, "item replace entity " + target + " armor.chest with minecraft:iron_chestplate");
                    DevGame.command(mc, "item replace entity " + target + " armor.legs with minecraft:iron_leggings");
                    DevGame.command(mc, "item replace entity " + target + " armor.feet with minecraft:iron_boots");
                }
            }
            case "zombie" -> DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f %s", X, Y, z, nbt.replace("{", "{IsBaby:0b,")));
            default -> DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f %s", body, X, Y, z, nbt));
        }
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
