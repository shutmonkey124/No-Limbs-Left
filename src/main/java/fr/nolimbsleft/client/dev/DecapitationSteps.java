package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.camera.VictimCamera;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestMannequin;
*///?} else {
import fr.nolimbsleft.client.dev.mc1.TestMannequin;
//?}
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.Decapitations;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Tearing the head off, up close. On one client (the full test): the torn neck on a mannequin's torso
 * (its head taken away on this client only, as the server would say), from the front, the back and from
 * above, into the hole the spine left; the local player's head torn off by the command (third person:
 * the head flies up, the spine whipping out of the body after it), then lying on the ground with its
 * spine, up close from both sides; the same with gore off (no blood, the same shapes). Over LAN, in the
 * grab test ({@link GrabSteps}): the host grabs the guest by the head with the wheel, pulls it off, the
 * spine coming out of the body vertebra by vertebra, holds it up and throws it; both sides film the same
 * moments and check the snap, the spine coming out and the head thrown. Every frame of every head and
 * spine is checked ({@link SpineFrameCheck}). Screenshots {@code decap-*} and {@code grab-*-head-*}.
 */
final class DecapitationSteps {

    private static final double X = 150.5;
    private static final double Y = -60.0;
    private static final double Z = 40.5;
    private static final double MANNEQUIN_Z = Z + 1.9;
    private static final double MANNEQUIN_LIFT = 0.6;
    private static final String MANNEQUIN_TAG = "nolimbsleft_decap";
    private static final int ZOOMED_FOV = 30;
    private static final int ROUND_TRIP = 5;

    private static final int SPINE_FALL_TICKS = 20;
    private static final int SPINE_STILL_TICKS = 40;
    private static final double SPINE_STILL_TRAVEL = 0.1;
    private static final double SPINE_STILL_MOTION = 0.001;

    private static long headStart;
    private static final Set<Integer> EARLIER_HEADS = new HashSet<>();
    @Nullable
    private static Player deadPlayer;

    private static SpineFrameCheck spineCheck = new SpineFrameCheck();
    private static boolean measuringSpine;
    private static double spineTravel;

    /** Every head and spine drawn from now on is checked, until {@link #reportSpines}. */
    static void checkSpines() {
        spineCheck = new SpineFrameCheck();
        Decapitations.recordFrames(true);
    }

    /** Checks the frames drawn since the last call. */
    static void checkSpineFrames() {
        spineCheck.check(DevAutoTest.stepName());
        Minecraft mc = Minecraft.getInstance();
        if (measuringSpine && mc.player != null) spineTravel += Math.max(0.0, Decapitations.spineMotion(mc.player.getUUID()));
    }

