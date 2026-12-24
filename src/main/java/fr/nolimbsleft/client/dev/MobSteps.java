package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Mobs built like players losing their limbs: every kind the mod covers, in a line in the shade of a
 * strip of stone (the undead would burn in the sun), still (no AI), facing the camera. Whole, then each missing its right arm
 * and left leg (by the command: tears, severed limbs in their own textures), from the front and the back,
 * without a head too (on this client only: a mob dies of it); close-ups of some; a zombie's and a
 * skeleton's tear (blood, bone shards) and severed arm; the handicaps (a leg's speed, the crawl, a bow
 * that needs two arms, death without a head, an armour stand that stands on); the giant; a zombie grabbed,
 * its arm and its head torn off. Screenshots {@code mobs-*}.
 */
final class MobSteps {

    private static final double X = 260.5;
    private static final double Y = -60.0;
    private static final double Z = 80.5;
    private static final double SPACING = 1.5;
    private static final String TAG = "nolimbsleft_mob";
    private static final String MOBS = "@e[tag=" + TAG + "]";
    /** Every kind covered but the giant (on its own, too big), in the order they stand, west to east: the bogged came in 1.21, the parched in 26.1. */
    private static final String[] KINDS = {
            "zombie", "husk", "drowned", "zombie_villager", "zombified_piglin", "skeleton", "stray", "wither_skeleton",
            //? if >=1.21 {
            "bogged",
            //?}
            //? if >=26.1 {
            /*"parched",
            *///?}
            "piglin", "piglin_brute", "vindicator", "pillager", "evoker", "illusioner", "enderman", "armor_stand"
    };
    /** Where a baby zombie stands, in the shade. */
    private static final Vec3 BABY = new Vec3(X - 4.5, Y, Z + 3.0);
    private static final int PER_SHOT = 6;
    private static final int ROUND_TRIP = 5;
    private static final double SPEED_TOLERANCE = 1.0E-3;

    private static double zombieSpeed;
    @Nullable
    private static LivingEntity grabbed;

