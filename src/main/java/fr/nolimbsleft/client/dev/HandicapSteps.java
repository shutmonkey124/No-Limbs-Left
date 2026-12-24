package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Vanilla movement with missing legs (taken by {@code /limb}), measured on a lane of its own: walking and
 * sprinting speed and a standing jump with every limb (checked against vanilla's own numbers), one leg
 * (hopping, a jump held down that does not repeat) and none (crawling on both arms, on one); no limb at
 * all (the keys move nothing, the body turns with the camera); the crawl's pose on the client and the
 * server, and screenshots ({@code handicap-*}). Every limb is restored at the end.
 */
final class HandicapSteps {

    private static final double GROUND_Y = -60;
    /** The lane runs towards +x along z = LANE_Z. */
    private static final double LANE_X = 200.5;
    private static final double LANE_Z = -10.5;
    /** Ticks for a command to reach the integrated server and its answer to come back (and the tear to settle). */
    private static final int ROUND_TRIP = 10;
    private static final int RUN_TICKS = 50;
    /** The average speed of a run is taken over its last ticks (hops make it uneven). */
    private static final int AVERAGE_TICKS = 20;
    /**
     * Vanilla's speed on flat ground, per unit of the movement speed attribute: the keys' 0.98 over what
     * the ground's friction (0.6, times 0.91) leaves of the speed each tick.
     */
    private static final double VANILLA_GROUND_SPEED_PER_ATTRIBUTE = 0.98 / (1 - 0.6 * 0.91);
    /** Vanilla's standing jump: 0.42 blocks/tick up, under its gravity and drag. */
    private static final double VANILLA_JUMP_HEIGHT = 1.2522;
    /** A jump's first tick rises more than this (a hop's, 0.22, does not). */
    private static final double JUMP_RISE = 0.3;

    // What the watcher measures every tick.
    private static Vec3 lastPosition;
    private static final List<Double> speeds = new ArrayList<>();
    private static double maxY;
    private static double attributeSpeed;
    private static int jumps;

    // What a step keeps for a later one, for comparisons.
    private static double fullWalk;
    private static double fullSprint;
    private static double fullJump;
    private static double crawlSpeed;
    private static Vec3 mark = Vec3.ZERO;

    private HandicapSteps() {}

    static List<Step> steps(Minecraft mc) {
        Options options = mc.options;
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("handicaps", 20, () -> {
            DevGame.command(mc, "gamemode survival");
            DevGame.gameRule(mc, "sendCommandFeedback", false);
            limbs(mc, "all", "restore");
            options.chatVisibility().set(ChatVisiblity.HIDDEN);
            options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevAutoTest.watch(() -> sample(mc.player));
        }));

        // Every limb: vanilla, exactly.
        steps.addAll(run(mc, "handicap-four-limbs-walk", false, (speed, expected, jump) -> {
            fullWalk = speed;
            fullJump = jump;
            if (Math.abs(speed - expected) > 0.001) DevAutoTest.fail("walking with every limb is not vanilla's speed");
            if (Math.abs(jump - VANILLA_JUMP_HEIGHT) > 0.005) DevAutoTest.fail("the jump with every limb is not vanilla's");
        }));
        steps.addAll(run(mc, "handicap-four-limbs-sprint", true, (speed, expected, jump) -> {
            fullSprint = speed;
            if (Math.abs(speed - expected) > 0.001) DevAutoTest.fail("sprinting with every limb is not vanilla's speed");
        }));
        steps.addAll(heldJump(mc, "handicap-four-limbs-held-jump", jumpCount -> {
            if (jumpCount < 2) DevAutoTest.fail("holding the jump key with every limb does not jump again, as vanilla does");
        }));

        // One leg: hopping at half the speed, a weaker jump that does not repeat.
        steps.add(limbStep(mc, "handicap-one-leg", "right_leg", "remove"));
        steps.addAll(run(mc, "handicap-one-leg-walk", false, (speed, expected, jump) -> {
            checkRatio("hopping on one leg, walking", speed / fullWalk, 0.45, 0.55);
            if (jump > 0.8 * fullJump || jump < 0.4) DevAutoTest.fail("the jump on one leg is not weaker");
        }));
        steps.addAll(run(mc, "handicap-one-leg-sprint", true, (speed, expected, jump) ->
                checkRatio("hopping on one leg, sprinting", speed / fullSprint, 0.45, 0.55)));
        steps.addAll(heldJump(mc, "handicap-one-leg-held-jump", jumpCount -> {
            if (jumpCount != 1) DevAutoTest.fail("holding the jump key on one leg jumped " + jumpCount + " times instead of once");
        }));
        steps.add(new Step("handicap-one-leg-hop", 6, () -> {
            teleport(mc, LANE_X, GROUND_Y, LANE_Z - 6, -90);
            options.keyUp.setDown(true);
        }));
        steps.add(new Step("handicap-one-leg-hop-air", 30, () -> {}));
        steps.add(new Step("handicap-one-leg-hop-shot", 0, () -> {
            DevAutoTest.log(format("hopping: feet %.2f blocks up, on ground %s", mc.player.getY() - GROUND_Y, mc.player.onGround()));
            DevAutoTest.shot(mc, "handicap-hop");
            options.keyUp.setDown(false);
        }));

        // No legs: crawling, on two arms then one.
        steps.add(limbStep(mc, "handicap-no-legs", "left_leg", "remove"));
        steps.add(new Step("handicap-crawl-pose", 0, () -> checkPose(mc, Pose.SWIMMING, "without legs")));
        steps.addAll(run(mc, "handicap-crawl", false, (speed, expected, jump) -> {
            crawlSpeed = speed;
            if (Math.abs(speed - 0.05) > 0.003) DevAutoTest.fail("crawling on both arms is not at 0.05 blocks/tick");
            if (jump > 0.05) DevAutoTest.fail("a player without legs jumped");
        }));
        steps.addAll(crawlShots(mc, "handicap-crawl"));
        steps.add(limbStep(mc, "handicap-crawl-one-arm", "left_arm", "remove"));
        steps.addAll(run(mc, "handicap-crawl-one-arm", false, (speed, expected, jump) -> {
            if (Math.abs(speed - 0.025) > 0.003 || speed >= crawlSpeed) DevAutoTest.fail("crawling on one arm is not at 0.025 blocks/tick");
        }));
        steps.addAll(crawlShots(mc, "handicap-crawl-one-arm"));

        // No limbs: nothing moves but the camera, and the body with it.
        steps.add(limbStep(mc, "handicap-no-limbs", "right_arm", "remove"));
        steps.add(new Step("handicap-no-limbs-push", RUN_TICKS, () -> {
            mark = mc.player.position();
            options.keyUp.setDown(true);
            options.keyJump.setDown(true);
        }));
        steps.add(new Step("handicap-no-limbs-turn", 3, () -> {
            double moved = mc.player.position().distanceTo(mark);
            DevAutoTest.log(format("no limbs: %.3f blocks moved with the keys held", moved));
            if (moved > 0.02) DevAutoTest.fail("a player without limbs moved");
            releaseKeys(options);
            mc.player.setYRot(mc.player.getYRot() + 120);
        }));
        steps.add(new Step("handicap-no-limbs-turned", 0, () -> {
            LocalPlayer player = mc.player;
            float gap = Math.abs(((player.yBodyRot - player.getYRot()) % 360 + 540) % 360 - 180);
            DevAutoTest.log(format("no limbs: body %.1f degrees off the camera after turning, %.3f blocks moved", gap, player.position().distanceTo(mark)));
            if (gap > 1) DevAutoTest.fail("the body of a player without limbs does not turn with the camera");
            if (player.position().distanceTo(mark) > 0.02) DevAutoTest.fail("turning moved a player without limbs");
            DevAutoTest.shot(mc, "handicap-no-limbs");
        }));

        steps.add(new Step("handicap-end", ROUND_TRIP, () -> {
            limbs(mc, "all", "restore");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            options.setCameraType(CameraType.FIRST_PERSON);
            options.chatVisibility().set(ChatVisiblity.FULL);
            DevAutoTest.watch(() -> {});
        }));
        steps.add(new Step("handicap-end-check", 0, () -> checkPose(mc, Pose.STANDING, "with every limb back")));
        return steps;
    }

    private interface RunCheck {
        /** {@code expected}: vanilla's speed on this ground for the movement speed the player had. */
        void check(double speed, double expected, double jump);
    }

    private interface JumpCountCheck {
        void check(int jumps);
    }

    /** A run along the lane, walking or sprinting (average speed at the end), then a standing jump (height). */
    private static List<Step> run(Minecraft mc, String name, boolean sprint, RunCheck check) {
        Options options = mc.options;
        double[] speed = new double[2];
        return List.of(
                new Step(name + "-start", 10, () -> {
                    DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
                    teleport(mc, LANE_X, GROUND_Y, LANE_Z, -90);
                }),
                new Step(name + "-run", RUN_TICKS, () -> {
                    speeds.clear();
                    options.keyUp.setDown(true);
                    options.keySprint.setDown(sprint);
                }),
                new Step(name + "-stop", 20, () -> {
                    double sum = 0;
                    for (int i = speeds.size() - AVERAGE_TICKS; i < speeds.size(); i++) sum += speeds.get(i);
                    speed[0] = sum / AVERAGE_TICKS;
                    speed[1] = attributeSpeed * VANILLA_GROUND_SPEED_PER_ATTRIBUTE;
                    releaseKeys(options);
                }),
                new Step(name + "-jump", 1, () -> {
                    maxY = mc.player.getY();
                    mark = mc.player.position();
                    options.keyJump.setDown(true);
                }),
                new Step(name + "-jump-release", 25, () -> options.keyJump.setDown(false)),
                new Step(name + "-measure", 0, () -> {
                    double jump = maxY - mark.y;
                    DevAutoTest.log(format("%s: ground speed %.4f blocks/tick (average of the last %d ticks of a %d tick run; vanilla %.4f), standing jump %.4f blocks",
                            name, speed[0], AVERAGE_TICKS, RUN_TICKS, speed[1], jump));
                    check.check(speed[0], speed[1], jump);
                }));
    }

    /** The jump key held for 2 seconds, standing: how many times the player takes off. */
    private static List<Step> heldJump(Minecraft mc, String name, JumpCountCheck check) {
        Options options = mc.options;
        return List.of(
                new Step(name, 40, () -> {
                    jumps = 0;
                    options.keyJump.setDown(true);
                }),
                new Step(name + "-measure", 20, () -> {
                    options.keyJump.setDown(false);
                    DevAutoTest.log(format("%s: %d jumps in 40 ticks with the key held", name, jumps));
                    check.check(jumps);
                }));
    }

    /** Screenshots of a crawl: from the front and the back, at two moments of the stroke, and in first person. */
    private static List<Step> crawlShots(Minecraft mc, String name) {
        Options options = mc.options;
        return List.of(
                new Step(name + "-shots", 15, () -> {
                    teleport(mc, LANE_X, GROUND_Y, LANE_Z + 6, -90);
                    options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    options.keyUp.setDown(true);
                }),
                new Step(name + "-front", 6, () -> DevAutoTest.shot(mc, name + "-front")),
                new Step(name + "-front-later", 0, () -> {
                    DevAutoTest.shot(mc, name + "-front-later");
                    options.setCameraType(CameraType.THIRD_PERSON_BACK);
                }),
                new Step(name + "-back", 6, () -> DevAutoTest.shot(mc, name + "-back")),
                new Step(name + "-back-later", 0, () -> {
                    DevAutoTest.shot(mc, name + "-back-later");
                    options.setCameraType(CameraType.FIRST_PERSON);
                    mc.player.setXRot(30);
                }),
                new Step(name + "-first-person", 0, () -> {
                    LocalPlayer player = mc.player;
                    DevAutoTest.log(format("%s: eyes %.2f blocks above the feet, box %.2f high", name, player.getEyeHeight(), player.getBbHeight()));
                    if (player.getEyeHeight() > 0.5) DevAutoTest.fail(name + ": the eyes are not down at crawling height");
                    DevAutoTest.shot(mc, name + "-first-person");
                    options.keyUp.setDown(false);
                    player.setXRot(0);
                    options.setCameraType(CameraType.THIRD_PERSON_BACK);
                }));
    }

    private static Step limbStep(Minecraft mc, String name, String limb, String action) {
        return new Step(name, ROUND_TRIP, () -> limbs(mc, limb, action));
    }

    private static void checkRatio(String what, double ratio, double min, double max) {
        DevAutoTest.log(format("%s: %.3f of the speed with every limb", what, ratio));
        if (ratio < min || ratio > max) DevAutoTest.fail(what + " is not about half the speed with every limb");
    }

    /** The local player's pose, and the same player's on the integrated server (which vanilla sends to the others). */
    private static void checkPose(Minecraft mc, Pose expected, String when) {
        Pose client = mc.player.getPose();
        ServerPlayer server = mc.getSingleplayerServer() == null ? null : mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
        Pose onServer = server == null ? null : server.getPose();
        DevAutoTest.log("pose " + when + ": " + client + " on the client, " + onServer + " on the server");
        if (client != expected || onServer != expected) DevAutoTest.fail("pose " + when + " is not " + expected);
    }

    private static void sample(LocalPlayer player) {
        Vec3 position = player.position();
        if (lastPosition != null) {
            speeds.add(Math.sqrt(square(position.x - lastPosition.x) + square(position.z - lastPosition.z)));
            if (position.y - lastPosition.y > JUMP_RISE) jumps++;
        }
        maxY = Math.max(maxY, position.y);
        attributeSpeed = player.getSpeed();
        lastPosition = position;
    }

    private static void limbs(Minecraft mc, String limb, String action) {
        DevGame.command(mc, "limb @s " + limb + " " + action);
    }

    private static void teleport(Minecraft mc, double x, double y, double z, float yaw) {
        DevGame.command(mc, format("tp @s %.2f %.2f %.2f %.1f 0", x, y, z, yaw));
    }

    private static void releaseKeys(Options options) {
        for (KeyMapping key : new KeyMapping[] {options.keyUp, options.keySprint, options.keyJump}) key.setDown(false);
    }

    private static double square(double value) {
        return value * value;
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }
}