    /**
     * Once the head lies still, its spine has {@link #SPINE_FALL_TICKS} to come down on the ground, then
     * moves, all told over {@link #SPINE_STILL_TICKS}, no more than {@link #SPINE_STILL_TRAVEL}, and hardly
     * at all at the end ({@link #SPINE_STILL_MOTION}): a spine that keeps creeping round would go on.
     */
    private static List<Step> spineSettles(Minecraft mc, String name) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(name, SPINE_FALL_TICKS, () -> DevAutoTest.waitUntil("the head at rest", 120,
                () -> head(mc, mc.player) != null && head(mc, mc.player).isResting())));
        steps.add(new Step(name + "-measure", SPINE_STILL_TICKS, () -> {
            spineTravel = 0.0;
            measuringSpine = true;
        }));
        steps.add(new Step(name + "-still", 0, () -> {
            measuringSpine = false;
            double motion = Decapitations.spineMotion(mc.player.getUUID());
            DevAutoTest.log(format("%s: the spine moved %.4f blocks in %d ticks at rest, %.5f in the last", name, spineTravel, SPINE_STILL_TICKS, motion));
            if (spineTravel > SPINE_STILL_TRAVEL || motion > SPINE_STILL_MOTION) {
                DevAutoTest.fail(format("the spine keeps moving at rest (%.4f blocks in %d ticks, %.5f in the last)", spineTravel, SPINE_STILL_TICKS, motion));
            }
        }));
        return steps;
    }

    static void reportSpines() {
        spineCheck.report();
        Decapitations.recordFrames(false);
    }
    private static int fov;
    private static String clientSettings = "";
    private static String serverSettings = "";
    private static int drops;

    private DecapitationSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("decap", 20, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            fov = mc.options.fov().get();
            mc.options.fov().set(ZOOMED_FOV);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, true);
            // The player lives on headless to be filmed; the death comes at the end ("decap-kills").
            serverSettings = DismemberSteps.read(DismemberSteps.serverSettingsFile());
            DismemberSteps.write(DismemberSteps.serverSettingsFile(), withSetting(serverSettings, "decapitation_kills", "false"));
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            TestMannequin.summon(mc, X, Y + MANNEQUIN_LIFT, MANNEQUIN_Z, MANNEQUIN_TAG);
            checkSpines();
            DevAutoTest.watch(DecapitationSteps::checkSpineFrames);
            view(mc, 0, 3.8, 1.0);
        }));
        steps.add(new Step("decap-neck", 10, () -> {
            LivingEntity mannequin = mannequin(mc);
            if (mannequin == null) {
                DevAutoTest.fail("no mannequin to take the head off");
                return;
            }
            LimbPresence.set(mannequin.getUUID(), EnumSet.of(Limb.HEAD));
        }));
        steps.addAll(neckShots(mc, "decap-neck"));

        // The local player's head, off by the command: the head flies, the spine whips out after it.
        steps.add(new Step("decap-player", ROUND_TRIP, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.fov().set(55);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 10", X - 6.0, Y, Z));
            DevGame.command(mc, "limb @s head remove");
            DevAutoTest.waitUntil("the head torn off", 40, () -> !LimbPresence.isPresent(mc.player, Limb.HEAD));
        }));
        steps.add(new Step("decap-player-burst", 2, () -> DevAutoTest.shot(mc, "decap-player-burst")));
        steps.add(new Step("decap-player-flying", 0, () -> {
            DevAutoTest.shot(mc, "decap-player-flying");
            if (head(mc, mc.player) == null) DevAutoTest.fail("no head thrown off the player");
            if (!Decapitations.isFollowed(mc.player.getUUID())) DevAutoTest.fail("no spine hanging from the thrown head");
            if (!LimbPresence.isPresent(mc.player, Limb.RIGHT_ARM)) DevAutoTest.fail("the head command took an arm too");
            DevAutoTest.waitUntil("the head at rest", 120, () -> head(mc, mc.player) != null && head(mc, mc.player).isResting());
        }));
        steps.add(new Step("decap-player-rest", 30, () -> DevAutoTest.shot(mc, "decap-player-headless")));
        steps.add(new Step("decap-head", 5, () -> lookAtHead(mc, 45)));
        steps.add(new Step("decap-head-shot", 2, () -> DevAutoTest.shot(mc, "decap-head")));
        steps.add(new Step("decap-head-other-side", 5, () -> lookAtHead(mc, 225)));
        steps.add(new Step("decap-head-other-side-shot", 0, () -> DevAutoTest.shot(mc, "decap-head-other-side")));
        // Left alone on the ground, the spine settles and lies still; again once the block under the head is gone.
        steps.addAll(spineSettles(mc, "decap-spine-landed"));
        steps.add(new Step("decap-spine-drop", 0, () -> {
            SeveredLimb head = head(mc, mc.player);
            if (head == null) {
                DevAutoTest.fail("no head on the ground to drop");
                return;
            }
            int x = (int) Math.floor(head.getX());
            int y = (int) Math.floor(head.getY()) - 1;
            int z = (int) Math.floor(head.getZ());
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:air", x - 1, y, z - 1, x + 1, y, z + 1));
            DevAutoTest.waitUntil("the head falling", 20, () -> head(mc, mc.player) != null && !head(mc, mc.player).isResting());
        }));
        steps.addAll(spineSettles(mc, "decap-spine-dropped"));

        // Gore off: the same tear, the same shapes, no blood.
        steps.add(new Step("decap-gore-off", 30, () -> {
            DevGame.command(mc, "limb @s head restore");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            clientSettings = DismemberSteps.read(DismemberSteps.clientSettingsFile());
            DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings.replace("gore=true", "gore=false"));
        }));
        steps.add(new Step("decap-gore-off-tear", ROUND_TRIP, () -> {
            if (!LimbPresence.isPresent(mc.player, Limb.HEAD)) DevAutoTest.fail("the head did not come back");
            Blood.clear();
            drops = Blood.drops().size();
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 10", X - 6.0, Y, Z + 4.0));
            DevGame.command(mc, "limb @s head remove");
            DevAutoTest.waitUntil("the head at rest, gore off", 140, () -> head(mc, mc.player) != null && head(mc, mc.player).isResting());
        }));
        steps.add(new Step("decap-gore-off-head", 25, () -> {
            if (Blood.drops().size() > drops) DevAutoTest.fail("blood with gore off");
            lookAtHead(mc, 45);
        }));
        steps.add(new Step("decap-gore-off-head-shot", 0, () -> {
            DevAutoTest.shot(mc, "decap-gore-off-head");
            mc.options.fov().set(ZOOMED_FOV);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            view(mc, 0, 3.8, 1.0);
        }));
        steps.add(new Step("decap-gore-off-neck", 3, () -> {}));
        steps.add(new Step("decap-gore-off-neck-shot", 0, () -> DevAutoTest.shot(mc, "decap-gore-off-neck")));
        steps.add(new Step("decap-gore-on", 30, () -> DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings)));

        steps.add(new Step("decap-end", ROUND_TRIP, () -> {
            reportSpines();
            DevAutoTest.watch(() -> {});
            DevGame.command(mc, "limb @s head restore");
            TestMannequin.remove(mc, MANNEQUIN_TAG);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            mc.options.fov().set(fov);
            DevGame.hideHud(mc, false);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DismemberSteps.write(DismemberSteps.serverSettingsFile(), serverSettings);
        }));

        // Without a grabber, losing the head kills at once; respawning gives it back.
        steps.add(new Step("decap-kills", 30, () -> DevGame.gameRule(mc, "doImmediateRespawn", true)));
        steps.add(new Step("decap-kills-tear", 40, () -> {
            if (!serverSettings.contains("decapitation_kills=true")) DevAutoTest.fail("no decapitation_kills=true in the server settings");
            deadPlayer = mc.player;
            DevGame.command(mc, "limb @s head remove");
        }));
        steps.add(new Step("decap-kills-respawned", 0, () -> {
            if (mc.player == deadPlayer) DevAutoTest.fail("the player lived on after losing their head");
            if (!LimbPresence.isPresent(mc.player, Limb.HEAD)) DevAutoTest.fail("no head after respawning");
            deadPlayer = null;
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /** {@code settings} with {@code key} set to {@code value}, added at the end if missing. */
    private static String withSetting(String settings, String key, String value) {
        String replaced = settings.replaceAll("(?m)^" + key + "=.*$", key + "=" + value);
        return replaced.equals(settings) && !settings.contains(key + "=" + value) ? settings + "\n" + key + "=" + value + "\n" : replaced;
    }

    /**
     * The mannequin's torn neck: the whole body from the front and the back, then close, from above, into
     * the hole (a camera of the test's own, the player standing aside: the player's eyes cannot be there).
     */
    private static List<Step> neckShots(Minecraft mc, String name) {
        List<Step> steps = new ArrayList<>();
        Vec3 neck = new Vec3(X, Y + MANNEQUIN_LIFT + 1.45, MANNEQUIN_Z);
        for (String view : new String[] {"front", "back", "above", "above-back"}) {
            steps.add(new Step(name + "-" + view, 3, () -> {
                switch (view) {
                    case "back" -> view(mc, 180, 3.8, 1.0);
                    case "above", "above-back" -> {
                        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                        DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 0", X - 4.0, Y, MANNEQUIN_Z));
                        double back = view.equals("above") ? -0.45 : 0.45;
                        DevCamera.lookAt(neck.add(0.0, 0.7, back), neck);
                    }
                    default -> view(mc, 0, 3.8, 1.0);
                }
            }));
            steps.add(new Step(name + "-" + view + "-shot", 0, () -> {
                DevAutoTest.shot(mc, name + "-" + view);
                DevCamera.lookAt(null, Vec3.ZERO);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }));
        }
        return steps;
    }

    // --- Over LAN, in the grab test ---

    /**
     * The head torn off the held guest, filmed on either side at the same moments of the grab's clock: the
     * host from the test's cameras, the guest from their own view, which the victim's camera takes over
     * ({@link VictimCamera}). The guest lives to the end of the scene, is let down and dies then, sees the
     * death screen from that camera, respawns and gets their own view back.
     */
    static void grab(List<Step> steps, Minecraft mc, String side, String round, Supplier<Player> grabber, boolean host) {
        String name = "grab-" + side + "-" + round;
        if (host) {
            steps.add(new Step(name + "-wheel", 3, () -> DevAutoTest.press(mc.options.keyUse)));
            steps.add(new Step(name + "-wheel-hover", 2, () -> GrabSteps.hover(mc, Limb.HEAD)));
            steps.add(new Step(name + "-wheel-shot", 0, () -> DevAutoTest.shot(mc, name + "-wheel")));
            steps.add(new Step(name + "-choose", 0, () -> GrabSteps.choose(mc, Limb.HEAD)));
        }
        steps.add(new Step(name + "-start", 0, () -> DevAutoTest.waitUntil("the head tear to start", host ? 60 : 20 * 180,
                () -> GrabSteps.timing(grabber.get(), GrabClient.Timing::sinceTear) >= 0 && tearing(grabber.get()) == Limb.HEAD)));
        steps.add(new Step(name + "-started", 0, () -> {
            headStart = mc.level.getGameTime();
            // The heads of earlier rounds still lying about are not this one.
            EARLIER_HEADS.clear();
            for (Entity entity : mc.level.entitiesForRendering()) if (entity instanceof SeveredLimb severed && severed.limb().isHead()) EARLIER_HEADS.add(entity.getId());
        }));
        GrabSteps.at(steps, name + "-reach", grabber, GrabClient.Timing::sinceTear, 3.0F, () -> {
            DevAutoTest.shot(mc, name + "-reach");
            if (!host) checkVictimCamera(mc, "as the head tear starts");
        });
        GrabSteps.at(steps, name + "-windup", grabber, GrabClient.Timing::sinceTear, 7.0F, () -> DevAutoTest.shot(mc, name + "-windup"));
        GrabSteps.at(steps, name + "-tension", grabber, GrabClient.Timing::sinceTear, GrabTuning.HEAD_SNAP_TICK - 5.0F, () -> {
            DevAutoTest.shot(mc, name + "-tension");
            if (host) GrabSteps.filmFromFront();
            else checkCameraAway(mc);
        });
        if (host) steps.add(new Step(name + "-tension-front", 0, () -> DevAutoTest.shot(mc, name + "-tension-front")));
        GrabSteps.at(steps, name + "-snap", grabber, GrabClient.Timing::sinceSnap, 1.0F, () -> {
            DevAutoTest.shot(mc, name + "-snap");
            checkSnap(mc, grabber.get());
        });
        GrabSteps.at(steps, name + "-spine", grabber, GrabClient.Timing::sinceSnap, 6.0F, () -> {
            DevAutoTest.shot(mc, name + "-spine");
            checkSpineComingOut(mc, grabber.get(), 1, LimbTuning.SPINE_VERTEBRAE - 1);
            if (host) GrabSteps.filmFromSide(mc);
        });
        if (host) steps.add(new Step(name + "-spine-side", 0, () -> DevAutoTest.shot(mc, name + "-spine-side")));
        GrabSteps.at(steps, name + "-out", grabber, GrabClient.Timing::sinceSnap, GrabTuning.SPINE_PULL_TICKS + 1.0F, () -> {
            DevAutoTest.shot(mc, name + "-out");
            checkSpineComingOut(mc, grabber.get(), LimbTuning.SPINE_VERTEBRAE, LimbTuning.SPINE_VERTEBRAE);
            if (host) GrabSteps.firstPerson(mc);
        });
        if (host) {
            steps.add(new Step(name + "-out-first-person", 0, () -> {
                DevAutoTest.shot(mc, name + "-out-first-person");
                GrabSteps.filmFromSide(mc);
                GrabSteps.filmFromFront();
            }));
            steps.add(new Step(name + "-out-front", 0, () -> DevAutoTest.shot(mc, name + "-out-front")));
        }
        float thrown = GrabTuning.HEAD_THROW_TICK - GrabTuning.HEAD_SNAP_TICK;
        GrabSteps.at(steps, name + "-thrown", grabber, GrabClient.Timing::sinceSnap, thrown + 4.0F, () -> {
            DevAutoTest.shot(mc, name + "-thrown");
            checkThrown(mc, grabber.get());
            if (host) GrabSteps.filmFromSide(mc);
            else if (!mc.player.isAlive()) DevAutoTest.fail("the guest died before the end of the head scene");
        });
        if (host) {
            hostSeesDeath(steps, mc, name);
        } else {
            guestDies(steps, mc, name);
        }
    }

    /** The host lets go of the guest at the end of the scene, the guest put down, dead; then back to life. */
    private static void hostSeesDeath(List<Step> steps, Minecraft mc, String name) {
        steps.add(new Step(name + "-let-go", 0, () -> DevAutoTest.waitUntil("the host to let go at the end of the scene", 40,
                () -> GrabClient.timing(mc.player) == null)));
        steps.add(new Step(name + "-let-go-check", 0, () -> {
            long after = mc.level.getGameTime() - headStart;
            DevAutoTest.log(format("let go %d ticks into the head tear (the scene: %d)", after, GrabTuning.HEAD_TOTAL_TICKS));
            if (after < GrabTuning.HEAD_TOTAL_TICKS - 2) DevAutoTest.fail("the host let go before the end of the head scene");
            GrabSteps.checkLetDown(mc, GrabSteps.other(mc));
            DevAutoTest.waitUntil("the guest to die", 10, () -> GrabSteps.other(mc) == null || GrabSteps.other(mc).isDeadOrDying());
        }));
        steps.add(new Step(name + "-landed", 30, () -> {}));
        steps.add(new Step(name + "-landed-shot", 0, () -> DevAutoTest.shot(mc, name + "-landed")));
        steps.add(new Step(name + "-guest-respawns", 0, () -> DevAutoTest.waitUntil("the guest to respawn", 400, () -> {
            Player guest = GrabSteps.other(mc);
            return guest != null && guest.isAlive() && LimbPresence.isPresent(guest, Limb.HEAD);
        })));
    }

    /**
     * The guest dies when the scene is over, not before; the death screen comes then, over the victim's
     * camera; respawning gives the player's own view back, head and all.
     */
    private static void guestDies(List<Step> steps, Minecraft mc, String name) {
        steps.add(new Step(name + "-death", 0, () -> DevAutoTest.waitUntil("the guest to die", 60, () -> mc.player.isDeadOrDying())));
        steps.add(new Step(name + "-dead", 10, () -> {
            long after = mc.level.getGameTime() - headStart;
            DevAutoTest.log(format("the guest died %d ticks into the head tear (the scene: %d)", after, GrabTuning.HEAD_TOTAL_TICKS));
            if (after < GrabTuning.HEAD_TOTAL_TICKS - 2) DevAutoTest.fail("the guest died before the end of the head scene");
            if (GrabClient.isHeld(mc.player)) DevAutoTest.fail("the guest is still held, dead");
        }));
        steps.add(new Step(name + "-death-screen", 20, () -> {
            if (!(DevGame.screen(mc) instanceof DeathScreen)) DevAutoTest.fail("no death screen after losing the head");
            checkVictimCamera(mc, "on the death screen");
            DevAutoTest.shot(mc, name + "-death");
        }));
        steps.add(new Step(name + "-respawn", 0, () -> {
            deadPlayer = mc.player;
            mc.player.respawn();
            DevAutoTest.waitUntil("the guest to respawn", 100, () -> mc.player != deadPlayer && mc.player.isAlive());
        }));
        steps.add(new Step(name + "-respawned", 10, () -> {
            deadPlayer = null;
            if (DevGame.screen(mc) instanceof DeathScreen) DevGame.closeScreen(mc);
        }));
        steps.add(new Step(name + "-respawned-shot", 0, () -> {
            if (VictimCamera.isActive()) DevAutoTest.fail("the victim's camera still on after respawning");
            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) DevAutoTest.fail("the view did not come back to first person after respawning");
            if (!LimbPresence.isPresent(mc.player, Limb.HEAD)) DevAutoTest.fail("no head after respawning");
            DevAutoTest.shot(mc, name + "-respawned");
            GrabSteps.lookDown(mc, 80.0F);
        }));
        steps.add(new Step(name + "-respawned-down", 3, () -> {}));
        steps.add(new Step(name + "-respawned-down-shot", 0, () -> {
            GrabSteps.expectBodyDrawn(true, "looking down after respawning");
            DevAutoTest.shot(mc, name + "-respawned-down");
            GrabSteps.lookDown(mc, 0.0F);
        }));
    }

    /** The victim's camera is on: detached from the eyes, which it does not let turn. */
    private static void checkVictimCamera(Minecraft mc, String when) {
        if (!VictimCamera.isActive()) DevAutoTest.fail("the victim's camera is not on " + when);
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) DevAutoTest.fail("the guest's view is not detached " + when);
    }

    /** Once out, the camera stands well away from the eyes, beside the pair, clear of the blocks. */
    private static void checkCameraAway(Minecraft mc) {
        Vec3 camera = DevGame.cameraPosition(mc);
        double distance = camera.distanceTo(mc.player.getEyePosition());
        DevAutoTest.log(format("the victim's camera at %s, %.2f blocks from the eyes", camera, distance));
        if (distance < 2.0) DevAutoTest.fail(format("the victim's camera only %.2f blocks from the eyes", distance));
        if (!mc.level.getBlockState(BlockPos.containing(camera)).getCollisionShape(mc.level, BlockPos.containing(camera)).isEmpty()) {
            DevAutoTest.fail("the victim's camera is inside a block");
        }
    }

    /** The snap of the head came when it should, and the head is gone from the body but in the hand. */
    private static void checkSnap(Minecraft mc, @Nullable Player grabber) {
        Player held = grabber == mc.player ? GrabSteps.other(mc) : mc.player;
        GrabClient.Timing timing = grabber == null ? null : GrabClient.timing(grabber);
        if (held == null || timing == null) {
            DevAutoTest.fail("the grab ended before the head's snap");
            return;
        }
        DevAutoTest.log(format("snap of the head %.0f ticks into the tear (the server's: %d)", timing.snapAfter(), GrabTuning.HEAD_SNAP_TICK));
        if (Math.abs(timing.snapAfter() - GrabTuning.HEAD_SNAP_TICK) > 2) DevAutoTest.fail("the head did not go at the snap");
        if (LimbPresence.isPresent(held, Limb.HEAD)) DevAutoTest.fail("the head is still on after the snap");
        if (head(mc, held) != null) DevAutoTest.fail("the head was thrown at the snap instead of staying in the hand");
        if (!Decapitations.isFollowed(held.getUUID())) DevAutoTest.fail("no spine following the torn-off head");
        checkHeadInHand(held, grabber);
    }

    /** The torn-off head is drawn in the grabber's hand, its spine with it (not taken for an earlier head lying about). */
    private static void checkHeadInHand(Player held, Player grabber) {
        Decapitations.DrawnHead drawn = null;
        for (Decapitations.DrawnHead head : Decapitations.drawn(1.0F)) {
            if (head.owner().equals(held.getUUID()) && (drawn == null || head.id() > drawn.id())) drawn = head;
        }
        if (drawn == null) {
            DevAutoTest.fail("the torn-off head is not drawn");
            return;
        }
        double distance = drawn.nodes()[0].distanceTo(grabber.getEyePosition());
        DevAutoTest.log(format("the torn-off head drawn %.2f blocks from the grabber's eyes, in the hand: %s", distance, drawn.grip() != null));
        if (drawn.grip() == null) DevAutoTest.fail("the torn-off head is not drawn in the grabber's hand");
        if (distance > 4.0) DevAutoTest.fail(format("the torn-off head is drawn %.2f blocks from the grabber", distance));
    }

    /** Between {@code least} and {@code most} vertebrae out of the body. */
    private static void checkSpineComingOut(Minecraft mc, @Nullable Player grabber, int least, int most) {
        Player held = grabber == mc.player ? GrabSteps.other(mc) : mc.player;
        int out = held == null ? -1 : Decapitations.vertebraeOut(held.getUUID());
        DevAutoTest.log(format("vertebrae out of the body: %d", out));
        if (out < least || out > most) DevAutoTest.fail(format("%d vertebrae out of the body, %d to %d expected", out, least, most));
    }

    /** The head was thrown, the spine with it, from near the grabber's hand. */
    private static void checkThrown(Minecraft mc, @Nullable Player grabber) {
        Player held = grabber == mc.player ? GrabSteps.other(mc) : mc.player;
        SeveredLimb head = held == null ? null : head(mc, held);
        if (head == null || grabber == null) {
            DevAutoTest.fail("no thrown head");
            return;
        }
        DevAutoTest.log(format("the thrown head %.2f blocks from the grabber, moving %s", head.distanceTo(grabber), head.motion()));
        if (head.distanceTo(grabber) > 6.0) DevAutoTest.fail("the head was thrown from far off the grabber");
        if (!Decapitations.isFollowed(held.getUUID())) DevAutoTest.fail("the thrown head has no spine");
    }

    @Nullable
    private static Limb tearing(@Nullable Player grabber) {
        GrabClient.Timing timing = grabber == null ? null : GrabClient.timing(grabber);
        return timing == null ? null : timing.tearing();
    }

    /** {@code owner}'s thrown head, if any (not one of an earlier round of the grab test). */
    @Nullable
    private static SeveredLimb head(Minecraft mc, Player owner) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb().isHead() && severed.owner().equals(owner.getUUID())
                    && !EARLIER_HEADS.contains(entity.getId())) {
                return severed;
            }
        }
        return null;
    }

    /** The player's own head on the ground, close, from {@code bearing}, first person. */
    private static void lookAtHead(Minecraft mc, float bearing) {
        SeveredLimb head = head(mc, mc.player);
        if (head == null) {
            DevAutoTest.fail("no head on the ground to look at");
            return;
        }
        DevAutoTest.log(format("head at rest at %.2f %.2f %.2f", head.getX(), head.getY(), head.getZ()));
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.fov().set(ZOOMED_FOV + 15);
        DismemberSteps.look(mc, head.position(), bearing, 1.6, 0.15);
    }

    private static LivingEntity mannequin(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && entity != mc.player && entity.distanceToSqr(X, Y + MANNEQUIN_LIFT, MANNEQUIN_Z) < 4) return living;
        }
        return null;
    }

    private static void view(Minecraft mc, float bearing, double distance, double height) {
        DismemberSteps.look(mc, new Vec3(X, Y, MANNEQUIN_Z), bearing + 180, distance, MANNEQUIN_LIFT + height);
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }
}
