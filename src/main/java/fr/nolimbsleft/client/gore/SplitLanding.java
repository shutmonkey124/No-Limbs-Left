package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.limb.BodyKind;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.function.Function;

/** Half of a split body hitting the ground, all along: heavy, wet, blood thrown up from the cut. */
public final class SplitLanding {

    private SplitLanding() {}

    /**
     * The half {@code side} (1: the body's left, -1: its right) of a body of {@code kind} has landed; {@code place}: where a
     * point of the straight body now is, as this half has it (world); {@code top}: the top of its head (model pixels).
     */
    public static void play(Level level, float side, BodyKind kind, boolean gore, float top, Function<Vector3f, Vec3> place) {
        Vec3 at = place.apply(new Vector3f(0.0F, top + 9.0F, 0.0F));
        float pitch = side > 0.0F ? 0.5F : 0.56F;
        if (gore) {
            playAt(level, at, SoundEvents.MUD_FALL, 1.0F, pitch);
            playAt(level, at, SoundEvents.SLIME_SQUISH, 0.7F, pitch + 0.05F);
            playAt(level, at, SoundEvents.BONE_BLOCK_STEP, 0.5F, pitch + 0.1F);
            for (float y : new float[] {top + 4.0F, top + 11.0F, top + 17.0F}) {
                Vec3 from = place.apply(new Vector3f(-side * 0.3F, y, 0.0F));
                Vec3 out = place.apply(new Vector3f(-side * 4.0F, y - 2.0F, 0.0F)).subtract(from);
                Blood.burst(from, out, Vec3.ZERO, 4, y < top + 5.0F ? 0 : 1);
            }
        } else if (!kind.bleeds()) {
            playAt(level, at, SoundEvents.BONE_BLOCK_STEP, 0.90F, pitch + 0.1F);
        } else {
            playAt(level, at, SoundEvents.WOOL_HIT, 0.85F, pitch);
        }
    }

    private static void playAt(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }
}
