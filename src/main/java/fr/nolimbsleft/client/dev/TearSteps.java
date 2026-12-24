package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestMannequin;
*///?}

/**
 * Tearing a limb off, filmed every other tick from the hand's reach to its return ({@code tear-<take>-<tick>}):
 * a zombie's arm and leg from several places (the grabber's own eyes too), then bodies of other kinds
 * (bone, thin, armoured, a baby, a player's model), gore off, arms of normal length, and letting go half way. Run alone (
 * {@code <MOD ID>_AUTOTEST_FROM=tear}), every tick is filmed. Checks that each limb went. Then the same for heads
 * ({@link #headSteps}, {@code FROM=tear-heads}), to the thrown head lying on the ground.
 */
final class TearSteps {

    private static final double X = 300.5;
    private static final double Y = -60.0;
    private static final double Z = 100.5;
    private static final String TAG = "nolimbsleft_tear";
    private static final int ZOOMED_FOV = 40;
    /** How long a take is filmed from the start of the tear (ticks). */
    private static final int FILMED = 54;
    private static final int FILMED_HEAD = 100;
    private static final int NEVER = Integer.MAX_VALUE;

    /** Where a take is filmed from; {@link #EYES}: the grabber's own view. */
    private enum View {
        SIDE(new Vec3(2.9, 2.7, 2.9), new Vec3(0.5, 1.95, 1.4)),
        SHOULDER(new Vec3(-1.0, 3.3, -0.8), new Vec3(0.45, 1.9, 1.4)),
        BACK(new Vec3(0.9, 2.3, 4.3), new Vec3(0.35, 1.9, 1.4)),
        LEG(new Vec3(-2.9, 1.9, 2.8), new Vec3(-0.4, 1.3, 1.3)),
        LEG_FRONT(new Vec3(2.9, 1.1, 1.0), new Vec3(0.2, 1.3, 1.3)),
        HEAD_SIDE(new Vec3(3.9, 2.7, 1.9), new Vec3(0.0, 2.15, 0.9)),
        HEAD_FACE(new Vec3(-1.5, 3.0, -1.5), new Vec3(0.1, 2.3, 1.4)),
        HEAD_BACK(new Vec3(-1.3, 3.0, 4.6), new Vec3(0.0, 2.2, 1.2)),
        NECK(new Vec3(1.9, 2.0, 0.9), new Vec3(0.0, 2.05, 1.45)),
        EYES(Vec3.ZERO, Vec3.ZERO);

        private final Vec3 from;
        private final Vec3 at;

        View(Vec3 from, Vec3 at) {
            this.from = from;
            this.at = at;
        }
    }

    /** One limb torn off one body: what to summon (with which data), which limb, seen from where; let go of {@code letGoAt} ticks into it, if before it is off. */
    private record Take(String name, String kind, String data, Limb limb, View view, boolean gore, boolean longArms, int letGoAt) {

        Take(String name, String kind, String data, Limb limb, View view) {
            this(name, kind, data, limb, view, true, true, NEVER);
        }

        Take(String name, Limb limb, View view, boolean gore, boolean longArms) {
            this(name, "zombie", GROWN, limb, view, gore, longArms, NEVER);
        }
    }

    private static final String GROWN = ",IsBaby:0b";
    //? if >=26.1 {
    /*private static final String ARMOUR = ",IsBaby:0b,equipment:{chest:{id:\"minecraft:iron_chestplate\",count:1},legs:{id:\"minecraft:iron_leggings\",count:1}}";
    *///?} else {
    private static final String ARMOUR = ",IsBaby:0b,ArmorItems:[{},{id:\"minecraft:iron_leggings\",Count:1b,count:1},{id:\"minecraft:iron_chestplate\",Count:1b,count:1},{}]";
    //?}

