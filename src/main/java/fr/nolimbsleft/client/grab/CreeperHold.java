package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What is a creeper's own in a {@link GrabScene}: held by the sides of its body, which swells between the hands as its fuse burns
 * ({@code grab.HeldFuse}), it trembles harder and harder, its four feet paddling. Lengths in its model's pixels (y down), angles in degrees.
 */
final class CreeperHold {

    /** Between its soles in the model, what vanilla swells it from. */
    private static final float SOLES = 24.016F;
    /** Half its body's width, the thickness of half a hand beside it, and how high it is held. */
    private static final float HALF_WIDTH = 4.0F;
    private static final float HALF_HAND = 2.0F;
    static final float GRIP_Y = 11.0F;
    private static final float GRIP_DEPTH = 0.6F;
    /** Its feet paddle this far, each round this long (ticks), further about to explode; headless, they only twitch. */
    private static final float PADDLE = 22.0F;
    private static final float PADDLE_IN_PANIC = 12.0F;
    private static final float PADDLE_PERIOD = 8.0F;
    private static final float FOOT_SPREAD = 3.0F;
    /** About to explode, it shakes by so much (degrees, pixels), and the view of whoever holds it (degrees). */
    private static final float TREMBLE_DEGREES = 3.2F;
    private static final float TREMBLE_PIXELS = 0.6F;
    private static final float TREMBLE_VIEW = 0.5F;
    /** Let down to have its head torn off, its soles stay this far from the ground. */
    private static final float CLEAR_OF_GROUND = 0.6F;
    /** And with arms of normal length, it is let down only by so much until its head is off. */
    private static final float HEAD_ON_DROP = 2.0F;

    /** How far its fuse has burnt (0 to 1), and how many times its own width and height it is drawn. */
    private final float burnt;
    private final float wide;
    private final float tall;

    private CreeperHold(float swelling) {
        burnt = Mth.clamp(swelling, 0.0F, 1.0F);
        // As CreeperRenderer.scale.
        float wobble = 1.0F + Mth.sin(swelling * 100.0F) * swelling * 0.01F;
        float swollen = burnt * burnt * burnt * burnt;
        wide = (1.0F + swollen * 0.4F) * wobble;
        tall = (1.0F + swollen * 0.1F) / wobble;
    }

    /** {@code held} as a creeper; null if it is none. */
    @Nullable
    static CreeperHold of(@Nullable LivingEntity held, float partialTick) {
        return held instanceof Creeper creeper ? new CreeperHold(creeper.getSwelling(partialTick)) : null;
    }

    /** Where the grabber's {@code arm} holds its side. */
    Vector3f side(Limb arm) {
        // Facing it, the grabber's right hand holds its left side.
        float side = arm.isRight() ? 1.0F : -1.0F;
        return swollen(new Vector3f(0.0F, GRIP_Y, GRIP_DEPTH)).add(side * (HALF_WIDTH * wide + HALF_HAND), 0.0F, 0.0F);
    }

    /** {@code at}, on its model, where it is once swollen. */
    Vector3f swollen(Vector3f at) {
        return at.set(at.x * wide, SOLES - (SOLES - at.y) * tall, at.z * wide);
    }

    /** Adds its trembling at {@code now} to how far it is moved ({@code shift}) and tilted ({@code rollPitch}). */
    void tremble(Vector3f shift, float[] rollPitch, float now) {
        float hard = burnt * burnt;
        shift.add(GrabScene.wave(now, 1.3F) * TREMBLE_PIXELS * hard, GrabScene.wave(now, 1.9F) * 0.5F * TREMBLE_PIXELS * hard, GrabScene.wave(now, 2.2F) * TREMBLE_PIXELS * hard);
        rollPitch[0] += GrabScene.wave(now, 2.6F) * TREMBLE_DEGREES * hard;
        rollPitch[1] += GrabScene.wave(now, 2.1F) * 0.6F * TREMBLE_DEGREES * hard;
    }

    float viewRoll(float now) {
        return GrabScene.wave(now, 1.4F) * TREMBLE_VIEW * burnt * burnt;
    }

    /** Its feet at {@code time}, {@code struggle} times as hard as at rest, trailing its {@code tilt} (roll, pitch); {@code limp} (0 to 1): headless. */
    void paddle(Vector3f[] rotation, float time, float struggle, float[] tilt, float limp) {
        float reach = (PADDLE + PADDLE_IN_PANIC * burnt) * Mth.lerp(limp, Math.min(struggle, 1.4F), GrabAnimationTuning.LIMP_TWITCH);
        for (Limb foot : Limb.LIMBS) {
            // Diagonal ones together, as it walks.
            float phase = foot.isArm() == foot.isRight() ? 0.0F : 0.5F;
            float swing = reach * Mth.sin(Mth.TWO_PI * (time / PADDLE_PERIOD + phase));
            float side = foot.isRight() ? 1.0F : -1.0F;
            rotation[foot.ordinal()].set((swing + tilt[1] * GrabAnimationTuning.LEG_SWING_SHARE) * Mth.DEG_TO_RAD, 0.0F,
                    (side * FOOT_SPREAD - tilt[0] * GrabAnimationTuning.LEG_SWING_SHARE) * Mth.DEG_TO_RAD);
        }
    }

    /** Its feet kick out as its neck gives, and as its head comes off. */
    static void kick(Vector3f[] rotation, HeadTear tear) {
        float kick = GrabAnimationTuning.HEAVE_JERK * HeadTear.dampedSwing(tear.sinceGive(), GrabAnimationTuning.GIVE_RECOIL_PERIOD) * Mth.DEG_TO_RAD;
        for (Limb foot : Limb.LIMBS) rotation[foot.ordinal()].x += foot.isArm() ? -kick : kick;
    }

    /**
     * How far it is let down (model pixels) when a taller body would be by {@code drop}: its feet stay off the ground, and with arms of
     * normal length its head, still on, above the grabber's eyes.
     */
    static float drop(float drop) {
        float room = (float) GrabGeometry.holdHeight(BodyPlan.CREEPER) * 16.0F - CLEAR_OF_GROUND;
        if (GrabGeometry.longArms()) return Math.min(drop, room);
        float headOn = GrabTuning.SHORT_HEAD_SNAP_DROP;
        if (drop <= headOn) return HEAD_ON_DROP * drop / headOn;
        return Mth.lerp((drop - headOn) / (GrabTuning.SHORT_HEAD_HELD_DROP - headOn), HEAD_ON_DROP, room);
    }
}
