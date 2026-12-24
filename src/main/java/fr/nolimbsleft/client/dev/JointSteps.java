package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.corpse.BodyPose;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.render.ClientTime;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dead bodies bent at their elbows, knees and waist ({@code client.pose.BentBody}): a line of every kind
 * (thin, long, in clothes, in armour, a baby, a giant, one that lost limbs, a player), all put in the
 * same poses, in the air, and filmed from two sides; whole mobs of the same kinds beside them at the end,
 * unharmed by the models they share. Screenshots {@code joints-*}.
 */
final class JointSteps {

    private static final double X = 420.5;
    private static final double Y = -60.0;
    private static final double Z = 60.5;
    private static final double SPACING = 2.4;
    /** How high the bodies are, to be seen from below too. */
    private static final double RAISED = 1.5;
    private static final int FOV = 40;
    private static final String TAG = "nolimbsleft_joints";
    private static final String GROWN = ",IsBaby:0b";
    //? if >=26.1 {
    /*private static final String ARMOUR = GROWN + ",equipment:{chest:{id:\"minecraft:iron_chestplate\",count:1},legs:{id:\"minecraft:golden_leggings\",count:1},feet:{id:\"minecraft:diamond_boots\",count:1},mainhand:{id:\"minecraft:iron_sword\",count:1}},drop_chances:{mainhand:0f}";
    *///?} else {
    private static final String ARMOUR = GROWN + ",ArmorItems:[{id:\"minecraft:diamond_boots\",Count:1b,count:1},{id:\"minecraft:golden_leggings\",Count:1b,count:1},{id:\"minecraft:iron_chestplate\",Count:1b,count:1},{}],HandItems:[{id:\"minecraft:iron_sword\",Count:1b,count:1},{}],HandDropChances:[0f,0f]";
    //?}

    private record Body(String kind, String data, String... lost) {}

    /** The player lies after the last. */
    private static final List<Body> LINE = List.of(
            new Body("zombie", GROWN),
            new Body("stray", ""),
            new Body("piglin", GROWN + ",IsImmuneToZombification:1b"),
            new Body("pillager", ""),
            new Body("enderman", ""),
            new Body("zombie", ",IsBaby:1b"),
            new Body("zombie", ARMOUR),
            new Body("zombie", GROWN, "right_arm", "left_leg"),
            new Body("drowned", GROWN),
            new Body("piglin", ",IsBaby:1b,IsImmuneToZombification:1b"),
            new Body("zombie_villager", GROWN));
    private static final int PLAYER = LINE.size();
    private static final int GIANT = PLAYER + 6;
    private static final int ENDERMAN = 4;

    /** A pose: every elbow and knee bent by {@code bend} (degrees), the waist by {@code waist}, the arms raised forwards by {@code arms}, the body leaning {@code back}. */
    private record Pose(String name, float bend, Quaternionf waist, float arms, float back) {}

    private static final List<Pose> POSES = List.of(
            new Pose("straight", 0.0F, new Quaternionf(), 0.0F, 0.0F),
            new Pose("bent-45", 45.0F, new Quaternionf(), 0.0F, 0.0F),
            new Pose("bent-90", 90.0F, new Quaternionf(), 0.0F, 0.0F),
            new Pose("bent-130", 130.0F, new Quaternionf(), 0.0F, 0.0F),
            new Pose("forward", 0.0F, turned(70.0F, 0.0F, 0.0F), 0.0F, 0.0F),
            new Pose("backward", 0.0F, turned(-55.0F, 0.0F, 0.0F), 0.0F, 0.0F),
            new Pose("sideways", 0.0F, turned(0.0F, 0.0F, 50.0F), 0.0F, 0.0F),
            new Pose("twisted", 60.0F, turned(35.0F, 25.0F, -25.0F), 20.0F, 0.0F),
            new Pose("huddled", 100.0F, turned(60.0F, 0.0F, 10.0F), 50.0F, 90.0F));
    private static final Pose TWISTED = POSES.get(7);

