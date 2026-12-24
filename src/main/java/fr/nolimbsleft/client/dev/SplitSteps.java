package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.pose.PoseReadout;
import fr.nolimbsleft.grab.GrabTuning;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//? if <26.1 {
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
//?}
//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestMannequin;
import fr.nolimbsleft.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.nolimbsleft.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * Splitting a body in half: a zombie grabbed (in the shade: it would burn in the sun), the wheel's split
 * button pressed, filmed from behind at each step of the split (set down, the skull taken, the skull
 * straining then cracked, the ribs, the belly, the pelvis holding, the halves apart, then on the ground,
 * also from above and behind), and
 * then a zombie already short of an arm and a leg (their stumps go with the halves), and since 26.1 a
 * mannequin too, which the player's own drawing draws. Checks: the split begun, the body dead
 * once the halves lie on the ground, the halves kept and drawn for it, the body hidden, the grab over, and every
 * frame of the split ({@link PoseFrameCheck}).
 * Screenshots {@code split-*}.
 */
final class SplitSteps {

    private static final double X = 240.5;
    private static final double Y = -60.0;
    private static final double Z = 100.5;
    private static final String TAG = "nolimbsleft_split";
    //? if <26.1 {
    /** Where a humanoid model's left leg hangs from, as vanilla has it. */
    private static final float LEG_X = 1.9F;
    //?}

    /** The moments filmed, in ticks of the split (the tear's holds and gives, {@code client.grab.SplitTear}), and their names. */
    private static final int[] MOMENTS = {
            GrabTuning.SPLIT_LOWER_TICKS + 2, GrabTuning.SPLIT_TEAR_TICK, GrabTuning.SPLIT_TEAR_TICK + 6, GrabTuning.SPLIT_TEAR_TICK + 10,
            GrabTuning.SPLIT_TEAR_TICK + 22, GrabTuning.SPLIT_TEAR_TICK + 33, GrabTuning.SPLIT_TEAR_TICK + 41, GrabTuning.SPLIT_APART_TICK + 4,
            GrabTuning.SPLIT_LAID_TICK + 3
    };
    private static final String[] NAMES = {"lowered", "grip", "skull-strain", "skull-cracked", "ribs", "belly", "pelvis", "apart", "laid"};

    @Nullable
    private static LivingEntity body;
    private static int remainsBefore;
    /** Furthest a hand may be from where it holds the body (blocks), as in the grab's test. */
    private static final double MAX_HAND_MISS = 0.01;
    /** Every frame of each split: the hands on the skull, no jump of a limb. */
    private static PoseFrameCheck frameCheck = new PoseFrameCheck();