    private static final List<Take> TAKES = List.of(
            new Take("arm-side", "zombie", GROWN, Limb.RIGHT_ARM, View.SIDE),
            new Take("arm-shoulder", "zombie", GROWN, Limb.RIGHT_ARM, View.SHOULDER),
            new Take("arm-back", "zombie", GROWN, Limb.RIGHT_ARM, View.BACK),
            new Take("arm-eyes", "zombie", GROWN, Limb.RIGHT_ARM, View.EYES),
            new Take("leg-side", "zombie", GROWN, Limb.LEFT_LEG, View.LEG),
            new Take("leg-front", "zombie", GROWN, Limb.RIGHT_LEG, View.LEG_FRONT),
            new Take("leg-eyes", "zombie", GROWN, Limb.LEFT_LEG, View.EYES),
            //? if >=26.1 {
            /*new Take("player-arm", "mannequin", "", Limb.RIGHT_ARM, View.SIDE),
            new Take("player-leg", "mannequin", "", Limb.LEFT_LEG, View.LEG),
            *///?}
            new Take("skeleton-arm", "skeleton", "", Limb.RIGHT_ARM, View.SIDE),
            new Take("skeleton-leg", "skeleton", "", Limb.LEFT_LEG, View.LEG),
            new Take("enderman-arm", "enderman", "", Limb.RIGHT_ARM, View.SIDE),
            new Take("villager-arm", "vindicator", "", Limb.RIGHT_ARM, View.SIDE),
            new Take("stand-arm", "armor_stand", ",ShowArms:1b", Limb.RIGHT_ARM, View.SIDE),
            new Take("baby-arm", "zombie", ",IsBaby:1b", Limb.RIGHT_ARM, View.SIDE),
            new Take("armoured-arm", "zombie", ARMOUR, Limb.RIGHT_ARM, View.SIDE),
            new Take("plain-arm", Limb.RIGHT_ARM, View.SIDE, false, true),
            new Take("plain-leg", Limb.LEFT_LEG, View.LEG, false, true),
            new Take("short-arm", Limb.RIGHT_ARM, View.SIDE, true, false),
            new Take("short-leg", Limb.LEFT_LEG, View.LEG, true, false),
            new Take("short-eyes", Limb.RIGHT_ARM, View.EYES, true, false),
            new Take("let-go", "zombie", GROWN, Limb.RIGHT_ARM, View.SIDE, true, true, 21));

