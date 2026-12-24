package fr.nolimbsleft.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The ground shaking under the local player as something heavy comes down near them (an iron golem, a part of one): their view rolls
 * and settles ({@code mixin.client.GameRendererMixin}), the less the further away. Game thread only.
 */
public final class Quake {

    private static final float ROLL = 1.7F;
    private static final double FELT_WITHIN = 14.0;
    private static final float DAMPING_TICKS = 3.2F;
    private static final float PERIOD_TICKS = 3.6F;
    private static final float OVER_AFTER = 18.0F;

    private static long ticks;
    private static float strength;
    private static long since;

    private Quake() {}

    /** Something hits the ground at {@code at}, {@code force} times as hard as a golem. */
    public static void shake(Vec3 at, float force) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float felt = force * (float) Math.max(0.0, 1.0 - at.distanceTo(mc.player.position()) / FELT_WITHIN);
        if (felt <= Math.abs(swing(ticks))) return;
        strength = felt;
        since = ticks;
    }

    public static void tick(Minecraft mc) {
        if (!mc.isPaused()) ticks++;
    }

    /** The view's roll (degrees). */
    public static float roll(float partialTick) {
        return ROLL * swing(ticks + partialTick);
    }

    private static float swing(float now) {
        float t = now - since;
        if (strength == 0.0F || t < 0.0F || t > OVER_AFTER) return 0.0F;
        return strength * (float) Math.exp(-t / DAMPING_TICKS) * Mth.sin(Mth.TWO_PI * t / PERIOD_TICKS);
    }
}
