package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.server.EntityLimbs;
import fr.nolimbsleft.server.Grabs;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

/**
 * The bodies vanilla only draws with their arms crossed, on demand ({@code LIMBBYLIMB_AUTOTEST_FROM=villager}): a line of them, one
 * villager of each biome in its trade's clothes, whole then maimed; a villager, a wandering trader and a witch held, an arm and the head
 * torn off, lying dead, and split in half; then what they can still do (trade, drink). Screenshots {@code villager-*}.
 */
final class VillagerSteps {

    private static final double X = 420.5;
    private static final double Y = -60.0;
    private static final double Z = 100.5;
    private static final double LINE_Z = Z + 30.0;
    private static final double SPACING = 1.4;
    private static final String TAG = "nolimbsleft_villager";
    private static final int ZOOMED_FOV = 40;
    private static final int ROUND_TRIP = 12;
    /** A witch this hurt drinks within this long, one tick in twenty. */
    private static final int THIRSTY_TICKS = 160;
    private static final float THIRSTY_HEALTH = 8.0F;

    private record Body(String name, String kind, String data) {}

    private static final List<Body> LINE = List.of(
            villager("plains", "farmer", 5), villager("desert", "librarian", 2), villager("jungle", "armorer", 3), villager("savanna", "leatherworker", 1),
            villager("snow", "nitwit", 1), villager("swamp", "none", 1), villager("taiga", "weaponsmith", 4),
            new Body("trader", "wandering_trader", ""), new Body("witch", "witch", ""),
            new Body("baby", "villager", ",Age:-24000,VillagerData:{type:\"minecraft:plains\",profession:\"minecraft:none\",level:1}"));
    private static final List<Body> HELD = List.of(LINE.get(0), LINE.get(1), LINE.get(7), LINE.get(8), LINE.get(9));

    @Nullable
    private static LivingEntity body;
    private static long startedAt;
    private static int fov;

    private VillagerSteps() {}

    private static Body villager(String type, String trade, int level) {
        return new Body(type, "villager", format(",VillagerData:{type:\"minecraft:%s\",profession:\"minecraft:%s\",level:%d}", type, trade, level));
    }