    //? if >=26.1 {
    /*private static final String HELMET = ",IsBaby:0b,equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}";
    *///?} else {
    private static final String HELMET = ",IsBaby:0b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",Count:1b,count:1}]";
    //?}

    private static final List<Take> HEADS = List.of(
            new Take("head-side", "zombie", GROWN, Limb.HEAD, View.HEAD_SIDE),
            new Take("head-face", "zombie", GROWN, Limb.HEAD, View.HEAD_FACE),
            new Take("head-back", "zombie", GROWN, Limb.HEAD, View.HEAD_BACK),
            new Take("head-neck", "zombie", GROWN, Limb.HEAD, View.NECK),
            new Take("head-eyes", "zombie", GROWN, Limb.HEAD, View.EYES),
            //? if >=26.1 {
            /*new Take("head-player", "mannequin", "", Limb.HEAD, View.NECK),
            *///?}
            new Take("head-skeleton", "skeleton", "", Limb.HEAD, View.NECK),
            new Take("head-enderman", "enderman", "", Limb.HEAD, View.HEAD_SIDE),
            new Take("head-villager", "vindicator", "", Limb.HEAD, View.NECK),
            new Take("head-stand", "armor_stand", ",ShowArms:1b", Limb.HEAD, View.NECK),
            new Take("head-baby", "zombie", ",IsBaby:1b", Limb.HEAD, View.HEAD_SIDE),
            new Take("head-helmet", "zombie", HELMET, Limb.HEAD, View.HEAD_SIDE),
            new Take("head-plain", Limb.HEAD, View.NECK, false, true),
            new Take("head-short", Limb.HEAD, View.HEAD_SIDE, true, false),
            new Take("head-short-eyes", Limb.HEAD, View.EYES, true, false),
            new Take("head-let-go", "zombie", GROWN, Limb.HEAD, View.HEAD_SIDE, true, true, 20));

    @Nullable
    private static LivingEntity body;
    private static long startedAt;
    private static boolean letGo;
    private static int fov;
    private static String clientSettings = "";
    private static String serverSettings = "";

    private TearSteps() {}

    /** {@code everyTick}: films each tick rather than every other one. */
    static List<Step> steps(Minecraft mc, boolean everyTick) {
        return steps(mc, "tear", TAKES, everyTick);
    }

    static List<Step> headSteps(Minecraft mc, boolean everyTick) {
        return steps(mc, "tear-heads", HEADS, everyTick);
    }

    /** Only a few, for what leaves the hand: how it goes on from there as a thing of its own ({@link KickSteps}). */
    static List<Step> thrownSteps(Minecraft mc) {
        List<Take> takes = new ArrayList<>();
        for (Take take : TAKES) if (List.of("arm-side", "leg-side", "enderman-arm").contains(take.name())) takes.add(take);
        for (Take take : HEADS) if (List.of("head-side", "head-helmet").contains(take.name())) takes.add(take);
        return steps(mc, "tear-thrown", takes, true);
    }

    private static List<Step> steps(Minecraft mc, String name, List<Take> takes, boolean everyTick) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(name, 20, () -> {
            fov = mc.options.fov().get();
            clientSettings = DismemberSteps.read(DismemberSteps.clientSettingsFile());
            serverSettings = DismemberSteps.read(DismemberSteps.serverSettingsFile());
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", X, Y, Z));
        }));
        // The undead would burn in the sun.
        steps.add(new Step(name + "-shade", 40, () ->
                DevGame.command(mc, format("fill %d -55 %d %d -55 %d minecraft:smooth_stone", (int) X - 6, (int) Z - 5, (int) X + 6, (int) Z + 7))));
        for (Take take : takes) take(steps, mc, take, everyTick);
        steps.add(new Step(name + "-end", 5, () -> {
            setting(DismemberSteps.clientSettingsFile(), clientSettings);
            setting(DismemberSteps.serverSettingsFile(), serverSettings);
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "difficulty peaceful");
            DevGame.command(mc, format("fill %d -55 %d %d -55 %d minecraft:air", (int) X - 6, (int) Z - 5, (int) X + 6, (int) Z + 7));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    private static void take(List<Step> steps, Minecraft mc, Take take, boolean everyTick) {
        String name = "tear-" + take.name();
        steps.add(new Step(name, 22, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            Blood.clear();
            Corpses.clear();
            setting(DismemberSteps.clientSettingsFile(), take.gore() ? clientSettings : clientSettings.replace("gore=true", "gore=false"));
            setting(DismemberSteps.serverSettingsFile(), take.longArms() ? serverSettings
                    : serverSettings.replace("grab_long_arms=true", "grab_long_arms=false"));
            // Looking down at a baby, to have it within reach.
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 %d", X, Y, Z, take.data().contains("IsBaby:1b") ? 40 : 5));
            summon(mc, take);
        }));
        steps.add(new Step(name + "-grab", 0, () -> {
            body = null;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity living && kind(entity).equals(take.kind()) && entity.isAlive()
                        && entity.distanceToSqr(X, Y, Z + 1.15) < 0.2) body = living;
            }
            if (body == null) DevAutoTest.fail("no " + take.kind() + " to tear");
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the " + take.kind() + " held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step(name + "-film", 22, () -> {
            View view = take.view();
            if (view == View.EYES) return;
            mc.options.fov().set(ZOOMED_FOV);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Vec3 origin = new Vec3(X, Y, Z);
            DevCamera.lookAt(origin.add(view.from), origin.add(view.at));
        }));
        steps.add(new Step(name + "-go", 0, () -> {
            GrabClient.tear(take.limb());
            DevAutoTest.waitUntil("the tear to begin", 40, () -> {
                GrabClient.Timing timing = GrabClient.timing(mc.player);
                if (timing == null || timing.tearing() == null) return false;
                startedAt = mc.level.getGameTime() - Math.round(timing.sinceTear());
                letGo = false;
                return true;
            });
        }));
        for (int i = 0; i < (take.limb().isHead() ? FILMED_HEAD : FILMED); i++) {
            steps.add(new Step(name + "-shot", 0, () -> {
                int tick = (int) (mc.level.getGameTime() - startedAt);
                if (tick >= take.letGoAt() && !letGo) {
                    letGo = true;
                    DevAutoTest.press(KeyBindings.GRAB);
                }
                if (everyTick || tick % 2 == 0) DevAutoTest.shot(mc, format("%s-%02d", name, tick));
            }));
        }
        steps.add(new Step(name + "-done", 5, () -> {
            // A mob dies of losing its head, and is forgotten then.
            boolean lost = body != null && (!LimbPresence.isPresent(body, take.limb()) || take.limb().isHead() && !body.isAlive());
            if (lost == letGo) {
                DevAutoTest.fail("the " + take.kind() + (letGo ? " lost its " : " still has its ") + take.limb().id());
            }
            if (GrabClient.timing(mc.player) != null) DevAutoTest.press(KeyBindings.GRAB);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
        }));
        steps.add(new Step(name + "-clear", 22, () -> DevGame.command(mc, "kill @e[type=minecraft:item]")));
    }

    private static void summon(Minecraft mc, Take take) {
        //? if >=26.1 {
        /*if (take.kind().equals("mannequin")) {
            TestMannequin.summon(mc, X, Y, Z + 1.15, TAG);
            return;
        }
        *///?}
        DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\"]%s}",
                take.kind(), X, Y, Z + 1.15, TAG, take.data()));
    }

    /** Writes a settings file, if it is not so already (it is read again within a second). */
    private static void setting(Path file, String content) {
        if (!DismemberSteps.read(file).equals(content)) DismemberSteps.write(file, content);
    }

    private static String kind(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
