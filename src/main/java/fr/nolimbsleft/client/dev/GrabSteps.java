package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.pose.PoseReadout;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

//? if >=26.1 {
/*import fr.nolimbsleft.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.nolimbsleft.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * Grabbing a real player, tearing their limbs off, over LAN with two clients ({@code <MOD ID>_AUTOTEST_LAN}
 * set to {@code grab-host} for {@code runAutotest}, {@code grab-guest} for {@code runClient2}): the host
 * grabs the guest with the grab key, lifts them, opens the wheel with the use button and tears off their
 * right arm, then, gore off, their left leg, and lets go; grabs them again and tears their head off
 * ({@link DecapitationSteps}: the guest's own view, taken over by the victim's camera, the guest dying at the
 * end of the scene and respawning). Each side films the same moments from the same camera ({@link DevCamera},
 * from the side and over the grabber's shoulder), timed by its own grab clock (so both show the same phase),
 * and checks what it sees: the guest riding the host where it should be held, the snap
 * {@link GrabTuning#snapTick} ticks into the tear, the limb gone then and thrown the pull's way,
 * the guest let down. Every frame of every player model is checked ({@link PoseFrameCheck}: no jump,
 * segments of constant length, the grabber's hands on their targets). Screenshots {@code grab-host-*}
 * and {@code grab-guest-*}.
 */
final class GrabSteps {

    private static final double X = 130.5;
    private static final double Y = -60.0;
    private static final double Z = 15.5;
    private static final String GUEST = "Temoin";
    private static final int TIMEOUT = 20 * 180;
    private static final int ZOOMED_FOV = 55;
    /** The two cameras, the same on both clients: from the grabber's left, and over the grabber's right shoulder. */
    private static final Vec3 SIDE = new Vec3(X - 4.2, Y + 1.7, Z + 0.5);
    private static final Vec3 SIDE_AT = new Vec3(X, Y + 1.25, Z + 0.5);
    private static final Vec3 FRONT = new Vec3(X - 1.5, Y + 3.0, Z - 2.1);
    private static final Vec3 FRONT_AT = new Vec3(X, Y + 1.35, Z + 0.6);
    /** Furthest the grabber's hand may end from where it is aimed (blocks). */
    private static final double MAX_HAND_MISS = 0.01;

    private static PoseFrameCheck frameCheck = new PoseFrameCheck();
    private static int fov;
    private static String clientSettings = "";

    private GrabSteps() {}

    /** Is {@code screen} one the test goes on with: the limb wheel, or the guest's death screen? */
    static boolean goesOnWith(@Nullable Screen screen) {
        return screen instanceof LimbWheelScreen || screen instanceof DeathScreen;
    }

