package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.TornMesh;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Wounds as close as they can be looked at, filmed by a free camera ({@link DevCamera}): the local
 * player's arm torn off next to a wall, tick by tick (its flight, its landing, the blood on the wall and
 * the pool), then every stump and every severed limb of a player, a zombie, a skeleton, an armour stand, a
 * piglin and an enderman, end on and from the side, by day, at night, and without gore. Screenshots
 * {@code wound-*}.
 */
final class WoundSteps {

    private static final double X = 330.5;
    private static final double Y = -60.0;
    private static final double Z = 120.5;
    private static final double SPACING = 4.0;
    private static final String TAG = "nolimbsleft_wound";
    private static final String MOBS = "@e[tag=" + TAG + "]";
    private static final String[] KINDS = {"zombie", "skeleton", "armor_stand", "piglin", "enderman"};
    private static final int CLOSE_FOV = 30;
    /** The flight and the landing are filmed every tick at first, for this many. */
    private static final int FLIGHT_SHOTS = 24;

    /** Between where a piece turns simpler and where it is whole again ({@code GoreTuning.COARSE_FROM}, blocks). */
    private static final double SWAPPED_AT = 11.9;

    private static int fov;
    private static String clientSettings;

    private WoundSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("wound", 40, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            fov = mc.options.fov().get();
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 0", X, Y, Z));
        }));
        steps.add(new Step("wound-stage", 40, () -> {
            int x = (int) X;
            int z = (int) Z;
            DevGame.command(mc, format("fill %d -61 %d %d -61 %d minecraft:smooth_stone", x - 4, z - 5, x + 26, z + 6));
            DevGame.command(mc, format("fill %d -60 %d %d -58 %d minecraft:light_gray_concrete", x - 2, z - 3, x - 2, z + 4));
            // The undead would burn in the sun.
            DevGame.command(mc, format("fill %d -55 %d %d -55 %d minecraft:smooth_stone", x + 3, z - 3, x + 26, z + 3));
        }));
        steps.add(new Step("wound-summon", 40, () -> {
            for (int i = 0; i < KINDS.length; i++) {
                String extra = switch (KINDS[i]) {
                    // Of this id, whose left leg comes out of its joint rather than breaks.
                    case "zombie" -> ",IsBaby:0b,UUID:[I;0,0,0,72]";
                    case "piglin" -> ",IsBaby:0b,IsImmuneToZombification:1b";
                    case "armor_stand" -> ",ShowArms:1b";
                    default -> "";
                };
                DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[0f,0f],Tags:[\"%s\"]%s}",
                        KINDS[i], mobX(i), Y, Z, TAG, extra));
            }
        }));

        // The arm torn off next to a wall.
        steps.add(new Step("wound-flight", 5, () -> {
            for (int i = 0; i < KINDS.length; i++) if (mob(mc, i) == null) DevAutoTest.fail("no " + KINDS[i] + " summoned");
            Blood.clear();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.fov().set(50);
            DevCamera.lookAt(new Vec3(X + 1.2, Y + 1.9, Z + 3.4), new Vec3(X - 0.7, Y + 0.7, Z));
        }));
        steps.add(new Step("wound-flight-tear", 0, () -> {
            DevGame.command(mc, "limb @s right_arm remove");
            DevAutoTest.waitUntil("the arm torn off", 40, () -> !LimbPresence.isPresent(mc.player, Limb.RIGHT_ARM));
        }));
        for (int i = 0; i < FLIGHT_SHOTS; i++) {
            String name = format("wound-flight-%02d", i);
            steps.add(new Step(name, 0, () -> DevAutoTest.shot(mc, name)));
        }
        for (int seconds : new int[] {2, 4, 8, 15}) {
            String name = format("wound-after-%02ds", seconds);
            int wait = seconds == 2 ? 16 : seconds == 4 ? 40 : seconds == 8 ? 80 : 140;
            steps.add(new Step(name + "-wait", wait, () -> {}));
            steps.add(new Step(name, 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("wound-wall", 3, () -> DevCamera.lookAt(new Vec3(X - 0.2, Y + 1.0, Z + 1.6), new Vec3(X - 1.5, Y + 0.6, Z))));
        steps.add(new Step("wound-wall-shot", 0, () -> DevAutoTest.shot(mc, "wound-wall")));
        steps.add(new Step("wound-pool", 3, () -> DevCamera.lookAt(new Vec3(X + 0.6, Y + 2.4, Z + 1.2), new Vec3(X - 0.6, Y, Z))));
        steps.add(new Step("wound-pool-shot", 0, () -> DevAutoTest.shot(mc, "wound-pool")));

        // Every stump and severed limb.
        steps.add(new Step("wound-close", 0, () -> {
            mc.options.fov().set(CLOSE_FOV);
            DevGame.command(mc, "limb @s left_leg remove");
            DevGame.command(mc, "limb " + MOBS + " right_arm remove");
            DevGame.command(mc, "limb " + MOBS + " left_leg remove");
        }));
        steps.add(new Step("wound-close-settle", 240, () -> {
            for (TornMesh.Part part : TornMesh.Part.values()) {
                for (Limb limb : Limb.values()) {
                    TornMesh mesh = TornMesh.of(limb, BodyShape.player(false), mc.player.getUUID().hashCode(), part, true);
                    StringBuilder quads = new StringBuilder();
                    for (TornMesh.Layer layer : TornMesh.Layer.values()) quads.append(' ').append(layer).append(' ').append(mesh.quads(layer).size());
                    DevAutoTest.log(format("%s of the %s, quads:%s; %d strands", part, limb.id(), quads, mesh.strands().size()));
                }
            }
        }));
        closeShots(steps, mc, "wound", true);
        // From where the pieces are swapped for simpler ones, seen first with one, then with the other: no difference should show.
        for (String side : new String[] {"near", "far"}) {
            steps.add(new Step("wound-swap-" + side, 4, () -> swapView(side.equals("near") ? SWAPPED_AT - 2.0 : SWAPPED_AT + 4.0)));
            steps.add(new Step("wound-swap-" + side + "-there", 3, () -> swapView(SWAPPED_AT)));
            steps.add(new Step("wound-swap-" + side + "-shot", 0, () -> DevAutoTest.shot(mc, "wound-swap-" + side)));
        }
        steps.add(new Step("wound-night", 40, () -> DevGame.command(mc, "time set midnight")));
        closeShots(steps, mc, "wound-night", false);
        steps.add(new Step("wound-day", 40, () -> DevGame.command(mc, "time set noon")));
        steps.add(new Step("wound-plain", 30, () -> {
            clientSettings = DismemberSteps.read(DismemberSteps.clientSettingsFile());
            DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings.replace("gore=true", "gore=false"));
        }));
        closeShots(steps, mc, "wound-plain", false);
        steps.add(new Step("wound-plain-off", 30, () -> DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings)));

        steps.add(new Step("wound-end", 5, () -> {
            if (!ClientConfig.gore()) DevAutoTest.fail("gore still off after the settings file turned it back on");
            DevCamera.lookAt(null, Vec3.ZERO);
            DevGame.command(mc, "limb @s all restore");
            DevGame.command(mc, "kill " + MOBS);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "difficulty peaceful");
            mc.options.fov().set(fov);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /** The camera {@code distance} from the first bodies of the line, facing them. */
    private static void swapView(double distance) {
        Vec3 at = new Vec3(mobX(0) + SPACING / 2.0, Y + 0.7, Z);
        DevCamera.lookAt(at.add(0.0, 0.18 * distance, 0.98 * distance), at);
    }

    /** Every body's arm and leg wound, and the limb torn off it, end on and from the side ({@code all}: else a few bodies, end on). */
    private static void closeShots(List<Step> steps, Minecraft mc, String name, boolean all) {
        for (int body = -1; body < (all ? KINDS.length : 3); body++) {
            int index = body;
            String kind = body < 0 ? "player" : KINDS[body];
            for (Limb limb : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_LEG}) {
                for (String view : all ? new String[] {"end", "side"} : new String[] {"end"}) {
                    boolean end = view.equals("end");
                    String part = kind + "-" + (limb.isArm() ? "arm" : "leg") + "-" + view;
                    close(steps, mc, name + "-stump-" + part, () -> stump(index < 0 ? mc.player : mob(mc, index), limb, end));
                    close(steps, mc, name + "-severed-" + part, () -> severed(mc, index < 0 ? mc.player : mob(mc, index), limb, end));
                }
            }
        }
    }

    private static void close(List<Step> steps, Minecraft mc, String name, Runnable aim) {
        steps.add(new Step(name, 2, aim));
        steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
    }

    /** The camera on the stump of {@code limb}: in front of its torn end, or beside it. */
    private static void stump(@Nullable LivingEntity body, Limb limb, boolean end) {
        if (body == null) return;
        Vector3f open = new Vector3f();
        Vec3 wound = Blood.wound(body, limb, 1.0F, open);
        // Bodies face south: from a little in front of them.
        Vec3 from = end ? new Vec3(open).add(0.0, limb.isArm() ? -0.3 : 0.25, 0.55) : new Vec3(open.x() * 0.4, 0.1, 1.0);
        DevCamera.lookAt(wound.add(from.normalize().scale(1.1)), wound.add(0.0, 0.05, 0.0));
    }

    /** The camera on {@code limb} of {@code body}, lying there: in front of its torn end, or beside it. */
    private static void severed(Minecraft mc, @Nullable LivingEntity body, Limb limb, boolean end) {
        SeveredLimb severed = body == null ? null : find(mc, body, limb);
        if (severed == null) {
            DevAutoTest.fail("no severed " + limb.id() + " to look at");
            return;
        }
        Vector3f axis = severed.orientation(1.0F, new Quaternionf()).transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vec3 along = new Vec3(axis);
        BodyShape.LimbBox box = BodyLooks.of(severed.owner()).shape().limb(limb);
        Vec3 middle = severed.position().add(0.0, 0.12, 0.0);
        Vec3 target = end ? middle.add(along.scale((box.bottom() - box.tearY(limb)) / 2.0F * Limb.PIXEL * severed.scale())) : middle;
        Vec3 from = end ? along.add(0.0, 0.45, 0.0) : new Vec3(-along.z, 0.6, along.x);
        DevCamera.lookAt(target.add(from.normalize().scale(end ? 1.0 : 1.7)), target);
    }

    @Nullable
    private static SeveredLimb find(Minecraft mc, LivingEntity owner, Limb limb) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb() == limb && severed.owner().equals(owner.getUUID())) return severed;
        }
        return null;
    }

    private static double mobX(int index) {
        return X + SPACING * (index + 1) + 1.0;
    }

    @Nullable
    private static LivingEntity mob(Minecraft mc, int index) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath().equals(KINDS[index])
                    && entity.distanceToSqr(mobX(index), Y, Z) < 0.5) return living;
        }
        return null;
    }

    private static String format(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
