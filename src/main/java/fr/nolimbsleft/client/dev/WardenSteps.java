package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBuild;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.limb.WardenBody;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Isolated integrated-server checks selected with LIMBBYLIMB_AUTOTEST_FROM=warden. */
final class WardenSteps {
    private static final String TARGET = "@e[tag=wr_test]";
    private static Warden subject;
    private static Cow target;

    private WardenSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("warden", 35, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "time set noon");
            DevGame.command(mc, "tp @s 240.5 -60 94.5 0 0");
        }));
        steps.add(new Step("warden-spawn", 35, () -> {
            summon(mc, "240.5 -60 100.5");
            DevGame.command(mc, "summon warden 244 -60 100.5 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
            DevGame.command(mc, "summon husk 237 -60 100.5 {NoAI:1b,IsBaby:0b,Rotation:[180f,0f]}");
        }));
        steps.add(new Step("warden-whole", 3, () -> {
            subject = null;
            int wardens = 0;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Warden warden) {
                    wardens++;
                    if (warden.distanceToSqr(240.5, -60, 100.5) < 0.1) subject = warden;
                }
            }
            if (subject == null || wardens < 2) DevAutoTest.fail("Warden spawn");
            else checkModel(subject);
            DevAutoTest.shot(mc, "warden-whole");
            DevGame.command(mc, "limb @e[type=husk] right_arm remove");
        }));
        for (Limb limb : Limb.values()) {
            String name = "warden-" + limb.id();
            steps.add(new Step(name, 8, () -> DevGame.command(mc, "limb " + TARGET + " " + limb.id() + " remove")));
            steps.add(new Step(name + "-check", 8, () -> {
                if (subject == null) return;
                if (!limb.isHead()) {
                    for (Limb other : Limb.values()) {
                        if (LimbPresence.isPresent(subject, other) == (other == limb)) DevAutoTest.fail("wrong mask for " + limb);
                    }
                }
                checkPiece(mc, subject, limb, LimbBuild.WARDEN);
                for (Entity e : mc.level.entitiesForRendering()) {
                    if (e instanceof Warden other && other != subject && !LimbPresence.isPresent(other, limb)) DevAutoTest.fail("mask leaked");
                    if (e instanceof Zombie zombie && limb == Limb.RIGHT_ARM) checkPiece(mc, zombie, limb, LimbBuild.PLAYER);
                }
                DevAutoTest.shot(mc, name);
            }));
            steps.add(new Step(name + "-ground", 32, () -> {}));
            steps.add(new Step(name + "-ground-shot", 6, () -> {
                DevAutoTest.shot(mc, name + "-settled");
                if (!limb.isHead()) DevGame.command(mc, "limb " + TARGET + " " + limb.id() + " restore");
                else if (subject != null && !subject.isDeadOrDying() && !subject.isRemoved()) DevAutoTest.fail("head loss did not kill");
            }));
            if (!limb.isHead()) steps.add(new Step(name + "-restore", 1, () -> {
                if (subject != null && !LimbPresence.isPresent(subject, limb)) DevAutoTest.fail("restore " + limb);
            }));
        }
        steps.add(new Step("warden-clear", 30, () -> {
            fr.nolimbsleft.client.corpse.Corpses.clear();
            fr.nolimbsleft.client.gore.Blood.clear();
            DevGame.command(mc, "kill @e[type=warden]");
            DevGame.command(mc, "kill @e[type=husk]");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "time set noon");
        }));
        steps.add(new Step("warden-grab", 24, () -> {
            DevGame.command(mc, "tp @s 240.5 -60 100.5 0 10");
            summon(mc, "240.5 -60 102.15");
        }));
        steps.add(new Step("warden-hold", 20, () -> {
            subject = null;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof Warden w && w.isAlive() && mc.level.getEntity(w.getId()) == w) subject = w;
            }
            if (subject == null) DevAutoTest.fail("no living Warden to grab");
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("Warden grabbed", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step("warden-tear", 14, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(new Vec3(247, -57.5, 101), new Vec3(240, -58, 101));
            if (subject == null || !GrabClient.isHeld(subject)) DevAutoTest.fail("unexpected grab target");
            GrabClient.tear(Limb.LEFT_ARM);
        }));
        steps.add(new Step("warden-pull", 25, () -> {
            DevAutoTest.shot(mc, "warden-pull");
            DevAutoTest.waitUntil("arm off Warden", 45, () -> subject != null && !LimbPresence.isPresent(subject, Limb.LEFT_ARM));
        }));
        steps.add(new Step("warden-decapitate", 40, () -> {
            DevAutoTest.shot(mc, "warden-grabbed");
            GrabClient.tear(Limb.HEAD);
        }));
        steps.add(new Step("warden-head-held", 12, () -> {
            DevAutoTest.shot(mc, "warden-head-held");
            DevAutoTest.waitUntil("grab released after decapitation", 110, () -> GrabClient.timing(mc.player) == null);
        }));
        steps.add(new Step("warden-after-grab", 35, () -> {
            if (subject != null && !subject.isDeadOrDying() && !subject.isRemoved()) DevAutoTest.fail("grabbed Warden survived head loss");
            fr.nolimbsleft.client.corpse.Corpses.clear();
            fr.nolimbsleft.client.gore.Blood.clear();
            DevGame.command(mc, "kill @e[type=warden]");
        }));
        steps.add(new Step("warden-clean-arena", 12, () -> {
            fr.nolimbsleft.client.corpse.Corpses.clear();
            fr.nolimbsleft.client.gore.Blood.clear();
            DevGame.command(mc, "kill @e[type=item]");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
        }));
        SplitSteps.split(steps, mc, "warden-split", () -> summon(mc, "240.5 -60 101.65"), "warden", false);
        steps.add(new Step("warden-legs", 20, () -> {
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, "tp @s 215.5 -60 94.5 0 0");
            summon(mc, "215.5 -60 100.5");
        }));
        steps.add(new Step("warden-legs-remove", 25, () -> {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof Warden w && w.isAlive() && w.distanceToSqr(215.5, -60, 100.5) < 0.1) subject = w;
            }
            DevGame.command(mc, "limb " + TARGET + " right_leg remove");
            DevGame.command(mc, "limb " + TARGET + " left_leg remove");
        }));
        steps.add(new Step("warden-legs-check", 8, () -> {
            if (subject == null || LimbPresence.isPresent(subject, Limb.RIGHT_LEG) || LimbPresence.isPresent(subject, Limb.LEFT_LEG)) {
                DevAutoTest.fail("both legs missing together");
            }
            DevAutoTest.shot(mc, "warden-legless");
            DevGame.command(mc, "limb " + TARGET + " all restore");
        }));
        steps.add(new Step("warden-legs-restored", 20, () -> {
            if (subject == null || !LimbPresence.missing(subject).isEmpty()) DevAutoTest.fail("all restore");
            DevGame.command(mc, "kill @e[type=warden]");
        }));
        combat(steps, mc);
        return steps;
    }

    /** Use vanilla AI in an empty arena. An airborne target can only be hit by a sonic boom. */
    private static void combat(List<Step> steps, Minecraft mc) {
        String attacker = "@e[type=warden,sort=nearest,limit=1]";
        String cow = "@e[type=cow,sort=nearest,limit=1]";
        steps.add(new Step("warden-ai", 30, () -> {
            DevGame.command(mc, "tp @s 180.5 -60 90.5 0 -12");
            DevGame.command(mc, "summon warden 180.5 -60 100.5");
        }));
        steps.add(new Step("warden-vibration", 2, () -> {
            subject = null;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof Warden w && w.isAlive() && !w.isRemoved() && w.getX() < 200) subject = w;
            }
            if (subject == null) {
                DevAutoTest.fail("AI Warden did not spawn");
                return;
            }
            var server = mc.getSingleplayerServer();
            var id = subject.getUUID();
            server.execute(() -> {
                if (server.overworld().getEntity(id) instanceof Warden w) {
                    server.overworld().gameEvent(null, GameEvent.STEP, w.position().add(3, 0, 0));
                }
            });
            DevAutoTest.waitUntil("tendrils responding to a step", 45, () -> subject.getTendrilAnimation(1) > 0);
        }));
        steps.add(new Step("warden-range", 10, () -> {
            DevGame.command(mc, "limb " + attacker + " left_arm remove");
            DevGame.command(mc, "summon cow 185.5 -53 100.5 {NoAI:1b,NoGravity:1b}");
        }));
        steps.add(new Step("warden-anger", 2, () -> {
            target = liveCow(mc);
            if (target == null || subject == null || LimbPresence.isPresent(subject, Limb.LEFT_ARM)) DevAutoTest.fail("ranged setup");
            DevGame.command(mc, "damage " + attacker + " 1 minecraft:mob_attack by " + cow);
            DevAutoTest.waitUntil("one-armed Warden angry", 70, () -> subject != null && subject.getClientAngerLevel() > 0);
        }));
        steps.add(new Step("warden-sonic", 25, () ->
                DevAutoTest.waitUntil("airborne cow hit by Warden", 280, () -> target != null && (target.hurtTime > 0 || target.isDeadOrDying()))));
        steps.add(new Step("warden-melee", 15, () -> {
            DevGame.command(mc, "kill @e[type=cow]");
            DevGame.command(mc, "limb " + attacker + " all restore");
            DevGame.command(mc, "execute at " + attacker + " run summon cow ~3 ~ ~ {NoAI:1b}");
        }));
        steps.add(new Step("warden-melee-hit", 10, () -> {
            target = liveCow(mc);
            DevGame.command(mc, "damage " + attacker + " 1 minecraft:mob_attack by " + cow);
            DevAutoTest.waitUntil("ground cow hit in melee range", 180, () -> subject != null && target != null
                    && (target.hurtTime > 0 || target.isDeadOrDying()) && subject.distanceToSqr(target) < 16);
        }));
    }

    private static Cow liveCow(Minecraft mc) {
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Cow cow && cow.isAlive()) return cow;
        return null;
    }

    private static void summon(Minecraft mc, String coords) {
        DevGame.command(mc, "summon warden " + coords + " {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Tags:[wr_test]}");
    }

    private static void checkModel(Warden warden) {
        BodyShape shape = BodyLooks.drawnShape(warden.getUUID());
        if (shape == null || !BodyLooks.of(warden.getUUID()).texture().getPath().endsWith("warden/warden.png")) {
            DevAutoTest.fail("missing baked Warden or wrong texture");
            return;
        }
        if (shape.head().minY() != -16 || shape.crown() != -25 || shape.torsoHalfWidth() != 9) DevAutoTest.fail("head, tendrils or torso");
        for (Limb limb : Limb.values()) {
            if (shape.pivot(limb).distance(WardenBody.pivot(limb)) > 0.001) DevAutoTest.fail("wrong pivot " + limb);
            if (limb.isHead()) continue;
            BodyShape.LimbBox box = shape.limb(limb);
            if (box.bottom() != (limb.isArm() ? 28 : 13) || box.tearY(limb) != LimbBuild.WARDEN.tearY(limb)) DevAutoTest.fail("wrong box " + limb);
        }
    }

    private static void checkPiece(Minecraft mc, LivingEntity owner, Limb limb, LimbBuild build) {
        int count = 0;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb piece && piece.owner().equals(owner.getUUID()) && piece.limb() == limb) {
                if (piece.build() != build) DevAutoTest.fail("wrong build for " + limb);
                count++;
            }
        }
        if (count != 1) DevAutoTest.fail("expected one " + limb + " got " + count);
    }
}
