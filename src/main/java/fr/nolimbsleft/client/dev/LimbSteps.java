package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.network.ModNetwork;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Limbs held by the server: {@code /limb} on the local player in the integrated server, and
 * what the client received ({@link LimbPresence}) after each change: the right arm, then both legs
 * (screenshots from the front and the back), every limb, all restored, and every limb back after a
 * respawn. Screenshots {@code limbs-*}.
 */
final class LimbSteps {

    /** Ticks for a command to reach the integrated server and its answer to come back. */
    private static final int ROUND_TRIP = 5;

    private static LocalPlayer beforeDeath;

    private LimbSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("limbs", ROUND_TRIP, () -> {
            if (!ModNetwork.serverHasMod()) DevAutoTest.fail("the integrated server does not have the mod");
            expectMissing(mc, EnumSet.noneOf(Limb.class), "before any command");
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            // Survival from here on, for the dismemberment and decapitation steps too: a player who cannot fly.
            DevGame.command(mc, "gamemode survival");
            DevGame.command(mc, "tp @s 130.5 -60 15.5 0 0");
            limb(mc, "right_arm", "remove");
        }));
        steps.add(new Step("limbs-right-arm", ROUND_TRIP, () -> {
            expectMissing(mc, EnumSet.of(Limb.RIGHT_ARM), "after removing the right arm");
            limb(mc, "right_leg", "remove");
            limb(mc, "left_leg", "remove");
        }));
        steps.add(new Step("limbs-arm-and-legs", 0, () ->
                expectMissing(mc, EnumSet.of(Limb.RIGHT_ARM, Limb.RIGHT_LEG, Limb.LEFT_LEG), "after removing both legs")));
        steps.add(new Step("limbs-arm-and-legs-front", 2, () -> {
            DevAutoTest.shot(mc, "limbs-right-arm-and-legs-front");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }));
        steps.add(new Step("limbs-arm-and-legs-back", ROUND_TRIP, () -> {
            DevAutoTest.shot(mc, "limbs-right-arm-and-legs-back");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            limb(mc, "all", "remove");
        }));
        steps.add(new Step("limbs-none", 0, () -> expectMissing(mc, Limb.limbs(), "after removing all limbs")));
        steps.add(new Step("limbs-none-shot", ROUND_TRIP, () -> {
            DevAutoTest.shot(mc, "limbs-none");
            limb(mc, "all", "restore");
        }));
        steps.add(new Step("limbs-restored", ROUND_TRIP, () -> {
            expectMissing(mc, EnumSet.noneOf(Limb.class), "after restoring all limbs");
            DevAutoTest.shot(mc, "limbs-restored");
            limb(mc, "left_arm", "remove");
        }));
        steps.add(new Step("limbs-respawn", 40, () -> {
            expectMissing(mc, EnumSet.of(Limb.LEFT_ARM), "after removing the left arm");
            beforeDeath = mc.player;
            DevGame.gameRule(mc, "doImmediateRespawn", true);
            DevGame.command(mc, "kill @s");
        }));
        steps.add(new Step("limbs-respawned", 0, () -> {
            if (mc.player == beforeDeath) DevAutoTest.fail("the player did not respawn");
            expectMissing(mc, EnumSet.noneOf(Limb.class), "after respawning");
            beforeDeath = null;
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    private static void limb(Minecraft mc, String limb, String action) {
        DevGame.command(mc, "limb @s " + limb + " " + action);
    }

    private static void expectMissing(Minecraft mc, Set<Limb> missing, String when) {
        Set<Limb> seen = EnumSet.noneOf(Limb.class);
        for (Limb limb : Limb.values()) if (!LimbPresence.isPresent(mc.player, limb)) seen.add(limb);
        DevAutoTest.log("limbs missing " + when + ": " + seen);
        if (!seen.equals(missing)) DevAutoTest.fail("limbs missing " + when + ": " + seen + ", expected " + missing);
    }
}