    /** The trades' screen, which the test opens and has closed. */
    static boolean goesOnWith(Screen screen) {
        return screen instanceof MerchantScreen;
    }

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("villager", 40, () -> {
            fov = mc.options.fov().get();
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", X, Y, LINE_Z - 5.0));
        }));
        line(steps, mc);
        for (Body held : HELD) tears(steps, mc, held);
        for (Body held : HELD) if (!held.name().equals("baby") && !held.name().equals("desert")) split(steps, mc, held);
        logic(steps, mc);
        steps.add(new Step("villager-end", 5, () -> {
            clear(mc);
            DevGame.command(mc, "difficulty peaceful");
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    // --- The line ---

    private static void line(List<Step> steps, Minecraft mc) {
        steps.add(new Step("villager-line", 30, () -> {
            for (int i = 0; i < LINE.size(); i++) summon(mc, LINE.get(i), X + i * SPACING, LINE_Z, true);
        }));
        lineShots(steps, mc, "villager-whole", 180);
        steps.add(new Step("villager-line-arm", 40, () -> DevGame.command(mc, "limb @e[tag=" + TAG + "] left_arm remove")));
        lineShots(steps, mc, "villager-one-arm", 180);
        lineShots(steps, mc, "villager-one-arm-back", 0);
        for (int i = 0; i < LINE.size(); i++) {
            Body one = LINE.get(i);
            if (i == 2 || i == 3 || i == 5) continue;
            double x = X + i * SPACING;
            steps.add(new Step("villager-severed-" + one.name(), 4, () -> {
                LivingEntity owner = at(mc, x, LINE_Z);
                SeveredLimb arm = null;
                for (Entity entity : mc.level.entitiesForRendering()) {
                    if (entity instanceof SeveredLimb severed && owner != null && severed.owner().equals(owner.getUUID())) arm = severed;
                }
                if (arm == null) DevAutoTest.fail("no severed arm of " + one.name());
                else film(mc, arm.position().add(0.5, 0.9, -0.6), arm.position());
            }));
            steps.add(new Step("villager-severed-shot", 0, () -> DevAutoTest.shot(mc, "villager-severed-" + one.name())));
        }
        steps.add(new Step("villager-line-legs", 40, () -> {
            DevGame.command(mc, "limb @e[tag=" + TAG + "] left_arm restore");
            DevGame.command(mc, "limb @e[tag=" + TAG + "] right_leg remove");
            DevGame.command(mc, "limb @e[tag=" + TAG + "] left_leg remove");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
        }));
        steps.add(new Step("villager-crawl", 4, () -> film(mc, new Vec3(X + 1.5, Y + 1.6, LINE_Z - 4.5), new Vec3(X + 3.0, Y + 0.3, LINE_Z))));
        steps.add(new Step("villager-crawl-shot", 0, () -> DevAutoTest.shot(mc, "villager-crawl")));
        steps.add(new Step("villager-crawl-side", 4, () -> film(mc, new Vec3(X + 14.5, Y + 0.9, LINE_Z - 2.5), new Vec3(X + 11.0, Y + 0.3, LINE_Z - 0.5))));
        steps.add(new Step("villager-crawl-side-shot", 0, () -> DevAutoTest.shot(mc, "villager-crawl-side")));
        steps.add(new Step("villager-line-restore", ROUND_TRIP, () -> DevGame.command(mc, "limb @e[tag=" + TAG + "] all restore")));
        steps.add(new Step("villager-line-restored", 4, () -> film(mc, new Vec3(X + 6.0, Y + 2.0, LINE_Z - 7.0), new Vec3(X + 6.0, Y + 1.0, LINE_Z))));
        steps.add(new Step("villager-line-restored-shot", 20, () -> {
            DevAutoTest.shot(mc, "villager-restored");
            clear(mc);
        }));
    }

    private static void lineShots(List<Step> steps, Minecraft mc, String name, float bearing) {
        int side = bearing == 0 ? 1 : -1;
        for (int shot = 0; shot < 2; shot++) {
            double x = X + (shot * 5 + 2) * SPACING;
            String shotName = name + "-" + shot;
            steps.add(new Step(shotName, 4, () -> film(mc, new Vec3(x, Y + 1.7, LINE_Z + side * 6.5), new Vec3(x, Y + 1.0, LINE_Z))));
            steps.add(new Step(shotName + "-shot", 0, () -> DevAutoTest.shot(mc, shotName)));
        }
    }

    // --- Held ---

    private static void grab(List<Step> steps, Minecraft mc, Body held, String name) {
        steps.add(new Step(name, 25, () -> {
            clear(mc);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 %d", X, Y, Z, held.name().equals("baby") ? 40 : 5));
            summon(mc, held, X, Z + 1.15, true);
        }));
        steps.add(new Step(name + "-grab", 25, () -> {
            body = at(mc, X, Z + 1.15);
            if (body == null) DevAutoTest.fail("no " + held.name());
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the " + held.name() + " held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
    }

    private static void tears(List<Step> steps, Minecraft mc, Body held) {
        String name = "villager-" + held.name();
        grab(steps, mc, held, name);
        steps.add(new Step(name + "-shape", 0, () -> {
            if (body != null && BodyLooks.drawnShape(body.getUUID()) == null) DevAutoTest.fail("the " + held.name() + "'s model has no arms of its own");
        }));
        steps.add(new Step(name + "-eyes-shot", 0, () -> DevAutoTest.shot(mc, name + "-held-eyes")));
        shot(steps, mc, name + "-held-front", new Vec3(-1.2, 2.6, -1.6), new Vec3(0.1, 1.7, 1.4));
        shot(steps, mc, name + "-held-side", new Vec3(3.4, 2.4, 2.2), new Vec3(0.0, 1.7, 1.2));
        shot(steps, mc, name + "-held-back", new Vec3(0.9, 2.3, 4.6), new Vec3(0.0, 1.7, 1.4));
        tear(steps, mc, name + "-arm", Limb.RIGHT_ARM, new Vec3(2.9, 2.7, 2.9), new Vec3(0.5, 1.95, 1.4), 10, 17, 23, 27, 36);
        steps.add(new Step(name + "-arm-off", 25, () -> {
            if (body != null && LimbPresence.isPresent(body, Limb.RIGHT_ARM)) DevAutoTest.fail("the " + held.name() + " still has its arm");
        }));
        tear(steps, mc, name + "-head", Limb.HEAD, new Vec3(-1.5, 3.0, -1.5), new Vec3(0.1, 2.3, 1.4), 16, 30, 50, 80);
        steps.add(new Step(name + "-corpse", 60, () -> {
            DevAutoTest.waitUntil("the " + held.name() + " dead", 120, () -> body == null || body.isDeadOrDying() || body.isRemoved());
            film(mc, new Vec3(X + 2.2, Y + 2.4, Z - 1.2), new Vec3(X, Y + 0.2, Z + 1.6));
        }));
        steps.add(new Step(name + "-corpse-shot", 0, () -> DevAutoTest.shot(mc, name + "-corpse")));
        shot(steps, mc, name + "-corpse-back", new Vec3(-2.0, 1.6, 3.8), new Vec3(0.0, 0.2, 1.6));
    }

    private static void tear(List<Step> steps, Minecraft mc, String name, Limb limb, Vec3 from, Vec3 at, int... ticks) {
        steps.add(new Step(name, 0, () -> {
            film(mc, new Vec3(X, Y, Z).add(from), new Vec3(X, Y, Z).add(at));
            GrabClient.tear(limb);
            DevAutoTest.waitUntil("the tear to begin", 40, () -> {
                GrabClient.Timing timing = GrabClient.timing(mc.player);
                if (timing == null || timing.tearing() == null) return false;
                startedAt = mc.level.getGameTime() - Math.round(timing.sinceTear());
                return true;
            });
        }));
        for (int tick : ticks) {
            steps.add(new Step(name + "-wait", 0, () -> DevAutoTest.waitUntil("tick " + tick, 100, () -> mc.level.getGameTime() - startedAt >= tick)));
            steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, format("%s-%02d", name, tick))));
        }
    }

    private static void split(List<Step> steps, Minecraft mc, Body held) {
        String name = "villager-split-" + held.name();
        steps.add(new Step(name + "-ready", 20, () -> {
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
        }));
        grab(steps, mc, held, name);
        steps.add(new Step(name + "-go", 0, () -> {
            // On the head first: it opens only once the hands pull, from its very top.
            film(mc, new Vec3(X + 1.1, Y + 3.3, Z + 4.4), new Vec3(X, Y + 1.8, Z + 1.3));
            GrabClient.split();
            startedAt = mc.level.getGameTime();
        }));
        for (int tick : new int[] {1, 8, 14, 17, 20, 24, 28, 35, 50, 65, 100}) {
            if (tick == 35) steps.add(new Step(name + "-whole", 0, () -> film(mc, new Vec3(X + 1.3, Y + 2.3, Z + 4.0), new Vec3(X, Y + 1.0, Z + 1.2))));
            steps.add(new Step(name + "-wait", 0, () -> DevAutoTest.waitUntil("tick " + tick, 200, () -> mc.level.getGameTime() - startedAt >= tick)));
            steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, format("%s-%03d", name, tick))));
        }
        steps.add(new Step(name + "-dead", 20, () -> {
            if (body != null && !body.isDeadOrDying() && !body.isRemoved()) DevAutoTest.fail("the split " + held.name() + " still lives");
        }));
    }

    // --- What they can still do ---

    private static void logic(List<Step> steps, Minecraft mc) {
        steps.add(new Step("villager-logic", 25, () -> {
            clear(mc);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", X, Y, Z));
            summon(mc, LINE.get(0), X, Z + 1.15, true);
        }));
        trade(steps, mc, "whole", true);
        steps.add(new Step("villager-trade-grab", ROUND_TRIP, () -> onServer(mc, (player, villager) ->
                Grabs.request(player, GrabActionPayload.grab(villager.getId())))));
        steps.add(new Step("villager-trade-grab-check", 0, () -> onServer(mc, (player, villager) -> {
            if (!Grabs.isHeld(villager)) DevAutoTest.fail("the trading villager was not grabbed");
            if (player.containerMenu instanceof MerchantMenu) DevAutoTest.fail("the trades stay open with the villager held");
        })));
        trade(steps, mc, "held", false);
        steps.add(new Step("villager-trade-release", ROUND_TRIP, () -> DevAutoTest.press(KeyBindings.GRAB)));
        steps.add(new Step("villager-trade-maim", ROUND_TRIP, () -> onServer(mc, (player, villager) -> {
            villager.teleportTo(X, Y, Z + 1.15);
            DevAutoTest.log("reputation before the tear: " + ((Villager) villager).getPlayerReputation(player));
            EntityLimbs.remove(villager, List.of(Limb.RIGHT_ARM));
        })));
        trade(steps, mc, "one-armed", true);
        steps.add(new Step("villager-trade-close", ROUND_TRIP, () -> onServer(mc, (player, villager) ->
                EntityLimbs.remove(villager, List.of(Limb.LEFT_ARM)))));
        steps.add(new Step("villager-trade-closed", 0, () -> onServer(mc, (player, villager) -> {
            if (player.containerMenu instanceof MerchantMenu) DevAutoTest.fail("the trades stay open with a villager without arms");
        })));
        trade(steps, mc, "armless", false);
        shot(steps, mc, "villager-unhappy", new Vec3(2.2, 1.8, -0.8), new Vec3(0.0, 1.2, 1.15));

        // Torn by a grabber: a crime.
        steps.add(new Step("villager-crime", 25, () -> {
            clear(mc);
            summon(mc, LINE.get(0), X, Z + 1.15, true);
        }));
        steps.add(new Step("villager-crime-grab", 10, () -> DevAutoTest.press(KeyBindings.GRAB)));
        steps.add(new Step("villager-crime-tear", 60, () -> GrabClient.tear(Limb.LEFT_ARM)));
        steps.add(new Step("villager-crime-check", 5, () -> onServer(mc, (player, villager) -> {
            int reputation = ((Villager) villager).getPlayerReputation(player);
            if (reputation >= 0) DevAutoTest.fail("the villager does not hold its arm against its grabber: " + reputation);
        })));

        // Asleep when grabbed, it wakes up.
        steps.add(new Step("villager-asleep", ROUND_TRIP, () -> {
            clear(mc);
            summon(mc, LINE.get(0), X, Z + 1.15, true);
        }));
        steps.add(new Step("villager-asleep-grab", ROUND_TRIP, () -> onServer(mc, (player, villager) -> {
            // Without a bed, it would be up at its next tick.
            villager.startSleeping(villager.blockPosition());
            Grabs.request(player, GrabActionPayload.grab(villager.getId()));
        })));
        steps.add(new Step("villager-asleep-check", 0, () -> onServer(mc, (player, villager) -> {
            if (villager.isSleeping()) DevAutoTest.fail("the grabbed villager still sleeps");
            if (!Grabs.isHeld(villager)) DevAutoTest.fail("the sleeping villager was not grabbed");
        })));

        // Beheaded before another: that one knows.
        steps.add(new Step("villager-murder", 60, () -> {
            clear(mc);
            summon(mc, LINE.get(0), X, Z + 1.15, false);
            summon(mc, LINE.get(1), X, Z + 5.0, false);
            DevGame.command(mc, "effect give @e[tag=" + TAG + "] minecraft:slowness 100 10 true");
        }));
        steps.add(new Step("villager-murder-grab", 15, () -> onServer(mc, (player, villager) -> {
            Grabs.request(player, GrabActionPayload.grab(villager.getId()));
        })));
        steps.add(new Step("villager-murder-tear", 130, () -> GrabClient.tear(Limb.HEAD)));
        steps.add(new Step("villager-murder-check", 5, () -> onServer(mc, (player, witness) -> {
            int reputation = ((Villager) witness).getPlayerReputation(player);
            if (witness.distanceToSqr(X, Y, Z) < 9.0) DevAutoTest.fail("the villager is still alive without its head");
            else if (reputation > -100) DevAutoTest.fail("the witness does not hold the murder against its author: " + reputation);
        })));

        // A thirsty witch: held, without arms, then with only her left one.
        steps.add(new Step("villager-witch", 25, () -> {
            clear(mc);
            summon(mc, LINE.get(8), X, Z + 1.15, false);
        }));
        steps.add(new Step("villager-witch-grab", 5, () -> DevAutoTest.press(KeyBindings.GRAB)));
        steps.add(new Step("villager-witch-hurt", THIRSTY_TICKS, () -> onServer(mc, (player, witch) -> {
            if (!Grabs.isHeld(witch)) DevAutoTest.fail("the witch is not held");
        })));
        steps.add(new Step("villager-witch-armless", 5, () -> onServer(mc, (player, witch) -> {
            if (witch.getHealth() > THIRSTY_HEALTH) DevAutoTest.fail("the held witch drinks");
            EntityLimbs.remove(witch, List.of(Limb.RIGHT_ARM, Limb.LEFT_ARM));
        })));
        steps.add(new Step("villager-witch-release", THIRSTY_TICKS, () -> DevAutoTest.press(KeyBindings.GRAB)));
        steps.add(new Step("villager-witch-away", 5, () -> DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 5", X + 3.0, Y, Z - 6.0))));
        steps.add(new Step("villager-witch-left", 0, () -> onServer(mc, (player, witch) -> {
            if (((Witch) witch).isDrinkingPotion()) DevAutoTest.fail("the witch without arms drinks");
            EntityLimbs.restore(witch, List.of(Limb.LEFT_ARM));
            if (witch.getMainArm() != HumanoidArm.LEFT) DevAutoTest.fail("the witch does not use the arm she has left");
        })));
        steps.add(new Step("villager-witch-drinks", 6, () -> DevAutoTest.waitUntil("the one-armed witch drinking", THIRSTY_TICKS, () -> {
            LivingEntity witch = tagged(mc);
            return witch instanceof Witch drinker && drinker.isDrinkingPotion();
        })));
        steps.add(new Step("villager-witch-drinks-film", 2, () -> {
            LivingEntity witch = tagged(mc);
            if (witch != null) film(mc, witch.position().add(witch.getViewVector(1.0F).multiply(2.6, 0.0, 2.6)).add(0.8, 1.8, 0.0), witch.position().add(0.0, 1.3, 0.0));
        }));
        steps.add(new Step("villager-witch-drinks-shot", 0, () -> DevAutoTest.shot(mc, "villager-witch-drinks")));
    }

    /** The player asks the villager to trade; {@code accepts}: whether its trades open. */
    private static void trade(List<Step> steps, Minecraft mc, String state, boolean accepts) {
        steps.add(new Step("villager-trade-" + state, ROUND_TRIP, () -> onServer(mc, (player, villager) -> {
            player.closeContainer();
            //? if >=26.1 {
            /*player.interactOn(villager, InteractionHand.MAIN_HAND, Vec3.ZERO);
            *///?} else {
            player.interactOn(villager, InteractionHand.MAIN_HAND);
            //?}
        })));
        steps.add(new Step("villager-trade-" + state + "-check", 0, () -> onServer(mc, (player, villager) -> {
            boolean trades = player.containerMenu instanceof MerchantMenu;
            if (trades != accepts) DevAutoTest.fail("the " + state + " villager " + (trades ? "trades" : "does not trade"));
            if (!accepts && ((AbstractVillager) villager).getUnhappyCounter() == 0) DevAutoTest.fail("the " + state + " villager does not shake its head");
        })));
    }

    // --- Helpers ---

    /** Runs {@code action} on the server, with its player and the tagged body. */
    private static void onServer(Minecraft mc, BiConsumer<ServerPlayer, LivingEntity> action) {
        LivingEntity here = tagged(mc);
        if (here == null) {
            DevAutoTest.fail("no body for " + DevAutoTest.stepName());
            return;
        }
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (player.level().getEntity(here.getId()) instanceof LivingEntity there) action.accept(player, there);
        });
    }

    @Nullable
    private static LivingEntity tagged(Minecraft mc) {
        LivingEntity nearest = null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.isAlive() && (entity instanceof AbstractVillager || entity instanceof Witch)
                    && (nearest == null || entity.distanceToSqr(X, Y, Z) < nearest.distanceToSqr(X, Y, Z))) nearest = living;
        }
        return nearest;
    }

    @Nullable
    private static LivingEntity at(Minecraft mc, double x, double z) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && entity != mc.player && living.isAlive() && entity.distanceToSqr(x, Y, z) < 0.2) return living;
        }
        return null;
    }

    private static void shot(List<Step> steps, Minecraft mc, String name, Vec3 from, Vec3 at) {
        steps.add(new Step(name, 3, () -> film(mc, new Vec3(X, Y, Z).add(from), new Vec3(X, Y, Z).add(at))));
        steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
    }

    private static void film(Minecraft mc, Vec3 from, Vec3 at) {
        mc.options.fov().set(ZOOMED_FOV);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        DevCamera.lookAt(from, at);
    }

    private static void clear(Minecraft mc) {
        DevCamera.lookAt(null, Vec3.ZERO);
        mc.options.fov().set(fov);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        // Killing the one held ends the hold: the key would grab the next body summoned.
        DevGame.command(mc, "kill @e[tag=" + TAG + "]");
        DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
        DevGame.command(mc, "kill @e[type=minecraft:item]");
        Blood.clear();
        Corpses.clear();
    }

    private static void summon(Minecraft mc, Body body, double x, double z, boolean still) {
        DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:%db,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Health:%s,Tags:[\"%s\"]%s}",
                body.kind(), x, Y, z, still ? 1 : 0, (still ? 20.0F : THIRSTY_HEALTH) + "f", TAG, body.data()));
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