    static List<Step> host(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("grab-host", 0, () -> {
            DevGame.gameRule(mc, "sendCommandFeedback", false);
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            if (!DevGame.publish(mc, LanSyncSteps.PORT)) DevAutoTest.fail("could not open the world to LAN on port " + LanSyncSteps.PORT);
            DevAutoTest.log("waiting for " + GUEST + " on port " + LanSyncSteps.PORT);
            DevAutoTest.waitUntil("the guest to join", TIMEOUT, () -> other(mc) != null);
        }));
        steps.add(new Step("grab-host-place", 60, () -> {
            DevGame.command(mc, "gamemode survival @a");
            DevGame.command(mc, "effect give @a minecraft:resistance infinite 4 true");
            place(mc);
        }));
        steps.add(new Step("grab-host-film", 5, () -> film(mc)));
        steps.add(new Step("grab-host-grab", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the host to hold the guest", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        grabShots(steps, mc, "host", () -> mc.player);
        steps.add(new Step("grab-host-wheel", 3, () -> DevAutoTest.press(mc.options.keyUse)));
        steps.add(new Step("grab-host-wheel-hover", 2, () -> hover(mc, Limb.RIGHT_ARM)));
        steps.add(new Step("grab-host-wheel-shot", 0, () -> DevAutoTest.shot(mc, "grab-host-wheel")));
        steps.add(new Step("grab-host-tear-arm", 0, () -> choose(mc, Limb.RIGHT_ARM)));
        tearShots(steps, mc, "host", "arm", () -> mc.player, Limb.RIGHT_ARM, true);
        steps.add(new Step("grab-host-gore-off", 30, () -> gore(false)));
        steps.add(new Step("grab-host-wheel-leg", 3, () -> DevAutoTest.press(mc.options.keyUse)));
        steps.add(new Step("grab-host-tear-leg", 0, () -> choose(mc, Limb.LEFT_LEG)));
        tearShots(steps, mc, "host", "leg", () -> mc.player, Limb.LEFT_LEG, false);
        steps.add(new Step("grab-host-gore-on", 20, () -> gore(true)));
        steps.add(new Step("grab-host-release", 0, () -> {
            DevCamera.lookAt(SIDE, SIDE_AT);
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the host to let go", 40, () -> GrabClient.timing(mc.player) == null);
        }));
        released(steps, mc, "host", () -> other(mc));
        // Grabbed again, from where it began, for the head (which ends the grab, and the guest).
        steps.add(new Step("grab-host-regrab-place", 20, () -> place(mc)));
        steps.add(new Step("grab-host-regrab", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the host to hold the guest again", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("grab-host-held-again", 30, () -> {}));
        DecapitationSteps.grab(steps, mc, "host", "head", () -> mc.player, true);
        // Again, once the guest has respawned: a new head, the last one still lying about.
        steps.add(new Step("grab-host-regrab-respawned-place", 20, () -> place(mc)));
        steps.add(new Step("grab-host-regrab-respawned", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the host to hold the respawned guest", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("grab-host-held-respawned", 30, () -> {}));
        DecapitationSteps.grab(steps, mc, "host", "head-again", () -> mc.player, true);
        report(steps, mc, "host");
        steps.add(new Step("grab-host-wait-leave", 0, () -> DevAutoTest.waitUntil("the guest to leave", TIMEOUT, () -> other(mc) == null)));
        return steps;
    }

    static List<Step> guest(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("grab-guest", 0, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            film(mc);
            DevAutoTest.waitUntil("the guest to be held", TIMEOUT, () -> other(mc) != null && GrabClient.timing(other(mc)) != null);
        }));
        grabShots(steps, mc, "guest", () -> other(mc));
        steps.add(new Step("grab-guest-wait-tear", 0, () -> DevAutoTest.waitUntil("the host to tear an arm", TIMEOUT,
                () -> timing(other(mc), GrabClient.Timing::sinceTear) >= 0)));
        tearShots(steps, mc, "guest", "arm", () -> other(mc), Limb.RIGHT_ARM, true);
        steps.add(new Step("grab-guest-gore-off", 0, () -> {
            gore(false);
            DevAutoTest.waitUntil("the host to tear a leg", TIMEOUT, () -> timing(other(mc), GrabClient.Timing::sinceTear) >= 0);
        }));
        tearShots(steps, mc, "guest", "leg", () -> other(mc), Limb.LEFT_LEG, false);
        steps.add(new Step("grab-guest-wait-release", 0, () -> {
            DevCamera.lookAt(SIDE, SIDE_AT);
            DevAutoTest.waitUntil("the host to let go", TIMEOUT, () -> !GrabClient.isHeld(mc.player) && !mc.player.isPassenger());
        }));
        released(steps, mc, "guest", () -> mc.player);
        // The head is filmed from the guest's own view: the victim's camera takes it over.
        steps.add(new Step("grab-guest-gore-on", 0, () -> {
            gore(true);
            firstPerson(mc);
            DevAutoTest.waitUntil("the host to hold the guest again", TIMEOUT, () -> GrabClient.isHeld(mc.player));
        }));
        DecapitationSteps.grab(steps, mc, "guest", "head", () -> other(mc), false);
        steps.add(new Step("grab-guest-wait-held-respawned", 0, () -> DevAutoTest.waitUntil("the host to hold the respawned guest", TIMEOUT,
                () -> GrabClient.isHeld(mc.player))));
        DecapitationSteps.grab(steps, mc, "guest", "head-again", () -> other(mc), false);
        report(steps, mc, "guest");
        return steps;
    }

    /** The grab: the arms reaching out, then the guest held up (both views), its place checked. */
    private static void grabShots(List<Step> steps, Minecraft mc, String side, Supplier<Player> grabber) {
        at(steps, "grab-" + side + "-reach", grabber, GrabClient.Timing::sinceGrab, 2.0F, () -> DevAutoTest.shot(mc, "grab-" + side + "-reach"));
        at(steps, "grab-" + side + "-held", grabber, GrabClient.Timing::sinceGrab, 30.0F, () -> {
            checkHeldPlace(mc, grabber.get());
            DevAutoTest.shot(mc, "grab-" + side + "-held");
            DevCamera.lookAt(FRONT, FRONT_AT);
        });
        steps.add(new Step("grab-" + side + "-held-front", 0, () -> {
            DevAutoTest.shot(mc, "grab-" + side + "-held-front");
            firstPerson(mc);
        }));
        steps.add(new Step("grab-" + side + "-held-first-person", 0, () -> {
            DevAutoTest.shot(mc, "grab-" + side + "-held-first-person");
            if (side.equals("guest")) lookDown(mc, 80.0F);
            else filmFromSide(mc);
        }));
        if (side.equals("guest")) {
            // Held, the victim sees their own body hanging under their eyes.
            steps.add(new Step("grab-guest-held-down", 2, () -> {}));
            steps.add(new Step("grab-guest-held-down-shot", 0, () -> {
                expectBodyDrawn(true, "looking down while held");
                DevAutoTest.shot(mc, "grab-guest-held-down");
                lookDown(mc, 0.0F);
                filmFromSide(mc);
            }));
        }
    }

    /** The local player looks {@code pitch} degrees down, facing as they do. */
    static void lookDown(Minecraft mc, float pitch) {
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
    }

    static void expectBodyDrawn(boolean drawn, String when) {
        DevAutoTest.log("first-person body drawn " + when + ": " + BodyView.isDrawn());
        if (BodyView.isDrawn() != drawn) DevAutoTest.fail("the first-person body is " + (drawn ? "not " : "") + "drawn " + when);
    }

    /** Shows {@code limb} hovered on the open wheel, filmed from the front. */
    static void hover(Minecraft mc, Limb limb) {
        if (!(DevGame.screen(mc) instanceof LimbWheelScreen wheel)) {
            DevAutoTest.fail("the use button did not open the limb wheel");
            return;
        }
        wheel.wheel().forceHover(limb);
        filmFromFront();
    }

    /** Over the grabber's shoulder (third person, the next step's shot). */
    static void filmFromFront() {
        DevCamera.lookAt(FRONT, FRONT_AT);
    }

    /** Both players where the grab begins: the guest in front of the host, facing them. */
    private static void place(Minecraft mc) {
        DevGame.command(mc, String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f 0 0", X, Y, Z));
        DevGame.command(mc, String.format(Locale.ROOT, "tp %s %.1f %.1f %.2f 180 0", GUEST, X, Y, Z + 1.15));
    }

    /** The player's own view, at their usual field of view (the next step's shot). */
    static void firstPerson(Minecraft mc) {
        DevCamera.lookAt(null, Vec3.ZERO);
        mc.options.fov().set(fov);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    /**
     * One tear, filmed at the same moments of the grab's clock on each side: the hand reaching, the
     * wind-up, the tension (both views), the snap and after; checks when it snapped and the limb thrown.
     */
    private static void tearShots(List<Step> steps, Minecraft mc, String side, String what, Supplier<Player> grabber, Limb limb, boolean frontAfter) {
        String name = "grab-" + side + "-" + what;
        steps.add(new Step(name + "-start", 0, () -> DevAutoTest.waitUntil("the " + what + " tear to start", 60,
                () -> timing(grabber.get(), GrabClient.Timing::sinceTear) >= 0)));
        at(steps, name + "-reach", grabber, GrabClient.Timing::sinceTear, 3.0F, () -> DevAutoTest.shot(mc, name + "-reach"));
        at(steps, name + "-windup", grabber, GrabClient.Timing::sinceTear, 7.0F, () -> DevAutoTest.shot(mc, name + "-windup"));
        at(steps, name + "-tension", grabber, GrabClient.Timing::sinceTear, 14.0F, () -> {
            DevAutoTest.shot(mc, name + "-tension");
            DevCamera.lookAt(FRONT, FRONT_AT);
        });
        steps.add(new Step(name + "-tension-front", 0, () -> {
            DevAutoTest.shot(mc, name + "-tension-front");
            firstPerson(mc);
        }));
        steps.add(new Step(name + "-tension-first-person", 0, () -> {
            DevAutoTest.shot(mc, name + "-tension-first-person");
            filmFromSide(mc);
        }));
        at(steps, name + "-snap", grabber, GrabClient.Timing::sinceSnap, 2.0F, () -> {
            DevAutoTest.shot(mc, name + "-snap");
            checkSnap(mc, grabber.get(), limb);
            if (frontAfter) DevCamera.lookAt(FRONT, FRONT_AT);
        });
        at(steps, name + "-after", grabber, GrabClient.Timing::sinceSnap, 16.0F, () -> {
            DevAutoTest.shot(mc, name + "-after");
            DevCamera.lookAt(SIDE, SIDE_AT);
        });
    }

    /** Let go: the guest put down where they were held, free. */
    private static void released(List<Step> steps, Minecraft mc, String side, Supplier<Player> guest) {
        steps.add(new Step("grab-" + side + "-released", 12, () -> checkLetDown(mc, guest.get())));
        steps.add(new Step("grab-" + side + "-released-shot", 0, () -> DevAutoTest.shot(mc, "grab-" + side + "-released")));
    }

    /** {@code held}, just let go, is down and free, not inside a block. */
    static void checkLetDown(Minecraft mc, @Nullable Player held) {
        if (held == null) {
            DevAutoTest.fail("the guest is gone after being let go");
            return;
        }
        DevAutoTest.log(format("let go: the guest at %s, riding %s", held.position(), held.getVehicle()));
        if (held.isPassenger()) DevAutoTest.fail("the guest still rides the host after being let go");
        if (!mc.level.noCollision(held, held.getBoundingBox())) DevAutoTest.fail("the guest was let down inside a block");
    }

    /** The end of the test on this side: the frame checks' report, the view as it was. */
    private static void report(List<Step> steps, Minecraft mc, String side) {
        // The guest, whole again, beside the two bodies they left.
        steps.add(new Step("grab-" + side + "-corpses", 5, () -> filmFromSide(mc)));
        steps.add(new Step("grab-" + side + "-corpses-shot", 0, () -> {
            DevAutoTest.shot(mc, "grab-" + side + "-corpses");
            DevAutoTest.log("the guest's bodies lie at " + Corpses.places());
            if (Corpses.count() != 2) DevAutoTest.fail(Corpses.count() + " bodies of the guest on the ground, not 2");
        }));
        steps.add(new Step("grab-" + side + "-report", 0, () -> {
            frameCheck.report();
            PoseReadout.recordFrames(false);
            DecapitationSteps.reportSpines();
            DevAutoTest.watch(() -> {});
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
    }

    /** Third person, filmed from the side, zoomed in, every drawn frame checked from now on. */
    private static void film(Minecraft mc) {
        fov = mc.options.fov().get();
        DevGame.hideHud(mc, true);
        filmFromSide(mc);
        frameCheck = new PoseFrameCheck("grab", true, MAX_HAND_MISS);
        PoseReadout.recordFrames(true);
        DecapitationSteps.checkSpines();
        DevAutoTest.watch(() -> {
            frameCheck.check(DevAutoTest.stepName());
            DecapitationSteps.checkSpineFrames();
        });
    }

    /** Back to the side camera, zoomed in. */
    static void filmFromSide(Minecraft mc) {
        mc.options.fov().set(ZOOMED_FOV);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        DevCamera.lookAt(SIDE, SIDE_AT);
    }

    /** A step that waits until {@code clock} of the grab reaches {@code ticks}, then one that does {@code action}. */
    static void at(List<Step> steps, String name, Supplier<Player> grabber, Function<GrabClient.Timing, Float> clock, float ticks, Runnable action) {
        steps.add(new Step(name + "-wait", 0, () -> DevAutoTest.waitUntil(name, 200, () -> timing(grabber.get(), clock) >= ticks)));
        steps.add(new Step(name, 0, action));
    }

    static float timing(@Nullable Player grabber, Function<GrabClient.Timing, Float> clock) {
        GrabClient.Timing timing = grabber == null ? null : GrabClient.timing(grabber);
        if (timing == null) return Float.NEGATIVE_INFINITY;
        float value = clock.apply(timing);
        return Float.isNaN(value) ? Float.NEGATIVE_INFINITY : value;
    }

    /** The host chooses {@code limb} on the open wheel. */
    static void choose(Minecraft mc, Limb limb) {
        if (DevGame.screen(mc) instanceof LimbWheelScreen wheel) {
            wheel.confirm(limb);
        } else {
            DevAutoTest.fail("the limb wheel is not open to choose " + limb.id());
        }
        DevCamera.lookAt(SIDE, SIDE_AT);
    }

    /** The guest rides the host, placed where a held player goes. */
    private static void checkHeldPlace(Minecraft mc, @Nullable Player grabber) {
        Player held = grabber == mc.player ? other(mc) : mc.player;
        if (grabber == null || held == null) {
            DevAutoTest.fail("a player of the grab is missing");
            return;
        }
        Vec3 expected = GrabGeometry.heldFeet(grabber.position(), grabber.getYRot(), grabber.getScale(), held);
        double off = held.position().distanceTo(expected);
        DevAutoTest.log(format("held: the guest at %s, %.4f blocks from where it should hang, riding the host: %s", held.position(), off,
                held.getVehicle() == grabber));
        if (held.getVehicle() != grabber) DevAutoTest.fail("the guest does not ride the host while held");
        if (off > 0.02) DevAutoTest.fail(format("the guest hangs %.3f blocks off its place", off));
    }

    /** The snap came when it should, the limb is gone and flies off the pull's way. */
    private static void checkSnap(Minecraft mc, @Nullable Player grabber, Limb limb) {
        Player held = grabber == mc.player ? other(mc) : mc.player;
        GrabClient.Timing timing = grabber == null ? null : GrabClient.timing(grabber);
        if (held == null || timing == null) {
            DevAutoTest.fail("the grab ended before its snap");
            return;
        }
        DevAutoTest.log(format("snap of the %s %.0f ticks into the tear (the server's: %d)", limb.id(), timing.snapAfter(), GrabTuning.snapTick(limb)));
        if (Math.abs(timing.snapAfter() - GrabTuning.snapTick(limb)) > 2) DevAutoTest.fail("the limb did not go at the snap");
        if (LimbPresence.isPresent(held, limb)) DevAutoTest.fail("the " + limb.id() + " is still there after the snap");
        Vec3 pull = GrabGeometry.toWorldDirection(new BodyFrame(held.position(), GrabGeometry.heldYaw(grabber.getYRot()), 1.0F),
                GrabGeometry.pullDirection(limb)).normalize();
        SeveredLimb thrown = null;
        for (SeveredLimb severed : mc.level.getEntitiesOfClass(SeveredLimb.class, held.getBoundingBox().inflate(3.0))) {
            if (severed.limb() == limb) thrown = severed;
        }
        if (thrown == null) {
            DevAutoTest.fail("no torn-off " + limb.id() + " near the guest");
            return;
        }
        Vec3 away = thrown.position().subtract(held.position());
        double along = new Vec3(away.x, 0, away.z).dot(new Vec3(pull.x, 0, pull.z));
        DevAutoTest.log(format("the torn-off %s is %.2f blocks along the pull, moving %s", limb.id(), along, thrown.motion()));
        if (along <= 0) DevAutoTest.fail("the torn-off " + limb.id() + " did not go the pull's way");
    }

    private static void gore(boolean on) {
        Path file = DismemberSteps.clientSettingsFile();
        if (!on) {
            clientSettings = DismemberSteps.read(file);
            DismemberSteps.write(file, clientSettings.replace("gore=true", "gore=false"));
        } else if (!clientSettings.isEmpty()) {
            DismemberSteps.write(file, clientSettings);
        }
        DevAutoTest.log("gore " + (on ? "on" : "off") + " (now " + ClientConfig.gore() + ", read again within a second)");
    }

    /** The other player of the two, if this client sees them. */
    @Nullable
    static Player other(Minecraft mc) {
        for (Player player : mc.level.players()) if (player != mc.player) return player;
        return null;
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }
}