    /** The step {@link #show} starts at. */
    static final String SHOW = "joints-show";
    /** The step {@link #lit} starts at. */
    static final String LIT = "joints-lit";
    private static final int LIT_FILMED = 60;
    /** The rows of the show: how far apart, the pose of each; the last opens and closes its joints, one after another. */
    private static final double ROWS = 5.0;
    private static final int[] ROW_POSES = {2, 3, 4};
    private static final int MOVING = ROW_POSES.length;
    private static final double CYCLE_SECONDS = 5.0;

    /** Where a body is put, and in which row. */
    private record Place(Vec3 at, int row) {}

    private static final Map<LivingEntity, Place> PLACES = new IdentityHashMap<>();
    private static long movingSince;
    private static int fov;
    @Nullable
    private static LocalPlayer dead;

    private JointSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        bodies(steps, mc, "joints", 1);
        for (Pose pose : POSES) {
            steps.add(new Step("joints-" + pose.name(), 0, () -> {
                Blood.clear();
                DrawnBody.setTestPose((body, lying) -> lay(lying, place(body, 0).at(), pose));
            }));
            for (int i = 0; i <= PLAYER; i++) {
                String name = i == PLAYER ? "player" : i + "-" + LINE.get(i).kind();
                Vec3 middle = new Vec3(x(i), Y + RAISED + (i == ENDERMAN ? 1.3 : 0.8), Z);
                double far = i == ENDERMAN ? 1.7 : 1.0;
                film(steps, mc, pose, name + "-front", middle.add(-2.2 * far, 1.3 * far, -2.7 * far), middle);
                film(steps, mc, pose, name + "-back", middle.add(2.6 * far, -0.7 * far, 2.3 * far), middle);
            }
        }
        steps.add(new Step("joints-giant", 0, () -> DrawnBody.setTestPose((body, lying) -> lay(lying, place(body, 0).at(), TWISTED))));
        film(steps, mc, TWISTED, "giant", new Vec3(x(GIANT) - 9.0, Y + 11.0, Z - 14.0), new Vec3(x(GIANT), Y + RAISED + 5.0, Z));
        // Living ones, drawn with the models the bent bodies are.
        steps.add(new Step("joints-others", 20, () -> {
            for (int i = 0; i < 4; i++) summon(mc, LINE.get(i).kind(), x(i) + SPACING / 2, Z, TAG + "_other", LINE.get(i).data());
        }));
        film(steps, mc, TWISTED, "others", new Vec3(x(2), Y + 3.4, Z - 10.0), new Vec3(x(2), Y + 1.6, Z));
        steps.add(new Step("joints-end", 10, () -> {
            DrawnBody.setTestPose(null);
            PLACES.clear();
            Corpses.clear();
            ready(mc);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "difficulty peaceful");
        }));
        return steps;
    }

    /**
     * For a shader pack, whose light goes by the normal of each face: still bodies next to a living one, near and far,
     * then the same bodies moving, close up, tick by tick.
     */
    static List<Step> lit(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        bodies(steps, mc, LIT, 1);
        steps.add(new Step(LIT + "-living", 40, () -> {
            DevAutoTest.watch(Corpses::lingerAll);
            summon(mc, "husk", x(1) + SPACING / 2, Z, TAG + "_living", GROWN);
            Blood.clear();
        }));
        Vec3 middle = new Vec3(x(1) + SPACING / 2, Y + RAISED + 0.6, Z);
        Vec3 near = middle.add(-1.0, 0.9, -5.0);
        for (int still = 0; still <= 2; still += 2) {
            Pose pose = POSES.get(still);
            steps.add(new Step(LIT + "-still", 5, () -> {
                DrawnBody.setTestPose((body, lying) -> lay(lying, place(body, 0).at(), pose));
                DevCamera.lookAt(near, middle);
            }));
            steps.add(new Step(LIT + "-near", 5, () -> DevAutoTest.shot(mc, LIT + "-" + pose.name() + "-near")));
            steps.add(new Step(LIT + "-back", 5, () -> DevCamera.lookAt(middle.add(-3.0, 3.0, -18.0), middle)));
            steps.add(new Step(LIT + "-far", 5, () -> DevAutoTest.shot(mc, LIT + "-" + pose.name() + "-far")));
        }
        steps.add(new Step(LIT + "-moving", 5, () -> {
            movingSince = mc.level.getGameTime();
            DrawnBody.setTestPose((body, lying) -> lay(lying, place(body, 0).at(), moving(mc)));
            DevCamera.lookAt(near, middle);
        }));
        for (int i = 0; i < LIT_FILMED; i++) {
            String name = format("%s-moving-%03d", LIT, i);
            steps.add(new Step(LIT + "-film", 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step(LIT + "-end", 5, () -> {
            DevAutoTest.watch(() -> {});
            DrawnBody.setTestPose(null);
            PLACES.clear();
            Corpses.clear();
            ready(mc);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "difficulty peaceful");
        }));
        return steps;
    }

    /**
     * The same bodies in rows, to fly around: elbows and knees at a right angle, folded tight, folded at the waist, and a
     * last row whose joints open and close. The game stays open ({@link DevAutoTest}).
     */
    static List<Step> show(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        bodies(steps, mc, SHOW, ROW_POSES.length + 1);
        steps.add(new Step(SHOW + "-ready", 0, () -> {
            DrawnBody.setTestPose((body, lying) -> {
                Place place = place(body, MOVING);
                lay(lying, place.at(), place.row() == MOVING ? moving(mc) : POSES.get(ROW_POSES[place.row()]));
            });
            movingSince = mc.level.getGameTime();
            DevAutoTest.watch(Corpses::lingerAll);
            ready(mc);
            Blood.clear();
            mc.particleEngine.setLevel(mc.level);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", x(5), Y + 3.0, Z - 8.0));
            DevGame.command(mc, "difficulty peaceful");
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
        }));
        steps.add(new Step(SHOW + "-look", 60, () -> {}));
        steps.add(new Step(SHOW + "-shot", 0, () -> DevAutoTest.shot(mc, SHOW)));
        return steps;
    }

    /** Every kind of body beheaded, in {@code rows} rows; the giant and the player at the end of the last. */
    private static void bodies(List<Step> steps, Minecraft mc, String name, int rows) {
        double last = Z + (rows - 1) * ROWS;
        steps.add(new Step(name, 10, () -> {
            fov = mc.options.fov().get();
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.gameRule(mc, "doImmediateRespawn", false);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 180 0", x(PLAYER), Y, last));
            Corpses.clear();
            Blood.clear();
        }));
        // The undead would burn in the sun.
        steps.add(new Step(name + "-shade", 40, () -> roof(mc, "sea_lantern", last)));
        steps.add(new Step(name + "-line", 30, () -> {
            for (int row = 0; row < rows; row++) {
                for (int i = 0; i < LINE.size(); i++) summon(mc, LINE.get(i).kind(), x(i), Z + row * ROWS, TAG + "_" + i, LINE.get(i).data());
            }
            summon(mc, "giant", x(GIANT), last, TAG + "_giant", "");
        }));
        steps.add(new Step(name + "-behead", 10, () -> {
            for (int i = 0; i < LINE.size(); i++) for (String limb : LINE.get(i).lost()) DevGame.command(mc, "limb @e[tag=" + TAG + "_" + i + "] " + limb + " remove");
            dead = mc.player;
            PLACES.clear();
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity body) {
                    PLACES.put(body, new Place(entity.position().add(0.0, RAISED, 0.0), (int) Math.round((body.getZ() - Z) / ROWS)));
                }
            }
            DevGame.command(mc, "limb @e[tag=" + TAG + "] head remove");
            DevGame.command(mc, "limb @s head remove");
            DevAutoTest.waitUntil("the player dead", 40, () -> mc.player.isDeadOrDying());
        }));
        steps.add(new Step(name + "-respawn", 25, () -> {
            mc.player.respawn();
            DevAutoTest.waitUntil("the player back", 60, () -> mc.player != dead && mc.player.isAlive());
        }));
        steps.add(new Step(name + "-away", 40, () -> DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 0", x(6), Y, Z - 20.0))));
        // Once what is there is loaded again.
        steps.add(new Step(name + "-clear", 30, () -> {
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            roof(mc, "air", last);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.fov().set(FOV);
            int expected = rows * LINE.size() + 2;
            if (Corpses.count() != expected) DevAutoTest.fail(Corpses.count() + " corpses to bend, not " + expected);
        }));
    }

    private static void roof(Minecraft mc, String block, double last) {
        DevGame.command(mc, format("fill %d -44 %d %d -44 %d minecraft:%s", (int) X - 6, (int) Z - 6, (int) x(GIANT) + 8, (int) last + 6, block));
    }

    /** The player's own eyes and settings back. */
    private static void ready(Minecraft mc) {
        DevCamera.lookAt(null, Vec3.ZERO);
        mc.options.fov().set(fov);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        DevGame.hideHud(mc, false);
    }

    /** Elbows and knees, then the waist forwards, backwards, to a side and twisted, each open, closed and open again. */
    private static Pose moving(Minecraft mc) {
        // The frame's own time: a shader pack has each body drawn twice in a frame, and it must be the same body.
        double ticks = mc.level.getGameTime() + ClientTime.partialTick() - movingSince;
        double cycles = ticks / 20.0 / CYCLE_SECONDS;
        float closed = (float) (0.5 - 0.5 * Math.cos(2.0 * Math.PI * cycles));
        return switch ((int) (cycles % 5.0)) {
            case 0 -> new Pose("", 130.0F * closed, new Quaternionf(), 0.0F, 0.0F);
            case 1 -> new Pose("", 0.0F, turned(75.0F * closed, 0.0F, 0.0F), 0.0F, 0.0F);
            case 2 -> new Pose("", 0.0F, turned(-55.0F * closed, 0.0F, 0.0F), 0.0F, 0.0F);
            case 3 -> new Pose("", 0.0F, turned(0.0F, 0.0F, 50.0F * closed), 0.0F, 0.0F);
            default -> new Pose("", 90.0F * closed, turned(40.0F * closed, 25.0F * closed, -25.0F * closed), 40.0F * closed, 0.0F);
        };
    }

    private static void film(List<Step> steps, Minecraft mc, Pose pose, String view, Vec3 from, Vec3 to) {
        steps.add(new Step("joints-look", 0, () -> DevCamera.lookAt(from, to)));
        steps.add(new Step("joints-shot", 0, () -> DevAutoTest.shot(mc, "joints-" + pose.name() + "-" + view)));
    }

    /** Where {@code body} is put; the player's is a stand-in's, in the {@code last} row. */
    private static Place place(LivingEntity body, int last) {
        Place place = PLACES.get(body);
        return place != null ? place : new Place(new Vec3(x(PLAYER), Y + RAISED, Z + last * ROWS), last);
    }

    /** Puts a corpse at {@code at}, in {@code pose}. */
    private static void lay(BodyPose body, Vec3 at, Pose pose) {
        body.stand(at, 180.0F, (float) Math.toRadians(pose.back()));
        for (Limb limb : Limb.LIMBS) {
            float side = limb.isRight() ? 1.0F : -1.0F;
            body.turn(limb, (float) Math.toRadians(limb.isArm() ? -pose.arms() : 0.0F), 0.0F, side * (limb.isArm() ? 0.25F : 0.06F));
            body.bend(limb, (float) Math.toRadians(pose.bend()));
        }
        body.fold(pose.waist());
    }

    private static Quaternionf turned(float x, float y, float z) {
        return new Quaternionf().rotationZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x));
    }

    private static void summon(Minecraft mc, String kind, double x, double z, String tag, String data) {
        DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"%s\",\"%s\"]%s}",
                kind, x, Y, z, TAG, tag, data));
    }

    private static double x(int index) {
        return X + index * SPACING;
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
