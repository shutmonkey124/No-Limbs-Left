package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestMannequin;
*///?} else {
import fr.nolimbsleft.client.dev.mc1.TestMannequin;
//?}
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Tearing limbs off, up close (zoomed in): the stumps of a mannequin's four limbs from the front, the
 * side and the back (its limbs taken away on this client only, as the server would say); a tear on it
 * mid-burst, then bleeding, with splatters on the ground and on a wall; the local player's arm torn off
 * by the command (third person, mid-burst), the severed limb it throws (it must come to rest, then up
 * close); gore off through the settings file (no blood, still ragged), and back on; a limb that sinks
 * away when the server's time for it (set to a few seconds) is up. Screenshots {@code dismember-*}.
 */
final class DismemberSteps {

    private static final double X = 170.5;
    private static final double Y = -60.0;
    private static final double Z = 40.5;
    /** The mannequin stands this far in front of the player (south), facing them. */
    private static final double MANNEQUIN_Z = Z + 1.9;
    /** It floats this high, so that the stumps are seen from their side, not from above. */
    private static final double MANNEQUIN_LIFT = 0.6;
    private static final String MANNEQUIN_TAG = "nolimbsleft_gore";
    private static final int ZOOMED_FOV = 30;
    private static final int ROUND_TRIP = 5;

    private static int fov;
    private static String clientSettings;
    private static String serverSettings;
    private static int drops;