    private MobSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("mobs", 30, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, true);
            // Monsters vanish in peaceful.
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 0", X, Y, Z - 6.0));
        }));
        // The shade first: the light under it takes a moment to follow.
        steps.add(new Step("mobs-shade", 20, () -> {
            double east = X + (KINDS.length - 1) * SPACING;
            DevGame.command(mc, format("fill %d -56 %d %d -56 %d minecraft:smooth_stone", (int) X - 8, (int) Z - 1, (int) east + 2, (int) Z + 1));
            // And over the zombie grabbed later, lifted in front of the player.
            DevGame.command(mc, format("fill %d -56 %d %d -56 %d minecraft:smooth_stone", (int) X - 9, (int) Z - 3, (int) X - 3, (int) Z + 4));
        }));
        steps.add(new Step("mobs-arena", 40, () -> {
            for (int i = 0; i < KINDS.length; i++) {
                String kind = KINDS[i];
                String extra = kind.contains("zombie") || kind.equals("husk") || kind.equals("drowned") || kind.contains("piglin") ? ",IsBaby:0b" : "";
                if (kind.equals("piglin") || kind.equals("piglin_brute")) extra += ",IsImmuneToZombification:1b";
                if (kind.equals("armor_stand")) extra = ",ShowArms:1b";
                DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\"]%s}",
                        kind, x(i), Y, Z, TAG, extra));
            }
            for (String slot : new String[] {"head", "chest", "legs", "feet"}) DevGame.command(mc, "item replace entity " + MOBS + " armor." + slot + " with minecraft:air");
        }));
        steps.add(new Step("mobs-check", 0, () -> {
            for (int i = 0; i < KINDS.length; i++) {
                if (mob(mc, i) == null) DevAutoTest.fail("no " + KINDS[i] + " summoned");
            }
        }));
        lineShots(steps, mc, "mobs-whole", false);

        steps.add(new Step("mobs-remove", 0, () -> {
            DevGame.command(mc, "limb " + MOBS + " right_arm remove");
            DevGame.command(mc, "limb " + MOBS + " left_leg remove");
            DevAutoTest.waitUntil("every mob without its right arm and left leg", 40, () -> allMissing(mc, Limb.RIGHT_ARM, Limb.LEFT_LEG));
        }));
        lineShots(steps, mc, "mobs-torn", false);
        steps.add(new Step("mobs-settle", 60, () -> {}));
        lineShots(steps, mc, "mobs-maimed", false);
        lineShots(steps, mc, "mobs-maimed-back", true);
        steps.add(new Step("mobs-severed-check", 0, () -> {
            for (int i = 0; i < KINDS.length; i++) {
                LivingEntity mob = mob(mc, i);
                if (mob != null && severed(mc, mob, Limb.RIGHT_ARM) == null) DevAutoTest.fail("no severed arm off the " + KINDS[i]);
            }
            DismemberSteps.look(mc, new Vec3(x(KINDS.length / 2), Y, Z + 1.0), 180, 7.0, 0.0);
        }));
        steps.add(new Step("mobs-severed", 3, () -> {}));
        steps.add(new Step("mobs-severed-shot", 0, () -> DevAutoTest.shot(mc, "mobs-severed")));
        for (String kind : new String[] {"zombie", "skeleton", "piglin", "enderman", "armor_stand"}) {
            steps.add(new Step("mobs-severed-" + kind, 3, () -> {
                LivingEntity mob = mob(mc, index(kind));
                SeveredLimb arm = mob == null ? null : severed(mc, mob, Limb.RIGHT_ARM);
                if (arm != null) DismemberSteps.look(mc, arm.position(), 200, 1.3, 0.1);
            }));
            steps.add(new Step("mobs-severed-" + kind + "-shot", 0, () -> DevAutoTest.shot(mc, "mobs-severed-" + kind)));
        }

        // Without heads, on this client only (the server would kill them).
        steps.add(new Step("mobs-headless", 2, () -> {
            for (int i = 0; i < KINDS.length; i++) {
                LivingEntity mob = mob(mc, i);
                if (mob != null) LimbPresence.set(mob.getUUID(), EnumSet.of(Limb.RIGHT_ARM, Limb.LEFT_LEG, Limb.HEAD));
            }
        }));
        lineShots(steps, mc, "mobs-headless", false);
        lineShots(steps, mc, "mobs-headless-back", true);
        for (String kind : new String[] {"zombie", "skeleton", "wither_skeleton", "piglin", "vindicator", "evoker", "enderman", "armor_stand"}) {
            for (int side = 0; side < 2; side++) {
                float bearing = side == 0 ? 200 : 20;
                String name = "mobs-close-" + kind + (side == 0 ? "-front" : "-back");
                steps.add(new Step(name, 3, () -> {
                    LivingEntity mob = mob(mc, index(kind));
                    if (mob == null) return;
                    // Standing on one leg: without both, it would lie down to crawl.
                    LimbPresence.set(mob.getUUID(), EnumSet.of(Limb.RIGHT_ARM, Limb.LEFT_ARM, Limb.RIGHT_LEG, Limb.HEAD));
                    double height = kind.equals("enderman") ? 2.0 : 1.2;
                    DismemberSteps.look(mc, new Vec3(mob.getX(), Y, mob.getZ()), bearing, kind.equals("enderman") ? 3.0 : 2.2, height);
                }));
                steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
            }
        }
        steps.add(new Step("mobs-restore", ROUND_TRIP, () -> {
            DevGame.command(mc, "limb " + MOBS + " all restore");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
        }));
        steps.add(new Step("mobs-restore-check", 0, () -> {
            if (!allMissing(mc)) DevAutoTest.fail("a mob still misses a limb after all restore");
        }));

        // A zombie's tear, bloody, and a skeleton's, bone breaking: up close, mid-burst.
        tearShot(steps, mc, "zombie", true);
        tearShot(steps, mc, "skeleton", false);

        // Handicaps.
        steps.add(new Step("mobs-handicap-leg", ROUND_TRIP, () -> {
            DevGame.command(mc, "limb " + MOBS + " all restore");
            LivingEntity zombie = mob(mc, index("zombie"));
            zombieSpeed = zombie == null ? 0 : zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
            // Summoned with data, they came without their weapons: a bow and a crossbow that need two arms.
            DevGame.command(mc, "item replace entity @e[tag=" + TAG + ",type=minecraft:skeleton] weapon.mainhand with minecraft:bow");
            DevGame.command(mc, "item replace entity @e[tag=" + TAG + ",type=minecraft:pillager] weapon.mainhand with minecraft:crossbow");
            DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:zombie] right_leg remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:skeleton] right_arm remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:pillager] left_arm remove");
        }));
        steps.add(new Step("mobs-handicap-leg-check", ROUND_TRIP, () -> {
            speed(mc, 0.5, "one leg");
            LivingEntity skeleton = mob(mc, index("skeleton"));
            if (skeleton != null && !skeleton.getMainHandItem().isEmpty()) DevAutoTest.fail("the skeleton still holds its bow without its right arm");
            LivingEntity pillager = mob(mc, index("pillager"));
            if (pillager != null && !pillager.getMainHandItem().isEmpty()) DevAutoTest.fail("the pillager still holds its crossbow with one arm");
            if (!dropped(mc, Items.BOW) || !dropped(mc, Items.CROSSBOW)) DevAutoTest.fail("no bow or crossbow dropped");
            // Before the camera's moves bring the player close enough to pick them up.
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:zombie] left_leg remove");
        }));
        steps.add(new Step("mobs-handicap-crawl", ROUND_TRIP, () -> {
            speed(mc, 0.05 / 0.2159, "no legs");
            LivingEntity zombie = mob(mc, index("zombie"));
            if (zombie != null) DismemberSteps.look(mc, new Vec3(zombie.getX(), Y, zombie.getZ()), 60, 2.6, 0.4);
        }));
        steps.add(new Step("mobs-handicap-crawl-shot", 0, () -> DevAutoTest.shot(mc, "mobs-crawl")));
        steps.add(new Step("mobs-handicap-head", 0, () -> {
            DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:husk] head remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:armor_stand] head remove");
            DevAutoTest.waitUntil("the husk dead without its head", 40, () -> {
                LivingEntity husk = mob(mc, index("husk"));
                return husk == null || husk.isDeadOrDying();
            });
        }));
        steps.add(new Step("mobs-handicap-head-check", 30, () -> {
            LivingEntity stand = mob(mc, index("armor_stand"));
            if (stand == null || LimbPresence.isPresent(stand, Limb.HEAD)) DevAutoTest.fail("the armour stand is gone, or still has its head");
            DismemberSteps.look(mc, new Vec3(x(index("husk")), Y, Z), 10, 3.5, 0.5);
        }));
        steps.add(new Step("mobs-handicap-head-shot", 0, () -> DevAutoTest.shot(mc, "mobs-husk-head")));

        // The giant, six times as big.
        steps.add(new Step("mobs-giant", 30, () -> {
            DevGame.command(mc, format("summon minecraft:giant %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\"]}",
                    X + 8.0, Y, Z + 24.0, TAG));
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 -20", X + 8.0, Y, Z + 2.0));
        }));
        steps.add(new Step("mobs-giant-tear", 40, () -> DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:giant] right_arm remove")));
        steps.add(new Step("mobs-giant-shot", 0, () -> DevAutoTest.shot(mc, "mobs-giant")));

        // A baby zombie, its body drawn smaller than its head: its stumps and severed limbs with its body.
        steps.add(new Step("mobs-baby", 20, () -> {
            DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,IsBaby:1b,Rotation:[180f,0f],Tags:[\"%s\",\"%s_baby\"]}",
                    BABY.x, Y, BABY.z, TAG, TAG));
            DismemberSteps.look(mc, BABY, 200, 1.6, 0.6);
        }));
        steps.add(new Step("mobs-baby-tear", 30, () -> {
            DevGame.command(mc, "limb @e[tag=" + TAG + "_baby] right_arm remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + "_baby] left_leg remove");
        }));
        steps.add(new Step("mobs-baby-shot", 0, () -> DevAutoTest.shot(mc, "mobs-baby")));
        // Its head torn off: it dies, its head and spine as small as it.
        steps.add(new Step("mobs-baby-head", 12, () -> DevGame.command(mc, "limb @e[tag=" + TAG + "_baby] head remove")));
        steps.add(new Step("mobs-baby-head-shot", 40, () -> {
            DevAutoTest.shot(mc, "mobs-baby-head");
            DismemberSteps.look(mc, BABY, 200, 5.0, 0.0);
        }));
        steps.add(new Step("mobs-baby-landed-shot", 0, () -> {
            DevAutoTest.shot(mc, "mobs-baby-head-landed");
            DevGame.command(mc, "kill @e[tag=" + TAG + "_baby]");
            // Its blood would stain the grab's shots, next to it.
            Blood.clear();
        }));

        // A zombie grabbed: held, its arm and its head torn off.
        steps.add(new Step("mobs-grab", 20, () -> {
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,IsBaby:0b,Rotation:[180f,0f],Tags:[\"%s\",\"%s_grab\"]}",
                    X - 6.0, Y, Z + 1.15, TAG, TAG));
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X - 6.0, Y, Z));
        }));
        steps.add(new Step("mobs-grab-hold", 0, () -> {
            grabbed = null;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity living && kind(entity).equals("zombie") && entity.distanceToSqr(X - 6.0, Y, Z + 1.15) < 0.2) grabbed = living;
            }
            if (grabbed == null) DevAutoTest.fail("no zombie to grab");
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the zombie held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("mobs-grab-film", 25, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(X - 1.8, Y + 1.7, Z + 0.4), new Vec3(X - 6.0, Y + 1.3, Z + 1.0));
        }));
        steps.add(new Step("mobs-grab-held-shot", 0, () -> DevAutoTest.shot(mc, "mobs-grab-held")));
        steps.add(new Step("mobs-grab-tear", 13, () -> GrabClient.tear(Limb.RIGHT_ARM)));
        steps.add(new Step("mobs-grab-tension-shot", 0, () -> DevAutoTest.shot(mc, "mobs-grab-tension")));
        steps.add(new Step("mobs-grab-torn", 0, () -> DevAutoTest.waitUntil("the zombie's arm torn off", 40,
                () -> grabbed != null && !LimbPresence.isPresent(grabbed, Limb.RIGHT_ARM))));
        steps.add(new Step("mobs-grab-torn-wait", 3, () -> {}));
        steps.add(new Step("mobs-grab-torn-shot", 25, () -> DevAutoTest.shot(mc, "mobs-grab-torn")));
        steps.add(new Step("mobs-grab-head", GrabTuning.HEAD_SNAP_TICK + 6, () -> GrabClient.tear(Limb.HEAD)));
        steps.add(new Step("mobs-grab-head-shot", 0, () -> {
            DevAutoTest.shot(mc, "mobs-grab-head");
            DevAutoTest.waitUntil("the grabbed zombie dead", 60, () -> grabbed == null || grabbed.isDeadOrDying());
        }));
        steps.add(new Step("mobs-grab-let-go", 10, () -> DevAutoTest.waitUntil("the grab over", 60, () -> GrabClient.timing(mc.player) == null)));
        steps.add(new Step("mobs-grab-thrown-shot", 0, () -> DevAutoTest.shot(mc, "mobs-grab-thrown")));

        steps.add(new Step("mobs-end", ROUND_TRIP, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            DevGame.command(mc, "kill " + MOBS);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "difficulty peaceful");
            double east = X + (KINDS.length - 1) * SPACING;
            DevGame.command(mc, format("fill %d -56 %d %d -56 %d minecraft:air", (int) X - 8, (int) Z - 1, (int) east + 2, (int) Z + 1));
            DevGame.command(mc, format("fill %d -56 %d %d -56 %d minecraft:air", (int) X - 9, (int) Z - 3, (int) X - 3, (int) Z + 4));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /** The line of mobs in shots of {@link #PER_SHOT}, from the front (north of them) or from the back. */
    private static void lineShots(List<Step> steps, Minecraft mc, String name, boolean back) {
        for (int first = 0, shot = 0; first < KINDS.length; first += PER_SHOT, shot++) {
            double middle = (x(first) + x(Math.min(first + PER_SHOT, KINDS.length) - 1)) / 2.0;
            String shotName = name + "-" + shot;
            steps.add(new Step(shotName, 3, () -> DismemberSteps.look(mc, new Vec3(middle, Y, Z), back ? 0 : 180, 5.5, 1.3)));
            steps.add(new Step(shotName + "-shot", 0, () -> DevAutoTest.shot(mc, shotName)));
        }
    }

    /** {@code kind}'s right arm torn off up close, shot mid-burst, then given back. */
    private static void tearShot(List<Step> steps, Minecraft mc, String kind, boolean bleeds) {
        steps.add(new Step("mobs-tear-" + kind, 5, () -> {
            LivingEntity mob = mob(mc, index(kind));
            if (mob != null) DismemberSteps.look(mc, new Vec3(mob.getX(), Y, mob.getZ()), 210, 2.4, 1.3);
            Blood.clear();
        }));
        steps.add(new Step("mobs-tear-" + kind + "-go", 3, () -> DevGame.command(mc, "limb @e[tag=" + TAG + ",type=minecraft:" + kind + "] right_arm remove")));
        steps.add(new Step("mobs-tear-" + kind + "-shot", 20, () -> {
            DevAutoTest.shot(mc, "mobs-tear-" + kind);
            if (bleeds == Blood.drops().isEmpty()) DevAutoTest.fail(kind + (bleeds ? " did not bleed" : " bled"));
        }));
        steps.add(new Step("mobs-tear-" + kind + "-severed", 3, () -> {
            LivingEntity mob = mob(mc, index(kind));
            SeveredLimb arm = mob == null ? null : severed(mc, mob, Limb.RIGHT_ARM);
            if (arm != null) DismemberSteps.look(mc, arm.position(), 45, 1.2, 0.1);
        }));
        steps.add(new Step("mobs-tear-" + kind + "-severed-shot", 0, () -> DevAutoTest.shot(mc, "mobs-tear-" + kind + "-severed")));
    }

    private static void speed(Minecraft mc, double factor, String what) {
        LivingEntity zombie = mob(mc, index("zombie"));
        double speed = zombie == null ? 0 : zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        DevAutoTest.log(format("zombie speed with %s: %.4f (whole %.4f, %.3f of it)", what, speed, zombieSpeed, speed / zombieSpeed));
        if (Math.abs(speed - zombieSpeed * factor) > SPEED_TOLERANCE) DevAutoTest.fail("zombie speed with " + what + " not " + factor + " of the whole one's");
    }

    /** Whether every mob misses exactly {@code limbs} (none: whole), as this client knows. */
    private static boolean allMissing(Minecraft mc, Limb... limbs) {
        for (int i = 0; i < KINDS.length; i++) {
            LivingEntity mob = mob(mc, i);
            if (mob == null) return false;
            for (Limb limb : Limb.values()) {
                boolean missing = List.of(limbs).contains(limb);
                if (LimbPresence.isPresent(mob, limb) == missing) return false;
            }
        }
        return true;
    }

    private static double x(int index) {
        return X + index * SPACING;
    }

    private static int index(String kind) {
        for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(kind)) return i;
        throw new IllegalArgumentException(kind);
    }

    /** The mob standing at place {@code index} of the line, of its kind. */
    @Nullable
    private static LivingEntity mob(Minecraft mc, int index) {
        String kind = KINDS[index];
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && kind(entity).equals(kind)
                    && Math.abs(entity.getX() - x(index)) < 0.3 && Math.abs(entity.getZ() - Z) < 0.3) {
                return living;
            }
        }
        return null;
    }

    private static String kind(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
    }

    /** Whether {@code item} lies on the ground, dropped. */
    private static boolean dropped(Minecraft mc, Item item) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ItemEntity dropped && dropped.getItem().is(item)) return true;
        }
        return false;
    }

    @Nullable
    private static SeveredLimb severed(Minecraft mc, LivingEntity owner, Limb limb) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb() == limb && severed.owner().equals(owner.getUUID())) return severed;
        }
        return null;
    }

    private static String format(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
