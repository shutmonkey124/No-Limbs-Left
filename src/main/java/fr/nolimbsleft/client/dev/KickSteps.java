package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Decapitations;
import fr.nolimbsleft.client.gore.SeveredLimbDrawing;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Torn-off limbs and heads as ragdolls: an arm, a leg and a head thrown on flat ground, onto steps, over a ledge and at a wall, those
 * of other bodies, then kicked by the player walking, and sprinting. Every tick, each is checked: never a jump, never
 * under the ground, and at rest where the server has it. Screenshots {@code kick-*}. The same kicks by a guest, watched by the host, in
 * the two-client test ({@code LIMBBYLIMB_AUTOTEST_LAN=kick-host} and {@code kick-guest}, run as {@link GrabSteps}).
 */
final class KickSteps {

    private static final double X = 230.5;
    private static final double Y = -60.0;
    private static final double Z = 60.5;
    private static final String TAG = "nolimbsleft_kick";
    /** Whose limbs, a lane each: heads are told apart by their owner. */
    private static final String[] OWNERS = {"zombie", "husk", "piglin", "vindicator"};
    private static final String[] OTHERS = {"enderman", "skeleton", "zombie {IsBaby:1b,%s}"};
    private static final double LANE = 3.0;
    private static final int LIFETIME = 20 * 120;
    /** Drawn further from where it was going than this in a tick (blocks), it jumped. */
    private static final double JUMP = 0.75;
    private static final int TIMEOUT = 20 * 120;
    private static final String GUEST = "Temoin";

    private static final Map<Integer, Vec3> DRAWN = new HashMap<>();
    private static final Map<Integer, Vec3> SPEED = new HashMap<>();
    private static final Map<Integer, Vec3> STARTED = new HashMap<>();
    private static double worst;
    private static SpineFrameCheck spines = new SpineFrameCheck();

