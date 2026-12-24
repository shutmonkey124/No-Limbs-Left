package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpse;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * Creepers in a grabber's hands ({@code grab.HeldFuse}): the fuse of one grabbed calm, then of one about to explode, both left to explode;
 * one let go in time; one whose head is torn off, defused as the tear begins, its powder, its head and its corpse; one let go in the
 * middle of the tear; a charged one, held then beheaded by the command. Screenshots {@code creeper-*}. Only on {@code FROM=creeper...}.
 */
final class CreeperSteps {

    private static final double X = 330.5;
    private static final double Y = -60.0;
    private static final double Z = 140.5;
    private static final String TAG = "nolimbsleft_creeper";
    private static final String MINE = "@e[tag=" + TAG + "]";
    private static final int TOLERANCE = 5;
    /** Where the grabber stands, further along for each creeper left to explode: not in the hole of the last one. */
    private static double x = X;

    @Nullable
    private static Creeper creeper;
    /** The server's time as it was grabbed, and as it last was in the hands: this client may lag behind. */
    private static long grabbedAt;
    private static long heldUntil;
    private static float atGrab;
    private static float last;
    private static float jump;

    private CreeperSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("creeper", 30, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevAutoTest.watch(CreeperSteps::watch);
        }));

        // Calm, and left alone: the whole fuse.
        grab(steps, mc, "creeper-calm", "", 0.0F);
        steps.add(new Step("creeper-calm-side", 3, () -> from(mc, 95, 3.4, 1.4)));
        shot(steps, mc, "creeper-held-side", 0);
        steps.add(new Step("creeper-calm-front", 3, () -> from(mc, 25, 3.2, 1.5)));
        shot(steps, mc, "creeper-held-front", 0);
        steps.add(new Step("creeper-calm-eyes", 6, () -> eyes(mc)));
        shot(steps, mc, "creeper-held-eyes", 0);
        burnt(steps, "creeper-half", 0.62F);
        steps.add(new Step("creeper-half-back", 3, () -> from(mc, 150, 3.4, 1.5)));
        shot(steps, mc, "creeper-half-back", 0);
        burnt(steps, "creeper-swollen", 0.93F);
        steps.add(new Step("creeper-swollen-side", 2, () -> from(mc, 60, 3.4, 1.5)));
        shot(steps, mc, "creeper-swollen-side", 0);
        steps.add(new Step("creeper-swollen-eyes", 2, () -> eyes(mc)));
        shot(steps, mc, "creeper-swollen-eyes", 0);
        exploded(steps, mc, "creeper-calm", 200);

        // About to explode: slowed, less time, but time.
        grab(steps, mc, "creeper-lit", ",ignited:1b", 0.5F);
        exploded(steps, mc, "creeper-lit", 200);

        // Let go in time: from where it was, at vanilla's pace.
        grab(steps, mc, "creeper-dropped", "", 0.0F);
        burnt(steps, "creeper-dropped", 0.3F);
        steps.add(new Step("creeper-dropped-go", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            wait("the creeper let go", 20, () -> GrabClient.timing(mc.player) == null);
        }));
        steps.add(new Step("creeper-dropped-burns", 0, () -> {
            float left = 1.0F - creeper.getSwelling(1.0F);
            if (left < 0.4F) DevAutoTest.fail("let go, it has burnt too far: " + (1.0F - left));
            wait("the creeper let go exploding", 40, () -> creeper.isRemoved());
        }));

        // The head torn off.
        grab(steps, mc, "creeper-head", ",ignited:1b", 0.3F);
        steps.add(new Step("creeper-head-wheel", 4, () -> {
            eyes(mc);
            DevAutoTest.press(mc.options.keyUse);
        }));
        shot(steps, mc, "creeper-wheel", 0);
        steps.add(new Step("creeper-head-tear", GrabTuning.HEAD_REACH_TICKS + 2, () -> {
            from(mc, 60, 2.6, 1.9);
            DevGame.closeScreen(mc);
            GrabClient.tear(Limb.HEAD);
        }));
        steps.add(new Step("creeper-head-defused", 9, () -> {
            if (creeper.getSwellDir() >= 0) DevAutoTest.fail("the tear begun, its fuse still burns");
        }));
        shot(steps, mc, "creeper-neck-whole", 6);
        shot(steps, mc, "creeper-neck-torn", 0);
        steps.add(new Step("creeper-head-out", 0, () -> {
            if (creeper.getSwelling(1.0F) > 0.0F) DevAutoTest.fail("still swollen near the end of the tear: " + creeper.getSwelling(1.0F));
            if (creeper.isIgnited()) DevAutoTest.fail("still ignited, its head half off");
            wait("the creeper's head torn off", 40, () -> !LimbPresence.isPresent(creeper, Limb.HEAD));
        }));
        steps.add(new Step("creeper-head-off", 5, () -> {}));
        shot(steps, mc, "creeper-head-off", 6);
        steps.add(new Step("creeper-head-hand", 2, () -> eyes(mc)));
        shot(steps, mc, "creeper-head-hand-eyes", 0);
        steps.add(new Step("creeper-head-die", 2, () -> {
            from(mc, 60, 3.4, 1.4);
            wait("the headless creeper dead", 60, () -> creeper.isDeadOrDying() || creeper.isRemoved());
        }));
        shot(steps, mc, "creeper-head-thrown", 6);
        shot(steps, mc, "creeper-falling", 0);
        steps.add(new Step("creeper-corpse", 0, () -> {
            Corpse corpse = Corpses.of(creeper);
            if (corpse == null) DevAutoTest.fail("no corpse of the headless creeper");
            else wait("the corpse at rest", 160, () -> corpse.ragdoll().isAsleep());
            if (head(mc) == null) DevAutoTest.fail("no creeper head thrown");
        }));
        for (int side = 0; side < 3; side++) {
            float bearing = 20.0F + 120.0F * side;
            String name = "creeper-corpse-" + side;
            steps.add(new Step(name + "-look", 3, () -> {
                if (Corpses.places().isEmpty()) return;
                Vec3 at = Corpses.places().get(Corpses.places().size() - 1);
                look(mc, at.add(0.0, 0.2, 0.0), bearing, 2.1, 1.1);
            }));
            shot(steps, mc, name, 0);
        }
        steps.add(new Step("creeper-head-lies", 3, () -> {
            SeveredLimb head = head(mc);
            if (head != null) look(mc, head.position().add(0.0, 0.2, 0.0), 40.0F, 1.5, 0.6);
        }));
        shot(steps, mc, "creeper-head-lies", 0);

        // Let go in the middle of the tear: whole again.
        steps.add(new Step("creeper-clear", 5, () -> Corpses.clear()));
        grab(steps, mc, "creeper-spared", "", 0.0F);
        steps.add(new Step("creeper-spared-tear", 18, () -> GrabClient.tear(Limb.HEAD)));
        steps.add(new Step("creeper-spared-go", 20, () -> DevAutoTest.press(KeyBindings.GRAB)));
        steps.add(new Step("creeper-spared-check", 0, () -> {
            if (!creeper.isAlive() || !LimbPresence.isPresent(creeper, Limb.HEAD)) DevAutoTest.fail("let go before its head was off, it is not whole");
            from(mc, 60, 3.4, 1.0);
            DevGame.command(mc, "limb " + MINE + " right_arm remove");
        }));
        shot(steps, mc, "creeper-spared", 5);
        steps.add(new Step("creeper-spared-foot", 5, () -> {
            if (!LimbPresence.isPresent(creeper, Limb.RIGHT_ARM)) DevAutoTest.fail("the command took a creeper's foot off");
            DevGame.command(mc, "kill " + MINE);
        }));

        // Charged.
        grab(steps, mc, "creeper-charged", ",powered:1b", 0.0F);
        steps.add(new Step("creeper-charged-look", 4, () -> from(mc, 60, 3.0, 1.6)));
        shot(steps, mc, "creeper-charged-held", 0);
        steps.add(new Step("creeper-charged-tear", 24, () -> GrabClient.tear(Limb.HEAD)));
        shot(steps, mc, "creeper-charged-neck", 0);
        steps.add(new Step("creeper-charged-die", 0, () -> wait("the charged creeper dead", 60, () -> creeper.isDeadOrDying() || creeper.isRemoved())));
        steps.add(new Step("creeper-charged-lie", 50, () -> {}));
        shot(steps, mc, "creeper-charged-corpse", 0);

        // By the command.
        steps.add(new Step("creeper-command", 10, () -> {
            Corpses.clear();
            from(mc, 60, 3.4, 1.0);
            summon(mc, "");
        }));
        steps.add(new Step("creeper-command-head", 6, () -> {
            creeper = mine(mc);
            DevGame.command(mc, "limb " + MINE + " head remove");
        }));
        shot(steps, mc, "creeper-command", 40);
        steps.add(new Step("creeper-command-check", 0, () -> {
            if (creeper == null || Corpses.of(creeper) == null) DevAutoTest.fail("no corpse of the creeper beheaded by the command");
        }));
        shot(steps, mc, "creeper-command-corpse", 0);

        steps.add(new Step("creeper-end", 5, () -> {
            DevAutoTest.watch(() -> {});
            DevCamera.lookAt(null, Vec3.ZERO);
            Corpses.clear();
            DevGame.command(mc, "kill " + MINE);
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "difficulty peaceful");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    // --- What each part does ---

    /** Each tick: how long it has been held, and how smoothly it swells. */
    private static void watch() {
        if (creeper == null || creeper.isRemoved() || GrabClient.timing(Minecraft.getInstance().player) == null) return;
        float swelling = creeper.getSwelling(1.0F);
        long now = Minecraft.getInstance().level.getGameTime();
        if (grabbedAt == 0L) grabbedAt = now;
        else if (creeper.getSwellDir() > 0) jump = Math.max(jump, Math.abs(swelling - last));
        last = swelling;
        heldUntil = now;
    }

    /** A creeper of its own ({@code data}: more of it), grabbed with the key once its fuse has burnt so far ({@code from}, 0 to 1). */
    private static void grab(List<Step> steps, Minecraft mc, String name, String data, float from) {
        steps.add(new Step(name, 12, () -> {
            x += 14.0;
            creeper = null;
            eyes(mc);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", x, Y, Z));
        }));
        steps.add(new Step(name + "-summon", 0, () -> {
            summon(mc, data);
            wait("a creeper there", 40, () -> mine(mc) != null && mine(mc).getSwelling(1.0F) >= from);
        }));
        steps.add(new Step(name + "-grab", 0, () -> {
            creeper = mine(mc);
            DevAutoTest.press(KeyBindings.GRAB);
            wait("the creeper held", 40, () -> GrabClient.timing(mc.player) != null);
            grabbedAt = 0L;
            jump = 0.0F;
        }));
        steps.add(new Step(name + "-held", 12, () -> atGrab = creeper.getSwelling(0.0F)));
    }

    /** Holds on until the fuse has burnt so far ({@code share}). */
    private static void burnt(List<Step> steps, String name, float share) {
        steps.add(new Step(name + "-wait", 0, () -> wait("the fuse burnt to " + share, 200, () -> creeper.isRemoved() || creeper.getSwelling(1.0F) >= share)));
    }

    /** Left in the grabber's hands: it explodes, when it should, having swollen little by little. */
    private static void exploded(List<Step> steps, Minecraft mc, String name, int timeout) {
        steps.add(new Step(name + "-explode", 0, () -> wait("the creeper exploding", timeout, () -> creeper.isRemoved())));
        steps.add(new Step(name + "-explode-wait", 10, () -> {}));
        steps.add(new Step(name + "-exploded", 4, () -> {
            float share = Mth.clamp(atGrab * 28.0F / 30.0F, 0.0F, 1.0F);
            float expected = Mth.lerp(share, GrabTuning.FUSE_TICKS, GrabTuning.LIT_FUSE_TICKS);
            long heldTicks = heldUntil - grabbedAt;
            DevAutoTest.log(format("%s: grabbed %.2f burnt, exploded after %d ticks (%.0f expected), swelling by at most %.4f a tick", name, atGrab, heldTicks, expected, jump));
            if (Math.abs(heldTicks - expected) > TOLERANCE) DevAutoTest.fail(name + ": exploded after " + heldTicks + " ticks instead of " + expected);
            if (jump > 0.03F) DevAutoTest.fail(name + ": swells in jumps of " + jump);
            if (creeper.isAlive() && !creeper.isRemoved()) DevAutoTest.fail(name + ": still there");
            int blown = 0;
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(x - 2.0, Y - 1.0, Z - 0.5), BlockPos.containing(x + 2.0, Y - 1.0, Z + 3.5))) {
                if (mc.level.getBlockState(at).isAir()) blown++;
            }
            DevAutoTest.log(name + ": " + blown + " blocks of the ground blown away");
            if (blown < 5) DevAutoTest.fail(name + ": no hole where it exploded");
            look(mc, new Vec3(x, Y, Z + 1.5), 30.0, 6.0, 4.0);
        }));
        shot(steps, mc, name + "-hole", 5);
    }

    private static void shot(List<Step> steps, Minecraft mc, String name, int waitAfter) {
        steps.add(new Step(name + "-shot", waitAfter, () -> DevAutoTest.shot(mc, name)));
    }

    private static void wait(String what, int timeout, BooleanSupplier condition) {
        DevAutoTest.waitUntil(what, timeout, condition);
    }

    private static void summon(Minecraft mc, String data) {
        DevGame.command(mc, format("summon minecraft:creeper %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Tags:[\"%s\"]%s}", x, Y, Z + 1.35, TAG, data));
    }

    @Nullable
    private static Creeper mine(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof Creeper found && found.isAlive() && Math.abs(found.getX() - x) < 3.0 && Corpses.of(found) == null) return found;
        }
        return null;
    }

    @Nullable
    private static SeveredLimb head(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && creeper != null && severed.owner().equals(creeper.getUUID())) return severed;
        }
        return null;
    }

    private static void eyes(Minecraft mc) {
        DevCamera.lookAt(null, Vec3.ZERO);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    /** The two of them from {@code bearing} (degrees; 0: from behind the grabber, 90: from their left). */
    private static void from(Minecraft mc, double bearing, double distance, double height) {
        look(mc, new Vec3(x, Y + 1.35, Z + 0.9), bearing, distance, height);
    }

    private static void look(Minecraft mc, Vec3 target, double bearing, double distance, double height) {
        double angle = Math.toRadians(bearing);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        DevCamera.lookAt(new Vec3(target.x + Math.sin(angle) * distance, Y + height, target.z - Math.cos(angle) * distance), target);
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
