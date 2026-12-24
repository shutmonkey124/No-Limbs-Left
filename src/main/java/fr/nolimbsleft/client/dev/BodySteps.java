package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;

import java.util.ArrayList;
import java.util.List;

//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestSkin;
*///?} else {
import fr.nolimbsleft.client.dev.mc1.TestSkin;
//?}

/**
 * The first-person body's steps: the body seen from its own eyes looking ahead and down, with
 * items, crouching, walking and sprinting tick by tick, in armour, with the other kind of arms, and
 * the states where it must step aside (third person, its key, its setting, invisibility, spectator, swimming,
 * gliding) or come back (riding, respawn). Screenshots {@code body-*}.
 */
final class BodySteps {

    /** The direction the player faces (south), so that the screenshots compare. */
    private static final float YAW = 0.0F;
    /** An oak boat's entity type (one type per wood since 1.21.2). */
    //? if >=1.21.2 {
    /*private static final String BOAT = "minecraft:oak_boat";
    *///?} else {
    private static final String BOAT = "minecraft:boat";
    //?}

    private static String clientSettings = "";

    private BodySteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("body-setup", 40, () -> {
            DevGame.command(mc, "clear @s");
            DevGame.command(mc, "effect clear @s");
            mc.player.getAbilities().flying = false;
            // The screenshots show the world, not the commands' answers (in memory only, like the volume).
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            look(mc, 0.0F);
        }));
        steps.add(new Step("body-horizontal", 0, () -> {
            expectDrawn(true, "looking ahead");
            DevAutoTest.shot(mc, "body-horizontal");
        }));
        lookAndShoot(steps, mc, 45.0F, "body-down-45");
        lookAndShoot(steps, mc, 70.0F, "body-down-70");
        lookAndShoot(steps, mc, 90.0F, "body-down-90");

        steps.add(command(mc, "body-held-item", "item replace entity @s weapon.mainhand with minecraft:diamond_sword"));
        lookAndShoot(steps, mc, 70.0F, "body-held-item");
        steps.add(command(mc, "body-both-hands", "item replace entity @s weapon.offhand with minecraft:shield"));
        lookAndShoot(steps, mc, 70.0F, "body-both-hands");
        steps.add(command(mc, "body-empty-hands", "clear @s"));

        steps.add(new Step("body-crouch", 20, () -> {
            mc.options.keyShift.setDown(true);
            look(mc, 90.0F);
        }));
        steps.add(new Step("body-crouch-shot", 10, () -> {
            DevAutoTest.shot(mc, "body-crouch");
            mc.options.keyShift.setDown(false);
        }));

        steps.add(new Step("body-walk", 20, () -> {
            look(mc, 85.0F);
            mc.options.keyUp.setDown(true);
        }));
        for (int i = 1; i <= 4; i++) steps.add(tickShot(mc, "body-walk-" + i));
        steps.add(new Step("body-sprint", 30, () -> {
            // Speed V: twice the sprint.
            DevGame.command(mc, "effect give @s minecraft:speed 30 4 true");
            mc.options.keySprint.setDown(true);
        }));
        for (int i = 1; i <= 3; i++) steps.add(tickShot(mc, "body-sprint-" + i));
        steps.add(new Step("body-jump", 4, () -> mc.options.keyJump.setDown(true)));
        steps.add(tickShot(mc, "body-jump-1"));
        steps.add(tickShot(mc, "body-jump-2"));
        steps.add(new Step("body-stop", 30, () -> {
            release(mc.options.keyUp, mc.options.keySprint, mc.options.keyJump);
            DevGame.command(mc, "effect clear @s");
        }));

        steps.add(new Step("body-armor", 20, () -> {
            DevGame.command(mc, "item replace entity @s armor.head with minecraft:diamond_helmet");
            DevGame.command(mc, "item replace entity @s armor.chest with minecraft:iron_chestplate");
            DevGame.command(mc, "item replace entity @s armor.legs with minecraft:golden_leggings");
            DevGame.command(mc, "item replace entity @s armor.feet with minecraft:diamond_boots");
        }));
        lookAndShoot(steps, mc, 90.0F, "body-armor");
        lookAndShoot(steps, mc, 60.0F, "body-armor-60");
        steps.add(command(mc, "body-armor-off", "clear @s"));

        steps.add(new Step("body-slim-arms", 20, () -> {
            TestSkin.forceOtherArms(mc.player);
            look(mc, 80.0F);
        }));
        steps.add(new Step("body-slim-arms-shot", 0, () -> {
            DevAutoTest.shot(mc, "body-other-arms");
            TestSkin.clear();
        }));

        steps.add(new Step("body-third-person", 20, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            look(mc, 20.0F);
        }));
        steps.add(new Step("body-third-person-shot", 0, () -> {
            expectDrawn(false, "in third person (the vanilla model is drawn instead)");
            DevAutoTest.shot(mc, "body-third-person");
            DevAutoTest.press(KeyBindings.TOGGLE_BODY);
        }));
        steps.add(new Step("body-third-person-off", 20, () -> {}));
        steps.add(new Step("body-third-person-off-shot", 0, () -> {
            DevAutoTest.shot(mc, "body-third-person-off");
            DevAutoTest.press(KeyBindings.TOGGLE_BODY);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));

        steps.add(new Step("body-key-off", 20, () -> {
            look(mc, 90.0F);
            DevAutoTest.press(KeyBindings.TOGGLE_BODY);
        }));
        steps.add(new Step("body-key-off-shot", 20, () -> {
            if (BodyView.isEnabled()) DevAutoTest.fail("the body key did not switch the body off");
            expectDrawn(false, "switched off by its key");
            DevAutoTest.shot(mc, "body-key-off");
            DevAutoTest.press(KeyBindings.TOGGLE_BODY);
        }));
        steps.add(new Step("body-key-on", 0, () -> {
            if (!BodyView.isEnabled()) DevAutoTest.fail("the body key did not switch the body back on");
            expectDrawn(true, "switched back on by its key");
        }));
        settingSteps(steps, mc);

        hiddenWhile(steps, mc, "body-invisible", "effect give @s minecraft:invisibility 30 0 true", "effect clear @s", "invisible");
        hiddenWhile(steps, mc, "body-spectator", "gamemode spectator", "gamemode creative", "in spectator mode");

        steps.add(new Step("body-boat", 30, () -> {
            DevGame.command(mc, "summon " + BOAT + " ~ ~ ~2");
            DevGame.command(mc, "ride @s mount @e[type=" + BOAT + ",limit=1,sort=nearest]");
        }));
        steps.add(new Step("body-boat-look", 20, () -> look(mc, 70.0F)));
        steps.add(new Step("body-boat-shot", 20, () -> {
            if (!mc.player.isPassenger()) DevAutoTest.fail("the player did not get into the boat");
            expectDrawn(true, "riding a boat");
            DevAutoTest.shot(mc, "body-boat");
            DevGame.command(mc, "ride @s dismount");
            DevGame.command(mc, "kill @e[type=" + BOAT + "]");
        }));

        steps.add(new Step("body-swim", 20, () -> {
            DevGame.command(mc, "fill ~-2 ~-3 ~2 ~2 ~-1 ~40 minecraft:water");
            DevGame.command(mc, "tp @s ~ ~-2 ~3");
            // Back from spectator mode the player may still be flying, and would not swim.
            mc.player.getAbilities().flying = false;
            look(mc, 20.0F);
        }));
        steps.add(new Step("body-swim-go", 30, () -> {
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
        }));
        steps.add(new Step("body-swim-shot", 0, () -> {
            if (!mc.player.isSwimming()) DevAutoTest.fail("the player is not swimming");
            expectDrawn(false, "swimming");
            DevAutoTest.shot(mc, "body-swimming");
            release(mc.options.keyUp, mc.options.keySprint);
            DevGame.command(mc, "tp @s ~ -60 ~-45");
        }));

        steps.add(new Step("body-glide", 15, () -> {
            DevGame.command(mc, "gamemode survival");
            DevGame.command(mc, "item replace entity @s armor.chest with minecraft:elytra");
            DevGame.command(mc, "tp @s ~ ~40 ~");
            look(mc, 30.0F);
        }));
        steps.add(new Step("body-glide-jump", 1, () -> mc.options.keyJump.setDown(true)));
        steps.add(new Step("body-glide-go", 15, () -> mc.options.keyJump.setDown(false)));
        steps.add(new Step("body-glide-shot", 0, () -> {
            if (!mc.player.isFallFlying()) DevAutoTest.fail("the player is not gliding");
            expectDrawn(false, "gliding");
            DevAutoTest.shot(mc, "body-gliding");
            DevGame.command(mc, "gamemode creative");
            DevGame.command(mc, "clear @s");
            DevGame.command(mc, "tp @s ~ -60 ~");
        }));

        steps.add(new Step("body-respawn", 60, () -> {
            DevGame.gameRule(mc, "doImmediateRespawn", true);
            DevGame.command(mc, "kill @s");
        }));
        steps.add(new Step("body-respawn-look", 20, () -> look(mc, 90.0F)));
        steps.add(new Step("body-respawn-shot", 0, () -> {
            expectDrawn(true, "after respawning");
            DevAutoTest.shot(mc, "body-respawned");
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    /**
     * The client setting {@code first_person_body}: off, no body looking down; its key still shows it for
     * the session; the setting turned back on shows it again. The settings file is put back as it was.
     */
    private static void settingSteps(List<Step> steps, Minecraft mc) {
        steps.add(new Step("body-setting-off", 30, () -> {
            clientSettings = DismemberSteps.read(DismemberSteps.clientSettingsFile());
            if (!clientSettings.contains("first_person_body=true")) DevAutoTest.fail("no first_person_body=true in the client settings");
            DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings.replace("first_person_body=true", "first_person_body=false"));
            look(mc, 90.0F);
        }));
        steps.add(new Step("body-setting-off-shot", 0, () -> {
            if (BodyView.isEnabled()) DevAutoTest.fail("the body is still on after the settings file turned it off");
            expectDrawn(false, "turned off in the settings");
            DevAutoTest.shot(mc, "body-setting-off");
            DevAutoTest.press(KeyBindings.TOGGLE_BODY);
        }));
        steps.add(new Step("body-setting-off-key", 20, () -> {}));
        steps.add(new Step("body-setting-off-key-check", 0, () -> {
            expectDrawn(true, "shown by its key with the setting off");
            DevAutoTest.press(KeyBindings.TOGGLE_BODY);
        }));
        steps.add(new Step("body-setting-on", 30, () -> DismemberSteps.write(DismemberSteps.clientSettingsFile(), clientSettings)));
        steps.add(new Step("body-setting-on-shot", 0, () -> {
            if (!BodyView.isEnabled()) DevAutoTest.fail("the body is still off after the settings file turned it back on");
            expectDrawn(true, "turned back on in the settings");
            DevAutoTest.shot(mc, "body-setting-on");
        }));
    }

    /** Faces {@link #YAW}, {@code pitch} degrees down, body and head included (nothing left to interpolate). */
    private static void look(Minecraft mc, float pitch) {
        LocalPlayer player = mc.player;
        player.setYRot(YAW);
        player.yRotO = YAW;
        player.setXRot(pitch);
        player.xRotO = pitch;
        player.setYHeadRot(YAW);
        player.yHeadRotO = YAW;
        player.setYBodyRot(YAW);
        player.yBodyRotO = YAW;
        clearToasts(mc);
    }

    private static void lookAndShoot(List<Step> steps, Minecraft mc, float pitch, String shot) {
        steps.add(new Step(shot, 20, () -> look(mc, pitch)));
        steps.add(new Step(shot + "-shot", 0, () -> {
            expectDrawn(true, shot);
            DevAutoTest.shot(mc, shot);
        }));
    }

    /** A screenshot of the last frame, then one tick to the next. */
    private static Step tickShot(Minecraft mc, String shot) {
        return new Step(shot, 1, () -> {
            expectDrawn(true, shot);
            DevAutoTest.shot(mc, shot);
        });
    }

    private static Step command(Minecraft mc, String name, String command) {
        return new Step(name, 10, () -> DevGame.command(mc, command));
    }

    /** {@code on} puts the player in a state where the body must not be drawn, {@code off} takes it out. */
    private static void hiddenWhile(List<Step> steps, Minecraft mc, String name, String on, String off, String state) {
        steps.add(new Step(name, 20, () -> {
            DevGame.command(mc, on);
            look(mc, 90.0F);
        }));
        steps.add(new Step(name + "-shot", 20, () -> {
            expectDrawn(false, state);
            DevAutoTest.shot(mc, name);
            DevGame.command(mc, off);
        }));
        steps.add(new Step(name + "-back", 0, () -> expectDrawn(true, "back from " + state)));
    }

    /** Takes away the advancement toasts the armour brings, to keep them out of the next screenshots. */
    private static void clearToasts(Minecraft mc) {
        //? if >=26.1 {
        /*mc.gui.toastManager().clear();
        *///?} else {
        mc.getToasts().clear();
        //?}
    }

    private static void release(KeyMapping... keys) {
        for (KeyMapping key : keys) key.setDown(false);
    }

    private static void expectDrawn(boolean drawn, String when) {
        if (BodyView.isDrawn() != drawn) DevAutoTest.fail("the first-person body is " + (drawn ? "not " : "") + "drawn " + when);
    }
}