    private KickSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("kick", 30, () -> {
            prepare(mc);
            DevGame.command(mc, "difficulty easy");
            place(mc, X + 20.0, Z, 0.0F);
            // Steps, a ledge (a hole in a floor one block up), a wall.
            fill(mc, LANE - 1.0, 0, 1.0, LANE + 1.0, 0, 9.0, "stone_bricks");
            fill(mc, LANE - 1.0, 1, 2.0, LANE + 1.0, 1, 9.0, "stone_bricks");
            fill(mc, LANE - 1.0, 2, 3.0, LANE + 1.0, 2, 9.0, "stone_bricks");
            fill(mc, 2 * LANE - 1.0, 0, -2.0, 2 * LANE + 1.0, 1, 1.0, "stone_bricks");
            fill(mc, 3 * LANE - 1.0, 0, 2.0, 3 * LANE + 1.0, 3, 2.0, "stone_bricks");
            for (int i = 0; i < OWNERS.length; i++) summon(mc, OWNERS[i], i * 1.5, 20.0);
            for (int i = 0; i < OTHERS.length; i++) summon(mc, OTHERS[i], (i + OWNERS.length) * 1.5, 20.0);
            summon(mc, "giant", 6.0, 32.0);
            film(mc, new Vec3(5.0, 3.0, 10.5), new Vec3(5.0, 2.0, 20.0));
        }));
        steps.add(new Step("kick-owners-safe", 10, () -> DevGame.command(mc, "effect give @e[tag=" + TAG + "] minecraft:fire_resistance infinite 1 true")));
        steps.add(new Step("kick-owners", 5, () -> DevAutoTest.shot(mc, "kick-owners")));
        steps.add(new Step("kick-throw", 0, () -> {
            film(mc, new Vec3(4.6, 5.2, -5.2), new Vec3(4.6, 0.4, 1.2));
            for (int lane = 0; lane < OWNERS.length; lane++) {
                double high = lane == 2 ? 3.4 : lane == 1 ? 3.0 : 1.5;
                double far = lane == 1 || lane == 2 ? 0.1 : 0.0;
                spawn(mc, OWNERS[lane], Limb.RIGHT_ARM, new Vec3(lane * LANE - 0.6, high, -1.6), new Vec3(0.0, 0.2, 0.2 + far));
                spawn(mc, OWNERS[lane], Limb.LEFT_LEG, new Vec3(lane * LANE, high - 0.3, -1.6), new Vec3(0.0, 0.2, 0.22 + far));
                spawn(mc, OWNERS[lane], Limb.HEAD, new Vec3(lane * LANE + 0.6, high, -1.6), new Vec3(0.0, 0.22, 0.24 + far));
            }
            DevAutoTest.waitUntil("the limbs thrown", 20, () -> limbs(mc).size() == 3 * OWNERS.length);
        }));
        for (int i = 0; i < 14; i++) shotStep(steps, mc, String.format(Locale.ROOT, "kick-thrown-%02d", i), i < 8 ? 1 : 3);
        steps.add(new Step("kick-thrown-rest", 10, () -> DevAutoTest.waitUntil("the limbs at rest", 200, () -> atRest(mc))));
        steps.add(new Step("kick-thrown-check", 0, () -> checkRest(mc, "thrown")));
        for (int lane = 0; lane < OWNERS.length; lane++) {
            double x = lane * LANE;
            String name = "kick-lies-" + new String[] {"flat", "steps", "ledge", "wall"}[lane];
            // Seen from where nothing hides them: the ledge from its foot.
            Vec3 from = lane == 1 ? new Vec3(x + 0.8, 3.6, -0.9) : lane == 2 ? new Vec3(x + 0.6, 2.2, 5.2) : new Vec3(x - 1.4, 1.9, -1.9);
            Vec3 to = lane == 1 ? new Vec3(x, 1.0, 2.0) : lane == 2 ? new Vec3(x, 0.8, 1.6) : new Vec3(x, 0.2, 1.0);
            steps.add(new Step(name + "-look", 4, () -> film(mc, from, to)));
            steps.add(new Step(name, 0, () -> DevAutoTest.shot(mc, name)));
        }

        steps.add(new Step("kick-others", 5, () -> {
            clear(mc);
            film(mc, new Vec3(0.0, 3.6, -13.2), new Vec3(0.0, 0.2, -8.6));
        }));
        steps.add(new Step("kick-others-throw", 0, () -> {
            spawn(mc, "enderman", Limb.LEFT_ARM, new Vec3(-2.4, 1.8, -9.0), new Vec3(0.0, 0.2, 0.05));
            spawn(mc, "enderman", Limb.HEAD, new Vec3(-1.0, 1.8, -9.6), new Vec3(0.0, 0.2, 0.05));
            spawn(mc, "skeleton", Limb.RIGHT_ARM, new Vec3(0.0, 1.4, -10.0), new Vec3(0.0, 0.2, 0.05));
            spawn(mc, "baby", Limb.RIGHT_LEG, new Vec3(1.0, 1.0, -10.0), new Vec3(0.0, 0.2, 0.05));
            spawn(mc, "baby", Limb.HEAD, new Vec3(1.8, 1.0, -10.0), new Vec3(0.0, 0.2, 0.05));
            spawn(mc, "giant", Limb.RIGHT_ARM, new Vec3(0.0, 4.0, -5.0), new Vec3(0.0, 0.2, 0.0));
            DevAutoTest.waitUntil("the others' limbs at rest", 300, () -> limbs(mc).size() == 6 && atRest(mc));
        }));
        steps.add(new Step("kick-others-check", 4, () -> checkRest(mc, "others'")));
        steps.add(new Step("kick-others-shot", 0, () -> DevAutoTest.shot(mc, "kick-others")));

        for (boolean sprint : new boolean[] {false, true}) {
            String name = sprint ? "kick-sprinting" : "kick-walking";
            // Cleared some ticks before new ones come: the command would take those too.
            steps.add(new Step(name + "-clear", 10, () -> clear(mc)));
            steps.add(new Step(name, 0, () -> {
                place(mc, X - 6.0, Z - 4.0, 0.0F);
                film(mc, new Vec3(-10.5, 2.6, 1.0), new Vec3(-6.0, 0.3, 1.4));
                lay(mc);
                DevAutoTest.waitUntil("the limbs lying in the way", 200, () -> limbs(mc).size() == 3 && atRest(mc));
            }));
            steps.add(new Step(name + "-go", 7, () -> go(mc, sprint)));
            for (int i = 0; i < 14; i++) shotStep(steps, mc, String.format(Locale.ROOT, "%s-%02d", name, i), 1);
            steps.add(new Step(name + "-stop", 0, () -> {
                stop(mc);
                DevAutoTest.waitUntil("the kicked limbs at rest", 200, () -> atRest(mc));
            }));
            steps.add(new Step(name + "-check", 5, () -> {
                checkRest(mc, "kicked");
                checkKicked(mc, sprint ? "sprinting" : "walking");
                film(mc, new Vec3(-8.5, 5.0, -3.5), new Vec3(-6.0, 0.0, 3.0));
            }));
            steps.add(new Step(name + "-after", 0, () -> DevAutoTest.shot(mc, name + "-after")));
        }
        steps.add(new Step("kick-end", 5, () -> {
            end(mc);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "difficulty peaceful");
        }));
        return steps;
    }

    // --- Two clients ---

    static List<Step> host(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("kick-host", 0, () -> {
            DevGame.gameRule(mc, "sendCommandFeedback", false);
            prepare(mc);
            if (!DevGame.publish(mc, LanSyncSteps.PORT)) DevAutoTest.fail("could not open the world to LAN on port " + LanSyncSteps.PORT);
            DevAutoTest.waitUntil("the guest to join", TIMEOUT, () -> GrabSteps.other(mc) != null);
        }));
        steps.add(new Step("kick-host-place", 40, () -> {
            place(mc, X - 2.0, Z + 1.0, 90.0F);
            DevGame.command(mc, "gamemode creative " + GUEST);
            DevGame.command(mc, format("tp %s %.2f %.2f %.2f 0 25", GUEST, X - 6.0, Y, Z - 5.0));
            film(mc, new Vec3(-10.5, 2.6, 1.0), new Vec3(-6.0, 0.3, 1.4));
        }));
        for (int round = 0; round < 2; round++) {
            String name = "kick-host-" + round;
            steps.add(new Step(name + "-clear", 10, () -> clear(mc)));
            steps.add(new Step(name, 0, () -> {
                DevGame.command(mc, format("tp %s %.2f %.2f %.2f 0 25", GUEST, X - 6.0, Y, Z - 5.0));
                DevAutoTest.waitUntil("the guest back at the start", 100, () -> GrabSteps.other(mc) != null && GrabSteps.other(mc).getZ() < Z - 4.0);
            }));
            steps.add(new Step(name + "-lay", 0, () -> {
                lay(mc);
                // The guest goes once they lie still.
                DevAutoTest.waitUntil("the guest among the limbs", TIMEOUT, () -> limbs(mc).size() == 3 && GrabSteps.other(mc) != null && GrabSteps.other(mc).getZ() > Z - 1.0);
            }));
            for (int i = 0; i < 12; i++) shotStep(steps, mc, String.format(Locale.ROOT, "%s-%02d", name, i), 1);
            steps.add(new Step(name + "-rest", 60, () -> DevAutoTest.waitUntil("the kicked limbs at rest", 200, () -> atRest(mc))));
            steps.add(new Step(name + "-check", 60, () -> {
                checkRest(mc, "the guest's");
                checkKicked(mc, "by the guest");
                for (SeveredLimb limb : limbs(mc)) DevAutoTest.log(format("%s ends at %s", limb.limb().id(), limb.place(1.0F)));
            }));
        }
        steps.add(new Step("kick-host-leave", 0, () -> {
            clear(mc);
            DevAutoTest.waitUntil("the guest to leave", TIMEOUT, () -> GrabSteps.other(mc) == null);
        }));
        // Alone again: torn off by hand, the pieces go on from there without a jump.
        steps.addAll(TearSteps.thrownSteps(mc));
        steps.add(new Step("kick-host-end", 0, () -> end(mc)));
        return steps;
    }

    static List<Step> guest(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("kick-guest", 0, () -> prepare(mc)));
        for (int round = 0; round < 2; round++) {
            boolean sprint = round == 1;
            String name = "kick-guest-" + round;
            steps.add(new Step(name, 10, () -> DevAutoTest.waitUntil("the limbs lying in the way", TIMEOUT,
                    () -> limbs(mc).size() == 3 && atRest(mc) && mc.player.getZ() < Z - 4.0)));
            steps.add(new Step(name + "-go", 0, () -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                go(mc, sprint);
                DevAutoTest.waitUntil("the guest among the limbs", 100, () -> mc.player.getZ() > Z - 1.4);
            }));
            for (int i = 0; i < 12; i++) shotStep(steps, mc, String.format(Locale.ROOT, "%s-%02d", name, i), 1);
            steps.add(new Step(name + "-stop", 60, () -> {
                stop(mc);
                DevAutoTest.waitUntil("the kicked limbs at rest", 200, () -> atRest(mc));
            }));
            steps.add(new Step(name + "-check", 0, () -> {
                checkKicked(mc, sprint ? "sprinting" : "walking");
                for (SeveredLimb limb : limbs(mc)) DevAutoTest.log(format("%s ends at %s", limb.limb().id(), limb.place(1.0F)));
                DevAutoTest.waitUntil("the limbs cleared", TIMEOUT, () -> limbs(mc).isEmpty());
            }));
        }
        steps.add(new Step("kick-guest-end", 0, () -> end(mc)));
        return steps;
    }

    // --- Doing it ---

    private static void prepare(Minecraft mc) {
        mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
        DevGame.hideHud(mc, true);
        spines = new SpineFrameCheck();
        Decapitations.recordFrames(true);
        worst = 0.0;
        DevAutoTest.watch(() -> watch(mc));
    }

    private static void end(Minecraft mc) {
        DevAutoTest.watch(() -> {});
        clear(mc);
        stop(mc);
        DevAutoTest.log(format("a torn-off limb's drawn speed changed by at most %.3f blocks per tick in a tick", worst));
        spines.report();
        Decapitations.recordFrames(false);
        DevCamera.lookAt(null, Vec3.ZERO);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        DevGame.hideHud(mc, false);
        mc.options.chatVisibility().set(ChatVisiblity.FULL);
    }

    private static void go(Minecraft mc, boolean sprint) {
        STARTED.clear();
        for (SeveredLimb limb : limbs(mc)) STARTED.put(limb.getId(), limb.place(1.0F));
        mc.options.keyUp.setDown(true);
        mc.options.keySprint.setDown(sprint);
    }

    private static void stop(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keySprint.setDown(false);
    }

    /** An arm, a head and a leg one after another in the way of the player at (X - 6, Z - 4), facing south. */
    private static void lay(Minecraft mc) {
        spawn(mc, "player", Limb.RIGHT_ARM, new Vec3(-6.1, 0.4, -0.6), Vec3.ZERO);
        spawn(mc, "player", Limb.HEAD, new Vec3(-5.9, 0.4, 0.6), Vec3.ZERO);
        spawn(mc, "player", Limb.LEFT_LEG, new Vec3(-6.1, 0.4, 1.8), Vec3.ZERO);
    }

    /** On the integrated server, {@code owner}'s {@code limb} at {@code at} (from X, Y, Z) going {@code motion}. */
    private static void spawn(Minecraft mc, String owner, Limb limb, Vec3 at, Vec3 motion) {
        var server = mc.getSingleplayerServer();
        var player = mc.player.getUUID();
        if (server == null) return;
        server.execute(() -> {
            Player host = server.getPlayerList().getPlayer(player);
            ServerLevel level = server.overworld();
            LivingEntity body = host;
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof LivingEntity living) || living == host) continue;
                String name = living.isBaby() ? "baby" : net.minecraft.world.entity.EntityType.getKey(living.getType()).getPath();
                if (name.equals(owner)) body = living;
            }
            level.addFreshEntity(SeveredLimb.create(level, body, limb, at.add(X, Y, Z), new Quaternionf().rotationY(0.6F * limb.ordinal()).rotateX(1.2F), motion, LIFETIME));
        });
    }

    private static void summon(Minecraft mc, String mob, double x, double z) {
        String tags = "NoAI:1b,Silent:1b,Tags:[\"" + TAG + "\"],Rotation:[180f,0f]";
        String what = mob.contains("{") ? String.format(Locale.ROOT, mob, tags) : mob + " {" + tags + "}";
        String[] parts = what.split(" ", 2);
        DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f %s", parts[0], X + x, Y, Z + z, parts[1]));
    }

    private static void fill(Minecraft mc, double x0, int y0, double z0, double x1, int y1, double z1, String block) {
        DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:%s", (int) Math.floor(X + x0), (int) Y + y0, (int) Math.floor(Z + z0),
                (int) Math.floor(X + x1), (int) Y + y1, (int) Math.floor(Z + z1), block));
    }

    private static void place(Minecraft mc, double x, double z, float yaw) {
        DevGame.command(mc, format("tp @s %.2f %.2f %.2f %.1f 0", x, Y, z, yaw));
    }

    private static void clear(Minecraft mc) {
        if (mc.getSingleplayerServer() != null) DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
    }

    /** Films {@code target} from {@code from}, both from X, Y, Z. */
    private static void film(Minecraft mc, Vec3 from, Vec3 target) {
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        DevCamera.lookAt(from.add(X, Y, Z), target.add(X, Y, Z));
    }

    private static void shotStep(List<Step> steps, Minecraft mc, String name, int wait) {
        steps.add(new Step(name, wait, () -> {
            DevAutoTest.shot(mc, name);
        }));
    }

    // --- Checking it ---

    private static List<SeveredLimb> limbs(Minecraft mc) {
        List<SeveredLimb> limbs = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) if (entity instanceof SeveredLimb severed) limbs.add(severed);
        return limbs;
    }

    private static boolean atRest(Minecraft mc) {
        for (SeveredLimb limb : limbs(mc)) if (!limb.isResting() || limb.tickCount < 20) return false;
        return true;
    }

    /** Every tick: what is drawn goes on from where it was, as it was going. */
    private static void watch(Minecraft mc) {
        spines.check(DevAutoTest.stepName());
        for (SeveredLimb limb : limbs(mc)) {
            Vec3 now = limb.place(1.0F);
            Vec3 before = DRAWN.put(limb.getId(), now);
            if (before == null) continue;
            if (limb.place(0.0F).distanceTo(before) > 0.002 && limb.tickCount > 1) {
                DevAutoTest.fail(format("the %s jumps by %.3f between two ticks (%s)", limb.limb().id(), limb.place(0.0F).distanceTo(before), DevAutoTest.stepName()));
            }
            Vec3 speed = now.subtract(before);
            Vec3 speedBefore = SPEED.put(limb.getId(), speed);
            if (speedBefore == null) continue;
            double change = speed.distanceTo(speedBefore);
            worst = Math.max(worst, change);
            if (change > JUMP) DevAutoTest.fail(format("the %s changes speed by %.2f in a tick (%s)", limb.limb().id(), change, DevAutoTest.stepName()));
        }
    }

    /** They lie on something, and where the server has them. */
    private static void checkRest(Minecraft mc, String what) {
        for (SeveredLimb limb : limbs(mc)) {
            Vec3 at = SeveredLimbDrawing.place(limb, 1.0F);
            Entity there = mc.getSingleplayerServer().overworld().getEntity(limb.getUUID());
            double apart = there instanceof SeveredLimb other ? other.position().distanceTo(limb.position()) : Double.NaN;
            DevAutoTest.log(format("%s %s rests at %.2f %.2f %.2f, %.4f from the server's", what, limb.limb().id(), at.x - X, at.y - Y, at.z - Z, apart));
            if (!(apart < 0.05)) DevAutoTest.fail("the " + limb.limb().id() + " does not lie where the server has it");
            if (at.y < Y + 0.03) DevAutoTest.fail("the " + limb.limb().id() + " lies in the ground");
        }
    }

    private static void checkKicked(Minecraft mc, String how) {
        for (SeveredLimb limb : limbs(mc)) {
            Vec3 from = STARTED.get(limb.getId());
            if (from == null) continue;
            double far = limb.place(1.0F).distanceTo(from);
            DevAutoTest.log(format("%s, the %s went %.2f blocks", how, limb.limb().id(), far));
            if (far < 0.3) DevAutoTest.fail("the " + limb.limb().id() + " was not kicked");
        }
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }
}
