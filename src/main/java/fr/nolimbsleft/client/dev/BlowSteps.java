package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * What is left of bodies struck with the attack button: a head in its middle, on either side, and sprinting, an arm, a corpse; the
 * button held does not dig the ground behind. Screenshots {@code blow-*}. The same head and corpse struck by the
 * host, watched by the guest, in the two-client test ({@code LIMBBYLIMB_AUTOTEST_LAN=blow-host} and {@code blow-guest}, run as {@link GrabSteps}).
 */
final class BlowSteps {

    private static final double X = 30.5;
    private static final double Y = -60.0;
    private static final double Z = 90.5;
    private static final double AWAY = 1.9;
    private static final int TIMEOUT = 20 * 120;
    private static final String TAG = "nolimbsleft_blow";

    @Nullable
    private static Vec3 from;

    private BlowSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("blow", 30, () -> {
            DevGame.command(mc, "difficulty easy");
            stand(mc);
        }));
        strike(steps, mc, "blow-head", Limb.HEAD, 0.0, false, 3.0);
        strike(steps, mc, "blow-head-left", Limb.HEAD, 0.13, false, 3.0);
        strike(steps, mc, "blow-head-right", Limb.HEAD, -0.13, false, 3.0);
        strike(steps, mc, "blow-head-sprinting", Limb.HEAD, 0.0, true, 6.0);
        strike(steps, mc, "blow-arm", Limb.RIGHT_ARM, 0.0, false, 2.5);
        die(steps, mc, "blow-corpse");
        blow(steps, mc, "blow-corpse", BlowSteps::corpsePlace, 0.0, false);
        steps.add(new Step("blow-corpse-check", 0, () -> {
            Vec3 gone = gone("blow-corpse", corpsePlace());
            if (gone.z < 0.35) DevAutoTest.fail("the corpse only went " + gone.z);
        }));
        half(steps, mc);
        steps.add(new Step("blow-end", 5, () -> {
            clear(mc);
            DevGame.command(mc, "difficulty peaceful");
        }));
        return steps;
    }

    /** A husk split in half, one of its halves struck. */
    private static void half(List<Step> steps, Minecraft mc) {
        steps.add(new Step("blow-half-clear", 12, () -> {
            clear(mc);
            stand(mc);
        }));
        steps.add(new Step("blow-half-summon", 12, () -> {
            summon(mc);
            // Within arm's reach.
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 10", X, Y, Z + AWAY - 1.1));
        }));
        steps.add(new Step("blow-half-grab", 25, () -> DevAutoTest.press(KeyBindings.GRAB)));
        steps.add(new Step("blow-half-split", 30, () -> {
            GrabClient.split();
            DevAutoTest.waitUntil("the halves lying", 300, () -> SplitRemains.count() == 2 && SplitRemains.areStill());
        }));
        steps.add(new Step("blow-half-near", 15, () -> {
            Vec3 at = halfPlace();
            if (at != null) DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 40", at.x, Y, at.z - AWAY));
        }));
        blow(steps, mc, "blow-half", BlowSteps::halfPlace, 0.0, false);
        steps.add(new Step("blow-half-check", 0, () -> {
            Vec3 gone = gone("blow-half", halfPlace());
            if (gone.z < 0.5) DevAutoTest.fail("the half only went " + gone.z);
        }));
    }

    private static void strike(List<Step> steps, Minecraft mc, String name, Limb limb, double aside, boolean sprinting, double least) {
        lay(steps, mc, name, limb);
        blow(steps, mc, name, () -> place(mc), aside, sprinting);
        steps.add(new Step(name + "-check", 0, () -> {
            Vec3 gone = gone(name, place(mc));
            if (gone.z < least) DevAutoTest.fail(name + " only went " + gone.z);
            // Facing south, the player's left is east.
            if (gone.x * aside > 0.0) DevAutoTest.fail(name + " did not go to the other side: " + gone.x);
            if (mc.level.getBlockState(BlockPos.containing(X, Y - 0.5, Z + AWAY)).isAir()) DevAutoTest.fail(name + " dug the ground");
        }));
    }

    // --- Two clients ---

    static List<Step> host(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("blow-host", 0, () -> {
            stand(mc);
            if (!DevGame.publish(mc, LanSyncSteps.PORT)) DevAutoTest.fail("could not open the world to LAN on port " + LanSyncSteps.PORT);
            DevAutoTest.waitUntil("the guest to join", TIMEOUT, () -> GrabSteps.other(mc) != null);
        }));
        steps.add(new Step("blow-host-place", 60, () -> {
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, format("tp Temoin %.2f %.2f %.2f 90 20", X + 5.0, Y, Z + 2.0));
        }));
        lay(steps, mc, "blow-host-head", Limb.HEAD);
        steps.add(new Step("blow-host-head-seen", 40, () -> {}));
        blow(steps, mc, "blow-host-head", () -> place(mc), 0.1, false);
        steps.add(new Step("blow-host-head-check", 60, () -> gone("blow-host-head", place(mc))));
        die(steps, mc, "blow-host-corpse");
        steps.add(new Step("blow-host-corpse-seen", 40, () -> {}));
        blow(steps, mc, "blow-host-corpse", BlowSteps::corpsePlace, 0.0, false);
        steps.add(new Step("blow-host-corpse-check", 60, () -> gone("blow-host-corpse", corpsePlace())));
        steps.add(new Step("blow-host-leave", 0, () -> {
            clear(mc);
            DevAutoTest.waitUntil("the guest to leave", TIMEOUT, () -> GrabSteps.other(mc) == null);
        }));
        return steps;
    }

    static List<Step> guest(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        seen(steps, mc, "blow-guest-head", () -> place(mc), 3.0);
        seen(steps, mc, "blow-guest-corpse", BlowSteps::corpsePlace, 0.35);
        return steps;
    }

    private static void seen(List<Step> steps, Minecraft mc, String name, Supplier<Vec3> what, double least) {
        steps.add(new Step(name, 45, () -> DevAutoTest.waitUntil(name + " there", TIMEOUT, () -> what.get() != null)));
        steps.add(new Step(name + "-lies", 0, () -> {
            from = what.get();
            DevAutoTest.waitUntil(name + " struck", 400, () -> what.get() != null && what.get().distanceTo(from) > 0.2);
        }));
        steps.add(new Step(name + "-struck", 75, () -> DevAutoTest.shot(mc, name)));
        steps.add(new Step(name + "-check", 0, () -> {
            Vec3 gone = gone(name, what.get());
            if (gone.z < least) DevAutoTest.fail(name + " only went " + gone.z);
        }));
    }

    // --- Doing it ---

    /** Something torn off the player lies in front of them. */
    private static void lay(List<Step> steps, Minecraft mc, String name, Limb limb) {
        steps.add(new Step(name + "-clear", 12, () -> {
            clear(mc);
            stand(mc);
        }));
        steps.add(new Step(name + "-lay", 0, () -> {
            var server = mc.getSingleplayerServer();
            var player = mc.player.getUUID();
            server.execute(() -> {
                Player host = server.getPlayerList().getPlayer(player);
                ServerLevel level = server.overworld();
                level.addFreshEntity(SeveredLimb.create(level, host, limb, new Vec3(X, Y + 0.4, Z + AWAY), new Quaternionf().rotationZ(1.5F), Vec3.ZERO, 2400));
            });
            DevAutoTest.waitUntil(name + " at rest", 200, () -> limb(mc) != null && limb(mc).isResting() && limb(mc).tickCount > 25);
        }));
    }

    /** A husk loses its head in front of the player, who then stands within reach of where it fell. */
    private static void die(List<Step> steps, Minecraft mc, String name) {
        steps.add(new Step(name + "-clear", 12, () -> {
            clear(mc);
            stand(mc);
        }));
        steps.add(new Step(name + "-summon", 12, () -> summon(mc)));
        steps.add(new Step(name + "-die", 70, () -> DevGame.command(mc, "limb @e[tag=" + TAG + "] head remove")));
        steps.add(new Step(name + "-dead", 15, () -> {
            if (Corpses.count() != 1) DevAutoTest.fail(Corpses.count() + " corpses to strike, not 1");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            Vec3 at = corpsePlace();
            if (at != null) DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 40", at.x, Y, at.z - AWAY));
        }));
    }

    /** The player looks at {@code what}, {@code aside} (blocks, east) of its middle, and presses the attack button, holding it a while. */
    private static void blow(List<Step> steps, Minecraft mc, String name, Supplier<Vec3> what, double aside, boolean sprinting) {
        steps.add(new Step(name + "-look", 15, () -> {
            from = what.get();
            if (from == null) return;
            Vec3 way = from.add(aside, 0.0, 0.0).subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
            mc.player.setXRot((float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())));
        }));
        steps.add(new Step(name + "-before", 0, () -> DevAutoTest.shot(mc, name + "-before")));
        steps.add(new Step(name, 2, () -> {
            mc.player.setSprinting(sprinting);
            mc.options.keyAttack.setDown(true);
            DevAutoTest.press(mc.options.keyAttack);
        }));
        for (int tick : new int[] {2, 5, 9}) steps.add(new Step(name + "-" + tick, tick == 2 ? 3 : 4, () -> DevAutoTest.shot(mc, name + "-" + tick)));
        steps.add(new Step(name + "-after", 65, () -> mc.options.keyAttack.setDown(false)));
    }

    private static Vec3 gone(String name, @Nullable Vec3 now) {
        if (from == null || now == null) {
            DevAutoTest.fail(name + ": nothing there");
            return Vec3.ZERO;
        }
        Vec3 gone = now.subtract(from);
        DevAutoTest.log(format("%s went %.2f away and %.2f aside, to (%.2f, %.2f, %.2f)", name, gone.z, gone.x, now.x, now.y, now.z));
        return gone;
    }

    private static void stand(Minecraft mc) {
        DevCamera.lookAt(null, Vec3.ZERO);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 40", X, Y, Z));
    }

    private static void clear(Minecraft mc) {
        DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
        DevGame.command(mc, "kill @e[tag=" + TAG + "]");
        Corpses.clear();
    }

    private static void summon(Minecraft mc) {
        DevGame.command(mc, format("summon minecraft:husk %.2f %.2f %.2f {NoAI:1b,Silent:1b,Tags:[\"%s\"],Rotation:[90f,0f]}", X, Y, Z + AWAY, TAG));
    }

    @Nullable
    private static Vec3 halfPlace() {
        List<Vec3> places = SplitRemains.places();
        return places.isEmpty() ? null : places.get(0);
    }

    @Nullable
    private static SeveredLimb limb(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) if (entity instanceof SeveredLimb limb && !limb.isRemoved()) return limb;
        return null;
    }

    @Nullable
    private static Vec3 place(Minecraft mc) {
        SeveredLimb limb = limb(mc);
        return limb == null ? null : limb.place(1.0F);
    }

    @Nullable
    private static Vec3 corpsePlace() {
        List<Vec3> places = Corpses.places();
        return places.isEmpty() ? null : places.get(0);
    }

    private static String format(String text, Object... values) {
        return String.format(Locale.ROOT, text, values);
    }
}
