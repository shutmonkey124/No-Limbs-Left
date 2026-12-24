package fr.nolimbsleft.grab;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;

/**
 * The fuse of a creeper, on both sides ({@code mixin.CreeperMixin}): held by a grabber it burns much slower than vanilla's, in shares
 * of vanilla's own count, which follows it; put out, it goes back down faster. Which way it goes is the server's to
 * say, by vanilla's synced swelling direction ({@code server.Grabs}); each side counts for itself, as in vanilla, and only the server explodes.
 */
public final class HeldFuse {

    /** A creeper with its fuse. */
    public interface Holder {
        HeldFuse nolimbsleft$fuse();
    }

    /** How far it has burnt, in vanilla's count, and a tick ago. */
    private float burnt;
    private float before;
    /** How fast it burns while held; not a number until it is lit there. */
    private float speed = Float.NaN;

    /** Whether {@code creeper} is in a grabber's hands: only a grab mounts one on a player. */
    public static boolean isHeld(Creeper creeper) {
        return creeper.getVehicle() instanceof Player;
    }

    /**
     * One tick. Vanilla's count is at {@code count} of {@code whole} and about to go {@code way} (1: burning, -1: going out); returns how
     * far it goes instead.
     */
    public int tick(int count, int whole, int way, boolean held) {
        // Changed by something else (a fall): from there.
        if (Math.abs(burnt - count) >= 1.0F) burnt = count;
        before = burnt;
        if (!held) {
            speed = Float.NaN;
            burnt = Mth.clamp(burnt + way, 0.0F, whole);
            return way;
        }
        if (way > 0) {
            if (Float.isNaN(speed)) speed = Math.max(0.0F, whole - 1 - burnt) / Mth.lerp(Mth.clamp(burnt / whole, 0.0F, 1.0F), GrabTuning.FUSE_TICKS, GrabTuning.LIT_FUSE_TICKS);
            burnt = Math.min(whole, burnt + speed);
        } else {
            burnt = Math.max(0.0F, burnt - GrabTuning.FUSE_OUT_SPEED);
        }
        return Mth.ceil(burnt) - count;
    }

    /** How far it has burnt at {@code partialTick}, in vanilla's count. */
    public float burnt(float partialTick) {
        return Mth.lerp(partialTick, before, burnt);
    }
}