    private DismemberSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("dismember", 20, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            fov = mc.options.fov().get();
            mc.options.fov().set(ZOOMED_FOV);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (!ClientConfig.gore()) DevAutoTest.fail("gore is not on by default");
            DevGame.hideHud(mc, true);
            // Limbs torn off by the steps before (they lie there a minute) would be taken for this test's.
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            TestMannequin.summon(mc, X, Y + MANNEQUIN_LIFT, MANNEQUIN_Z, MANNEQUIN_TAG);
            view(mc, 0, 3.8, 1.0);
        }));
        steps.add(new Step("dismember-stumps", 10, () -> {
            LivingEntity mannequin = mannequin(mc);
            if (mannequin == null) {
                DevAutoTest.fail("no mannequin to tear limbs off");
                return;
            }
            LimbPresence.set(mannequin.getUUID(), Limb.limbs());
        }));
        steps.addAll(mannequinShots(mc, "dismember-stumps", false));

        // A tear on the mannequin: the burst, the bleeding, the splatters.
        steps.add(new Step("dismember-tear", 10, () -> {
            LivingEntity mannequin = mannequin(mc);
            LimbPresence.set(mannequin.getUUID(), EnumSet.noneOf(Limb.class));
            // A wall on the mannequin's right, for the blood to splash on.
            DevGame.command(mc, format("fill %d -60 %d %d -58 %d minecraft:smooth_stone", (int) X + 2, (int) Z + 1, (int) X + 2, (int) Z + 4));
            view(mc, 0, 3.8, 1.0);
        }));
        steps.add(new Step("dismember-tear-go", 3, () -> tear(mannequin(mc), Limb.RIGHT_ARM)));
        steps.add(new Step("dismember-tear-burst", 25, () -> {
            if (Blood.drops().isEmpty()) DevAutoTest.fail("no blood out of the torn arm");
            DevAutoTest.shot(mc, "dismember-tear-burst");
        }));
        steps.add(new Step("dismember-tear-bleeding", 50, () -> DevAutoTest.shot(mc, "dismember-tear-bleeding")));
        steps.add(new Step("dismember-tear-splatters", 0, () -> {
            int splatters = count(Blood.splatters());
            DevAutoTest.log("splatters after the tear: " + splatters);
            if (splatters == 0) DevAutoTest.fail("no blood landed anywhere");
            view(mc, 0, 2.6, 0.0);
        }));
        steps.add(new Step("dismember-tear-ground", 2, () -> {}));
        steps.add(new Step("dismember-tear-ground-shot", 0, () -> {
            DevAutoTest.shot(mc, "dismember-tear-ground");
        }));

        // The local player's arm, torn off by the server: the burst, then the limb on the ground.
        steps.add(new Step("dismember-player", ROUND_TRIP, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 10", X - 6.0, Y, Z));
            DevGame.command(mc, "limb @s right_arm remove");
            DevAutoTest.waitUntil("the right arm torn off", 40, () -> !LimbPresence.isPresent(mc.player, Limb.RIGHT_ARM));
        }));
        steps.add(new Step("dismember-player-burst", 1, () -> DevAutoTest.shot(mc, "dismember-player-burst")));
        steps.add(new Step("dismember-player-thrown", 0, () -> {
            SeveredLimb severed = severed(mc, Limb.RIGHT_ARM);
            if (severed == null) DevAutoTest.fail("no severed arm thrown off the player");
            DevAutoTest.waitUntil("the severed arm at rest", 120, () -> severed(mc, Limb.RIGHT_ARM) != null && severed(mc, Limb.RIGHT_ARM).isResting());
        }));
        steps.add(new Step("dismember-player-rest", 30, () -> DevAutoTest.shot(mc, "dismember-player-severed-far")));
        steps.add(new Step("dismember-severed", 5, () -> {
            SeveredLimb severed = severed(mc, Limb.RIGHT_ARM);
            if (severed == null) return;
            DevAutoTest.log(String.format(Locale.ROOT, "severed arm at rest at %.2f %.2f %.2f, %.2f blocks from the player",
                    severed.getX(), severed.getY(), severed.getZ(), severed.distanceTo(mc.player)));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            look(mc, severed.position(), 45, 1.4, 0.1);
        }));
        steps.add(new Step("dismember-severed-shot", 2, () -> DevAutoTest.shot(mc, "dismember-severed")));
        steps.add(new Step("dismember-severed-other-side", 5, () -> {
            SeveredLimb severed = severed(mc, Limb.RIGHT_ARM);
            if (severed != null) look(mc, severed.position(), 225, 1.4, 0.1);
        }));
        steps.add(new Step("dismember-severed-other-side-shot", 0, () -> DevAutoTest.shot(mc, "dismember-severed-other-side")));

        // Gore off, through the settings file: the same tear, ragged but bloodless.
        steps.add(new Step("dismember-gore-off", 30, () -> {
            clientSettings = read(clientSettingsFile());
            write(clientSettingsFile(), clientSettings.replace("gore=true", "gore=false"));
        }));
        steps.add(new Step("dismember-gore-off-check", 10, () -> {
            if (ClientConfig.gore()) DevAutoTest.fail("gore still on after the settings file turned it off");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            view(mc, 0, 3.8, 1.0);
            LimbPresence.set(mannequin(mc).getUUID(), EnumSet.noneOf(Limb.class));
            Blood.clear();
        }));
        steps.add(new Step("dismember-gore-off-tear", 3, () -> {
            drops = Blood.drops().size();
            tear(mannequin(mc), Limb.LEFT_ARM);
        }));
        steps.add(new Step("dismember-gore-off-burst", 10, () -> {
            if (Blood.drops().size() > drops) DevAutoTest.fail("blood with gore off");
            DevAutoTest.shot(mc, "dismember-gore-off-tear");
            LimbPresence.set(mannequin(mc).getUUID(), Limb.limbs());
        }));
        steps.addAll(mannequinShots(mc, "dismember-gore-off-stumps", true));
        steps.add(new Step("dismember-gore-off-severed", 5, () -> {
            SeveredLimb severed = severed(mc, Limb.RIGHT_ARM);
            if (severed != null) look(mc, severed.position(), 45, 1.4, 0.1);
        }));
        steps.add(new Step("dismember-gore-off-severed-shot", 0, () -> DevAutoTest.shot(mc, "dismember-gore-off-severed")));
        steps.add(new Step("dismember-gore-on", 30, () -> write(clientSettingsFile(), clientSettings)));
        steps.add(new Step("dismember-gore-on-check", 0, () -> {
            if (!ClientConfig.gore()) DevAutoTest.fail("gore still off after the settings file turned it back on");
        }));

        // A limb that sinks away when its time is up (the server's setting, a few seconds here).
        steps.add(new Step("dismember-despawn", ROUND_TRIP, () -> {
            serverSettings = read(serverSettingsFile());
            write(serverSettingsFile(), serverSettings.replace("severed_limb_seconds=60", "severed_limb_seconds=3"));
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 10", X - 6.0, Y, Z + 4.0));
        }));
        // The server reads its file again at most once a second.
        steps.add(new Step("dismember-despawn-tear", 25, () -> {}));
        steps.add(new Step("dismember-despawn-go", 48, () -> {
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "limb @s left_leg remove");
        }));
        steps.add(new Step("dismember-despawn-sinking", 30, () -> {
            if (severed(mc, Limb.LEFT_LEG) == null) DevAutoTest.fail("no severed leg");
            DevAutoTest.shot(mc, "dismember-despawn-sinking");
        }));
        steps.add(new Step("dismember-despawn-gone", 0, () -> {
            if (severed(mc, Limb.LEFT_LEG) != null) DevAutoTest.fail("the severed leg is still there after its time");
            write(serverSettingsFile(), serverSettings);
        }));

        steps.add(new Step("dismember-end", ROUND_TRIP, () -> {
            DevGame.command(mc, "limb @s all restore");
            TestMannequin.remove(mc, MANNEQUIN_TAG);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("fill %d -60 %d %d -58 %d minecraft:air", (int) X + 2, (int) Z + 1, (int) X + 2, (int) Z + 4));
            mc.options.fov().set(fov);
            DevGame.hideHud(mc, false);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /**
     * The mannequin's stumps, the player walking round it: the whole body from the front, its right, its
     * back and its left, then close up on an arm (from the front right) and the hips (from the front).
     */
    private static List<Step> mannequinShots(Minecraft mc, String name, boolean frontOnly) {
        List<Step> steps = new ArrayList<>();
        String[] views = frontOnly ? new String[] {"front", "arm", "hips"} : new String[] {"front", "right", "back", "left", "arm", "hips"};
        for (String view : views) {
            steps.add(new Step(name + "-" + view, 3, () -> {
                switch (view) {
                    case "right" -> view(mc, 90, 3.8, 1.0);
                    case "back" -> view(mc, 180, 3.8, 1.0);
                    case "left" -> view(mc, 270, 3.8, 1.0);
                    case "arm" -> look(mc, new Vec3(X + 0.35, Y + MANNEQUIN_LIFT, MANNEQUIN_Z), 240, 1.3, MANNEQUIN_LIFT + 1.3);
                    case "hips" -> view(mc, 25, 1.6, 0.6);
                    default -> view(mc, 0, 3.8, 1.0);
                }
            }));
            steps.add(new Step(name + "-" + view + "-shot", 0, () -> DevAutoTest.shot(mc, name + "-" + view)));
        }
        return steps;
    }

    /** Tears {@code limb} off {@code entity} on this client only, as when the server says so. */
    private static void tear(LivingEntity entity, Limb limb) {
        if (entity == null) {
            DevAutoTest.fail("nothing to tear " + limb.id() + " off");
            return;
        }
        Set<Limb> missing = EnumSet.of(limb);
        for (Limb other : Limb.values()) if (!LimbPresence.isPresent(entity, other)) missing.add(other);
        TearEffects.tear(entity, LimbPresence.set(entity.getUUID(), missing));
    }

    /** The mannequin: the one standing where it was summoned (its tag stays on the server). */
    private static LivingEntity mannequin(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && entity != mc.player && entity.distanceToSqr(X, Y + MANNEQUIN_LIFT, MANNEQUIN_Z) < 4) return living;
        }
        return null;
    }

    private static SeveredLimb severed(Minecraft mc, Limb limb) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb() == limb && severed.owner().equals(mc.player.getUUID())) return severed;
        }
        return null;
    }

    /**
     * Stands the player on the ground {@code distance} from the mannequin, {@code bearing} degrees round
     * from its front towards its right, looking at it {@code height} above its feet.
     */
    private static void view(Minecraft mc, float bearing, double distance, double height) {
        look(mc, new Vec3(X, Y, MANNEQUIN_Z), bearing + 180, distance, MANNEQUIN_LIFT + height);
    }

    /**
     * Stands the player on the ground {@code distance} from {@code target}, from {@code bearing} degrees
     * (0: south of it, 90: west, 180: north), looking at it {@code height} above it.
     */
    static void look(Minecraft mc, Vec3 target, float bearing, double distance, double height) {
        double angle = Math.toRadians(bearing);
        double x = target.x - Math.sin(angle) * distance;
        double z = target.z + Math.cos(angle) * distance;
        double rise = mc.player.getEyeHeight() - height;
        float yaw = (float) Math.toDegrees(Math.atan2(-(target.x - x), target.z - z));
        float pitch = (float) Math.toDegrees(Math.atan2(rise, distance));
        DevGame.command(mc, format("tp @s %.3f %.3f %.3f %.2f %.2f", x, Y, z, yaw, pitch));
    }

    private static int count(Iterable<?> items) {
        int count = 0;
        for (Object ignored : items) count++;
        return count;
    }

    static Path clientSettingsFile() {
        return NoLimbsLeft.configDirectory().resolve("nolimbsleft-client.properties");
    }

    static Path serverSettingsFile() {
        return NoLimbsLeft.configDirectory().resolve("nolimbsleft-server.properties");
    }

    static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void write(Path file, String content) {
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String format(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
