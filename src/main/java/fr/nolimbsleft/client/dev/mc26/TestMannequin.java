package fr.nolimbsleft.client.dev.mc26;

import net.minecraft.client.Minecraft;

import java.util.Locale;

/**
 * The body the automatic test tears limbs and heads off (26.x): a vanilla mannequin, summoned by the
 * server, standing still in the air, facing north. Twin of {@code mc1.TestMannequin}.
 */
public final class TestMannequin {

    private TestMannequin() {}

    /** Stands a mannequin tagged {@code tag} at {@code x y z}. */
    public static void summon(Minecraft mc, double x, double y, double z, String tag) {
        mc.getConnection().sendCommand(String.format(Locale.ROOT,
                "summon minecraft:mannequin %.2f %.2f %.2f {NoGravity:1b,immovable:1b,Rotation:[180f,0f],Tags:[\"%s\"]}", x, y, z, tag));
    }

    /** Takes the mannequin tagged {@code tag} away. */
    public static void remove(Minecraft mc, String tag) {
        mc.getConnection().sendCommand("kill @e[type=minecraft:mannequin,tag=" + tag + "]");
    }
}
