package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bodies dead of losing their head, that stay ({@code client.corpse}): a line of them (flesh, bone, an
 * illager, an enderman, a baby, armoured, maimed, crawling) beheaded at once, their fall filmed tick by
 * tick, then each up close; their entities gone, each still drawn, whole mobs of the same kinds
 * unharmed by the models they share; the block under one broken; one between walls, one on a ledge; one let
 * go by a grabber; the local player's, twice, still there once they are back; without gore; and all of them
 * sinking at the end. Screenshots {@code corpse-*}.
 */
final class CorpseSteps {

    private static final double X = 340.5;
    private static final double Y = -60.0;
    private static final double Z = 60.5;
    private static final double SPACING = 2.5;
    private static final String TAG = "nolimbsleft_corpse";
    private static final String BODIES = "@e[tag=" + TAG + "]";
    private static final int FILMED = 26;
    private static final int ZOOMED_FOV = 45;
    private static final String GROWN = ",IsBaby:0b";
    //? if >=26.1 {
    /*private static final String ARMOUR = ",IsBaby:0b,equipment:{chest:{id:\"minecraft:iron_chestplate\",count:1},legs:{id:\"minecraft:iron_leggings\",count:1},feet:{id:\"minecraft:iron_boots\",count:1},mainhand:{id:\"minecraft:iron_sword\",count:1}},drop_chances:{chest:2f,mainhand:0f}";
    *///?} else {
    private static final String ARMOUR = ",IsBaby:0b,ArmorItems:[{id:\"minecraft:iron_boots\",Count:1b,count:1},{id:\"minecraft:iron_leggings\",Count:1b,count:1},{id:\"minecraft:iron_chestplate\",Count:1b,count:1},{}],ArmorDropChances:[0f,0f,2f,0f],HandItems:[{id:\"minecraft:iron_sword\",Count:1b,count:1},{}],HandDropChances:[0f,0f]";
    //?}

    /** A body of the line: what it is, with which data, and which limbs it has lost before its head. */
    private record Body(String name, String kind, String data, String... lost) {}

    private static final List<Body> LINE = List.of(
            new Body("zombie", "zombie", GROWN),
            new Body("skeleton", "skeleton", ""),
            new Body("pillager", "pillager", ""),
            new Body("enderman", "enderman", ""),
            new Body("baby", "zombie", ",IsBaby:1b"),
            new Body("armoured", "zombie", ARMOUR),
            new Body("maimed", "zombie", GROWN, "right_arm", "left_leg"),
            new Body("crawling", "zombie", GROWN, "right_leg", "left_leg"));

    private static final LivingEntity[] BEHEADED = new LivingEntity[LINE.size()];
    @Nullable
    private static LivingEntity held;
    @Nullable
    private static LocalPlayer firstLife;
    @Nullable
    private static LocalPlayer secondLife;
    private static int before;
    private static int fov;
    private static String clientSettings = "";