    private SplitSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("split", 20, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, true);
            // A zombie vanishes in peaceful, and burns in the sun.
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            Blood.clear();
            frameCheck = new PoseFrameCheck("split", true, MAX_HAND_MISS);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
        }));
        // The shade once there (its chunks loaded), and a while before the first body: the light under it takes a moment to follow.
        steps.add(new Step("split-shade", 40, () ->
                DevGame.command(mc, format("fill %d -56 %d %d -56 %d minecraft:smooth_stone", (int) X - 5, (int) Z - 4, (int) X + 5, (int) Z + 6))));
        split(steps, mc, "split", () -> DevGame.command(mc, format(
                "summon minecraft:zombie %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,IsBaby:0b,Rotation:[180f,0f],Tags:[\"%s\"]}",
                X, Y, Z + 1.15, TAG)), "zombie", true);
        // Its right arm and left leg already gone: their stumps go with the halves.
        split(steps, mc, "split-maimed", () -> {
            DevGame.command(mc, format(
                    "summon minecraft:zombie %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,IsBaby:0b,Rotation:[180f,0f],Tags:[\"%s\"]}",
                    X, Y, Z + 1.15, TAG));
            DevGame.command(mc, "limb @e[tag=" + TAG + ",limit=1,sort=nearest] right_arm remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + ",limit=1,sort=nearest] left_leg remove");
        }, "zombie", false);
        //? if >=26.1 {
        /*split(steps, mc, "split-player", () -> TestMannequin.summon(mc, X, Y, Z + 1.15, TAG), "mannequin", false);
        *///?}
        steps.add(new Step("split-end", 5, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "difficulty peaceful");
            DevGame.command(mc, format("fill %d -56 %d %d -56 %d minecraft:air", (int) X - 5, (int) Z - 4, (int) X + 5, (int) Z + 6));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /** One body ({@code kind}, summoned by {@code summon}) grabbed and split, shots {@code name-*}; {@code everyMoment}: every step filmed. */
    //? if <26.1
    @SuppressWarnings("rawtypes")
    static void split(List<Step> steps, Minecraft mc, String name, Runnable summon, String kind, boolean everyMoment) {
        steps.add(new Step(name + "-summon", 20, () -> {
            frameCheck = new PoseFrameCheck("split", true, MAX_HAND_MISS);
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
            summon.run();
        }));
        steps.add(new Step(name + "-hold", 0, () -> {
            body = null;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity living && living.isAlive() && mc.level.getEntity(entity.getId()) == living && kind(entity).equals(kind) && entity.distanceToSqr(X, Y, Z + 1.15) < 0.2) body = living;
            }
            if (body == null) DevAutoTest.fail("no " + kind + " to split");
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the " + kind + " held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step(name + "-film", 25, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            // Behind the body, a little to its side and above: the halves come apart towards the camera's left and right.
            if (kind.equals("warden")) DevCamera.lookAt(new Vec3(X + 1, Y + 2, Z + 6), new Vec3(X, Y + 1.5, Z + 1.2));
            else DevCamera.lookAt(new Vec3(X + 1.3, Y + 2.3, Z + 4.0), new Vec3(X, Y + 1.0, Z + 1.2));
        }));
        steps.add(new Step(name + "-wheel", 3, () -> {
            if (body != null) DevGame.openScreen(mc, new LimbWheelScreen(body));
        }));
        steps.add(new Step(name + "-wheel-shot", 0, () -> {
            if (everyMoment) DevAutoTest.shot(mc, name + "-wheel");
            remainsBefore = SplitRemains.count();
            PoseReadout.recordFrames(true);
            PoseReadout.drainFrames();
            DevAutoTest.watch(() -> frameCheck.check(DevAutoTest.stepName()));
            if (DevGame.screen(mc) instanceof LimbWheelScreen wheel) wheel.split();
            else DevAutoTest.fail("no limb wheel to split from");
            DevAutoTest.waitUntil("the " + kind + " being split", 40, () -> since(mc) >= 0.0F);
        }));
        for (int i = 0; i < MOMENTS.length; i++) {
            int moment = MOMENTS[i];
            String shot = name + "-" + NAMES[i];
            if (!everyMoment && !NAMES[i].equals("ribs") && !NAMES[i].equals("laid")) continue;
            steps.add(new Step(shot, 0, () -> DevAutoTest.waitUntil("tick " + moment + " of the split", 120, () -> since(mc) >= moment)));
            steps.add(new Step(shot + "-shot", 0, () -> DevAutoTest.shot(mc, shot)));
        }
        steps.add(new Step(name + "-laid-check", 0, () -> {
            if (SplitRemains.count() != remainsBefore + 2) DevAutoTest.fail("the " + kind + "'s two halves not kept on the ground");
            if (body != null && !SplitRemains.hides(body)) DevAutoTest.fail("the " + kind + " still drawn whole, lying in halves");
            DevAutoTest.waitUntil("the split " + kind + " dead", 60, () -> body == null || body.isDeadOrDying() || body.isRemoved());
        }));
        steps.add(new Step(name + "-over", 0, () -> DevAutoTest.waitUntil("the grab over", 60, () -> GrabClient.timing(mc.player) == null)));
        steps.add(new Step(name + "-frames", 0, () -> {
            DevAutoTest.watch(() -> {});
            PoseReadout.recordFrames(false);
            frameCheck.report();
            frameCheck = new PoseFrameCheck("split", true, MAX_HAND_MISS);
        }));
        //? if <26.1 {
        // The models are shared: the next body drawn with this one must stand as vanilla has it (1.x does not
        // set a leg's place again for each frame; 26.x resets the whole pose before each).
        steps.add(new Step(name + "-model-back", 2, () -> {
            if (body != null && mc.getEntityRenderDispatcher().getRenderer(body) instanceof LivingEntityRenderer renderer
                    && renderer.getModel() instanceof HumanoidModel<?> model && Math.abs(model.leftLeg.x - LEG_X) > 1.0E-3F) {
                DevAutoTest.fail("the " + kind + " model's left leg left at x " + model.leftLeg.x + " after the split");
            }
        }));
        //?}
        steps.add(new Step(name + "-above", 3, () -> DevCamera.lookAt(new Vec3(X + 0.2, Y + (kind.equals("warden") ? 5.2 : 3.4), Z + 3.0), new Vec3(X, Y + 0.1, Z + 1.3))));
        steps.add(new Step(name + "-above-shot", 0, () -> DevAutoTest.shot(mc, name + "-laid-above")));
        if (everyMoment) {
            // Close up on each half, low: the cut, the skin, the ground under them.
            for (int sideIndex = 0; sideIndex < 2; sideIndex++) {
                double side = sideIndex == 0 ? 1.0 : -1.0;
                String shot = name + "-laid-close-" + (sideIndex == 0 ? "east" : "west");
                steps.add(new Step(shot, 3, () -> DevCamera.lookAt(new Vec3(X + 0.35 * side, Y + 0.75, Z + 0.55),
                        new Vec3(X + 1.25 * side, Y + 0.1, Z + 1.5))));
                steps.add(new Step(shot + "-shot", 0, () -> DevAutoTest.shot(mc, shot)));
            }
            // The ground under them dug away: they fall onto what is below (two blocks down).
            steps.add(new Step(name + "-dig", 0, () -> {
                DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:air", (int) X - 4, (int) Y - 2, (int) Z - 1, (int) X + 4, (int) Y - 1, (int) Z + 4));
                DevAutoTest.waitUntil("the halves fallen two blocks", 60, () -> SplitRemains.lowest() < -1.6 && SplitRemains.areStill());
            }));
            steps.add(new Step(name + "-dug", 10, () -> {
                double drop = SplitRemains.lowest();
                if (drop < -2.1) DevAutoTest.fail("a half fell through the ground below, " + drop + " blocks");
                // The blood on the ground dug away fell too, onto what is below.
                int floating = Blood.floatingSplatters(mc.level);
                if (floating > 0) DevAutoTest.fail(floating + " blood splatters left in the air");
                DevCamera.lookAt(new Vec3(X - 2.6, Y + 0.4, Z + 3.4), new Vec3(X, Y - 1.8, Z + 1.3));
            }));
            steps.add(new Step(name + "-dug-shot", 0, () -> DevAutoTest.shot(mc, name + "-laid-fallen")));
            steps.add(new Step(name + "-back", 3, () -> DevCamera.lookAt(new Vec3(X - 2.6, Y + 1.2, Z + 3.4), new Vec3(X, Y + 0.3, Z + 1.3))));
            steps.add(new Step(name + "-back-shot", 0, () -> DevAutoTest.shot(mc, name + "-laid-back")));
            steps.add(new Step(name + "-refill", 5, () -> {
                DevGame.command(mc, "kill @e[type=minecraft:item]");
                DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:dirt", (int) X - 4, (int) Y - 2, (int) Z - 1, (int) X + 4, (int) Y - 2, (int) Z + 4));
                DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:grass_block", (int) X - 4, (int) Y - 1, (int) Z - 1, (int) X + 4, (int) Y - 1, (int) Z + 4));
            }));
        }
    }

    /** Ticks into the split the local player is doing (this client's clock), or -1. */
    private static float since(Minecraft mc) {
        GrabClient.Timing timing = GrabClient.timing(mc.player);
        return timing == null || Float.isNaN(timing.sinceSplit()) ? -1.0F : timing.sinceSplit();
    }

    private static String kind(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