    private CorpseSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("corpse", 20, () -> {
            fov = mc.options.fov().get();
            clientSettings = DismemberSteps.read(DismemberSteps.clientSettingsFile());
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", x(3), Y, Z - 14.0));
            Corpses.clear();
        }));
        // The undead would burn in the sun.
        steps.add(new Step("corpse-shade", 40, () -> DevGame.command(mc, format("fill %d -54 %d %d -54 %d minecraft:sea_lantern",
                (int) X - 6, (int) Z - 8, (int) x(LINE.size()) + 12, (int) Z + 8))));
        steps.add(new Step("corpse-line", 30, () -> {
            for (int i = 0; i < LINE.size(); i++) summon(mc, LINE.get(i).kind(), x(i), Z, tag(i), LINE.get(i).data());
        }));
        steps.add(new Step("corpse-maim", 30, () -> {
            for (int i = 0; i < LINE.size(); i++) {
                BEHEADED[i] = body(mc, x(i), Z);
                if (BEHEADED[i] == null) DevAutoTest.fail("no " + LINE.get(i).name() + " to behead");
                for (String limb : LINE.get(i).lost()) DevGame.command(mc, "limb @e[tag=" + tag(i) + "] " + limb + " remove");
            }
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.fov().set(ZOOMED_FOV + 20);
            DevCamera.lookAt(new Vec3(x(3) + SPACING / 2, Y + 4.2, Z - 10.5), new Vec3(x(3) + SPACING / 2, Y + 0.8, Z));
        }));
        steps.add(new Step("corpse-whole-shot", 2, () -> DevAutoTest.shot(mc, "corpse-whole")));
        steps.add(new Step("corpse-behead", 0, () -> DevGame.command(mc, "limb " + BODIES + " head remove")));
        for (int i = 0; i < FILMED; i++) {
            String name = format("corpse-fall-%02d", i);
            steps.add(new Step("corpse-fall", 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("corpse-lying", 40, () -> {}));
        steps.add(new Step("corpse-lying-check", 2, () -> {
            DevAutoTest.shot(mc, "corpse-lying");
            for (int i = 0; i < LINE.size(); i++) checkKept(mc, BEHEADED[i], LINE.get(i).name());
            LivingEntity armoured = BEHEADED[index("armoured")];
            if (armoured != null && armoured.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) DevAutoTest.fail("the corpse's chestplate is gone");
            // Out of the way of the close views.
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
        }));
        for (int i = 0; i < LINE.size(); i++) {
            int body = i;
            for (String view : new String[] {"side", "neck"}) {
                String name = "corpse-close-" + LINE.get(i).name() + "-" + view;
                steps.add(new Step(name, 3, () -> {
                    if (BEHEADED[body] == null) return;
                    mc.options.fov().set(ZOOMED_FOV);
                    Vec3 at = BEHEADED[body].position();
                    Vec3 from = view.equals("side") ? new Vec3(0.3, 1.7, -3.2) : new Vec3(1.1, 0.75, 2.4);
                    DevCamera.lookAt(at.add(from), at.add(0.0, 0.1, 0.0));
                }));
                steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
            }
        }

        // Whole ones of the same kinds, drawn with the models the corpses are.
        steps.add(new Step("corpse-others", 25, () -> {
            for (int i = 0; i < 6; i++) summon(mc, LINE.get(i).kind(), x(i) + SPACING / 2, Z + 1.0, TAG + "_other", LINE.get(i).data());
            mc.options.fov().set(ZOOMED_FOV + 20);
            DevCamera.lookAt(new Vec3(x(3), Y + 3.0, Z - 9.0), new Vec3(x(3), Y + 0.8, Z));
        }));
        steps.add(new Step("corpse-others-shot", 0, () -> {
            DevAutoTest.shot(mc, "corpse-others");
            DevGame.command(mc, "kill @e[tag=" + TAG + "_other]");
        }));

        // The ground under one goes.
        steps.add(new Step("corpse-dig", 0, () -> {
            DevGame.command(mc, format("fill %d -62 %d %d -61 %d minecraft:air", (int) x(0) - 2, (int) Z - 2, (int) x(0) + 2, (int) Z + 3));
            if (BEHEADED[0] != null) DevAutoTest.waitUntil("the corpse fallen two blocks", 60, () -> BEHEADED[0].getY() < Y - 1.9);
        }));
        steps.add(new Step("corpse-dug", 3, () -> {
            DevCamera.lookAt(new Vec3(x(0) + 0.5, Y + 2.5, Z - 3.0), new Vec3(x(0), Y - 1.8, Z));
        }));
        steps.add(new Step("corpse-dug-shot", 0, () -> DevAutoTest.shot(mc, "corpse-dug")));

        tightSpots(steps, mc);
        heldBody(steps, mc);
        ownBody(steps, mc);

        // Without gore: nothing red.
        steps.add(new Step("corpse-plain", 25, () -> {
            DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings.replace("gore=true", "gore=false"));
            Blood.clear();
            Corpses.clear();
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            summon(mc, "zombie", x(3), Z, TAG + "_plain", GROWN);
        }));
        steps.add(new Step("corpse-plain-behead", 50, () -> {
            DevGame.command(mc, "limb @e[tag=" + TAG + "_plain] head remove");
            mc.options.fov().set(ZOOMED_FOV);
            DevCamera.lookAt(new Vec3(x(3) + 1.5, Y + 1.5, Z + 3.5), new Vec3(x(3), Y + 0.1, Z + 0.5));
        }));
        steps.add(new Step("corpse-plain-shot", 0, () -> {
            DevAutoTest.shot(mc, "corpse-plain");
            if (!Blood.drops().isEmpty()) DevAutoTest.fail("a corpse bled without gore");
            if (Corpses.count() != 1) DevAutoTest.fail("no corpse without gore");
            DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings);
        }));

        steps.add(new Step("corpse-sink", 20, Corpses::sinkAll));
        steps.add(new Step("corpse-sinking-shot", 25, () -> DevAutoTest.shot(mc, "corpse-sinking")));
        steps.add(new Step("corpse-end", 5, () -> {
            if (Corpses.count() != 0) DevAutoTest.fail(Corpses.count() + " corpses left at the end of their time");
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, "kill " + BODIES);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "difficulty peaceful");
            DevGame.command(mc, format("fill %d -54 %d %d -54 %d minecraft:air", (int) X - 6, (int) Z - 8, (int) x(LINE.size()) + 12, (int) Z + 8));
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /** Between two walls, a body lies along them; on a ledge, on what there is of it. */
    private static void tightSpots(List<Step> steps, Minecraft mc) {
        double corridor = x(LINE.size()) + 2.0;
        double ledge = corridor + 5.0;
        steps.add(new Step("corpse-tight", 10, () -> {
            Corpses.clear();
            int cx = (int) corridor;
            int z = (int) Z;
            // The corridor runs east to west, across the way the body faces.
            DevGame.command(mc, format("fill %d -60 %d %d -59 %d minecraft:glass", cx - 2, z - 1, cx + 2, z - 1));
            DevGame.command(mc, format("fill %d -60 %d %d -59 %d minecraft:glass", cx - 2, z + 1, cx + 2, z + 1));
            DevGame.command(mc, format("fill %d -60 %d %d -59 %d minecraft:stone", (int) ledge - 1, z - 2, (int) ledge + 1, z));
        }));
        steps.add(new Step("corpse-tight-bodies", 25, () -> {
            summon(mc, "zombie", corridor, Z, tag(0) + "_tight", GROWN);
            DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,IsBaby:0b,Rotation:[180f,0f],Tags:[\"%s\"]}",
                    ledge, Y + 2.0, Z + 0.1, tag(0) + "_tight"));
        }));
        steps.add(new Step("corpse-tight-behead", 45, () -> {
            DevGame.command(mc, "limb @e[tag=" + tag(0) + "_tight] head remove");
            mc.options.fov().set(ZOOMED_FOV + 15);
            DevCamera.lookAt(new Vec3(corridor + 2.5, Y + 4.5, Z - 5.5), new Vec3(corridor + 2.5, Y + 0.8, Z));
        }));
        steps.add(new Step("corpse-tight-shot", 0, () -> {
            DevAutoTest.shot(mc, "corpse-tight");
            if (Corpses.count() != 2) DevAutoTest.fail(Corpses.count() + " corpses between the walls and on the ledge, not 2");
        }));
    }

    /** From the grabber's hands to the ground, tick by tick. */
    private static void heldBody(List<Step> steps, Minecraft mc) {
        double x = X - 3.0;
        steps.add(new Step("corpse-held", 22, () -> {
            Corpses.clear();
            Blood.clear();
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", x, Y, Z - 5.0));
            summon(mc, "zombie", x, Z - 3.85, TAG + "_held", GROWN);
        }));
        steps.add(new Step("corpse-held-grab", 0, () -> {
            held = body(mc, x, Z - 3.85);
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the zombie held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("corpse-held-film", 22, () -> {
            mc.options.fov().set(ZOOMED_FOV);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(x + 4.6, Y + 2.4, Z - 3.6), new Vec3(x, Y + 0.95, Z - 3.2));
        }));
        steps.add(new Step("corpse-held-head", GrabTuning.HEAD_SNAP_TICK + 18, () -> GrabClient.tear(Limb.HEAD)));
        for (int i = 0; i < 40; i++) {
            String name = format("corpse-held-%02d", i);
            steps.add(new Step("corpse-held-shot", 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("corpse-held-check", 15, () -> {
            checkKept(mc, held, "zombie let go");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 50", x, Y, Z - 5.0));
            // Nobody there any more, as far as the grab is concerned.
            DevAutoTest.press(KeyBindings.GRAB);
        }));
        steps.add(new Step("corpse-held-eyes", 0, () -> {
            DevAutoTest.shot(mc, "corpse-held-eyes");
            if (GrabClient.timing(mc.player) != null) DevAutoTest.fail("a corpse was grabbed");
        }));
    }

    /** The local player's own body, seen lying from outside, still there once they respawned; then a second one beside it. */
    private static void ownBody(List<Step> steps, Minecraft mc) {
        double x = X - 3.0;
        steps.add(new Step("corpse-own", 10, () -> {
            Corpses.clear();
            Blood.clear();
            DevGame.gameRule(mc, "doImmediateRespawn", false);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 180 0", x, Y, Z - 4.0));
            DevGame.command(mc, format("spawnpoint @s %d %d %d", (int) x + 3, (int) Y, (int) Z - 4));
            DevGame.command(mc, "item replace entity @s armor.chest with minecraft:diamond_chestplate");
            DevGame.command(mc, "item replace entity @s armor.feet with minecraft:golden_boots");
            mc.options.fov().set(ZOOMED_FOV + 10);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(x + 1.0, Y + 2.6, Z - 9.5), new Vec3(x + 1.0, Y + 0.6, Z - 4.0));
        }));
        steps.add(new Step("corpse-own-behead", 0, () -> {
            firstLife = mc.player;
            before = Corpses.count();
            DevGame.command(mc, "limb @s head remove");
        }));
        for (int i = 0; i < FILMED; i++) {
            String name = format("corpse-own-fall-%02d", i);
            steps.add(new Step("corpse-own-fall", 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("corpse-own-dead", 10, () -> {
            checkKept(mc, firstLife, "player");
            mc.player.respawn();
            DevAutoTest.waitUntil("the player back", 60, () -> mc.player != firstLife && mc.player.isAlive());
        }));
        steps.add(new Step("corpse-own-back", 5, () -> {
            secondLife = mc.player;
            for (Limb limb : Limb.values()) if (!LimbPresence.isPresent(mc.player, limb)) DevAutoTest.fail("the respawned player misses " + limb.id());
            checkKept(mc, firstLife, "player's first life");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 180 0", x + 2.4, Y, Z - 4.0));
        }));
        steps.add(new Step("corpse-own-back-shot", 0, () -> {
            DevAutoTest.shot(mc, "corpse-own-back");
            DevGame.command(mc, "limb @s head remove");
            DevAutoTest.waitUntil("the player dead again", 40, () -> mc.player.isDeadOrDying());
        }));
        steps.add(new Step("corpse-own-again", 45, () -> {}));
        steps.add(new Step("corpse-own-again-dead", 10, () -> {
            mc.player.respawn();
            DevAutoTest.waitUntil("the player back again", 60, () -> mc.player != secondLife && mc.player.isAlive());
        }));
        steps.add(new Step("corpse-own-again-shot", 0, () -> {
            DevAutoTest.shot(mc, "corpse-own-again");
            checkKept(mc, firstLife, "player's first life");
            checkKept(mc, secondLife, "player's second life");
            if (Corpses.count() != before + 2) DevAutoTest.fail(Corpses.count() - before + " corpses of the player, not 2");
            // From their own eyes too, now that they are someone else.
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 180 25", x + 1.0, Y, Z));
        }));
        steps.add(new Step("corpse-own-eyes", 5, () -> {}));
        steps.add(new Step("corpse-own-eyes-shot", 0, () -> {
            DevAutoTest.shot(mc, "corpse-own-eyes");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
    }

    /** {@code body} died long enough ago for the level to have forgotten it: it lies there, drawn, in its own colours. */
    private static void checkKept(Minecraft mc, @Nullable LivingEntity body, String name) {
        if (body == null) return;
        if (Corpses.of(body) == null) {
            DevAutoTest.fail("no corpse of the " + name);
            return;
        }
        if (mc.level.getEntity(body.getId()) == body) DevAutoTest.fail("the " + name + " is still in the level");
        // Twice with a shader pack, once for the shadows.
        if (Corpses.drawn(body) < 1 || Corpses.drawn(body) > 2) DevAutoTest.fail("the corpse of the " + name + " was drawn " + Corpses.drawn(body) + " times in a frame");
        if (body.hurtTime > 0) DevAutoTest.fail("the corpse of the " + name + " is still red");
    }

    private static void summon(Minecraft mc, String kind, double x, double z, String tag, String data) {
        DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\",\"%s\"]%s}",
                kind, x, Y, z, TAG, tag, data));
    }

    @Nullable
    private static LivingEntity body(Minecraft mc, double x, double z) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.isAlive() && entity != mc.player && entity.distanceToSqr(x, Y, z) < 0.3) return living;
        }
        return null;
    }

    private static double x(int index) {
        return X + index * SPACING;
    }

    private static String tag(int index) {
        return TAG + "_" + index;
    }

    private static int index(String name) {
        for (int i = 0; i < LINE.size(); i++) if (LINE.get(i).name().equals(name)) return i;
        throw new IllegalArgumentException(name);
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
