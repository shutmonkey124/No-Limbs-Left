package fr.nolimbsleft.limb;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where a torn-off limb or head is and how it moves, at the end of a tick: what the server tells of a {@link SeveredLimb}, all its
 * {@link LimbRagdoll} needs to go on from there alike on every side. Not to be changed once made.
 *
 * @param place its elbow or knee, the middle of a head or of what does not bend (world)
 * @param turn its upper part's turn, from hanging straight down, the body's axes (+x its right, +y up, +z its back)
 * @param bend how far the lower part is turned from it about +x (radians): an elbow's is positive, a knee's negative
 * @param speed of its place (blocks per tick); {@code spin}: of its upper part (radians per tick, world); {@code bendSpeed}: radians per tick
 * @param asleep it lies still
 */
public record LimbState(Vector3d place, Quaterniond turn, double bend, Vector3d speed, Vector3d spin, double bendSpeed, boolean asleep) {

    /** How many numbers {@link #pack} makes of it. */
    public static final int LONGS = 4;

    private static final int WIDE_BITS = 37;
    private static final int HIGH_BITS = 24;
    /** Steps in a block: a place is right to a quarter of a millimetre. */
    private static final double PLACE_STEPS = 2048.0;
    private static final int TURN_BITS = 13;
    private static final double TURN_STEPS = 4095.0;
    private static final int SPEED_BITS = 13;
    private static final double SPEED_STEPS = 1300.0;
    private static final int SPIN_BITS = 13;
    private static final double SPIN_STEPS = 2000.0;
    private static final int BEND_BITS = 12;
    private static final double BEND_STEPS = 700.0;
    private static final int BEND_SPEED_BITS = 11;
    private static final double BEND_SPEED_STEPS = 250.0;

    /** Writes and reads numbers of so many bits one after another. */
    private static final class Bits {
        final long[] longs;
        int at;

        Bits(long[] longs) {
            this.longs = longs;
        }

        void put(double value, double steps, int bits) {
            long most = (1L << bits - 1) - 1;
            long whole = Math.max(-most, Math.min(most, Math.round(value * steps)));
            for (int i = 0; i < bits; i++, at++) if ((whole >> i & 1L) != 0L) longs[at >> 6] |= 1L << (at & 63);
        }

        double take(double steps, int bits) {
            long whole = 0L;
            for (int i = 0; i < bits; i++, at++) whole |= (longs[at >> 6] >>> (at & 63) & 1L) << i;
            return (whole << 64 - bits >> 64 - bits) / steps;
        }

        void put(Vector3d v, double steps, int bits) {
            put(v.x, steps, bits);
            put(v.y, steps, bits);
            put(v.z, steps, bits);
        }

        Vector3d takeVector(double steps, int bits) {
            return new Vector3d(take(steps, bits), take(steps, bits), take(steps, bits));
        }
    }

    public long[] pack() {
        Bits bits = new Bits(new long[LONGS]);
        // What a still one keeps comes first, nothing but zeros after it.
        bits.put(place.x, PLACE_STEPS, WIDE_BITS);
        bits.put(place.y, PLACE_STEPS, HIGH_BITS);
        bits.put(place.z, PLACE_STEPS, WIDE_BITS);
        bits.put(turn.x, TURN_STEPS, TURN_BITS);
        bits.put(turn.y, TURN_STEPS, TURN_BITS);
        bits.put(turn.z, TURN_STEPS, TURN_BITS);
        bits.put(turn.w, TURN_STEPS, TURN_BITS);
        bits.put(bend, BEND_STEPS, BEND_BITS);
        bits.put(asleep ? 1.0 : 0.0, 1.0, 2);
        if (asleep) return bits.longs;
        bits.put(speed, SPEED_STEPS, SPEED_BITS);
        bits.put(spin, SPIN_STEPS, SPIN_BITS);
        bits.put(bendSpeed, BEND_SPEED_STEPS, BEND_SPEED_BITS);
        return bits.longs;
    }

    /** What {@link #pack} was given, to its precision; null if these are none of its numbers. */
    public static LimbState unpack(long[] longs) {
        Bits bits = new Bits(longs);
        Vector3d place = new Vector3d(bits.take(PLACE_STEPS, WIDE_BITS), bits.take(PLACE_STEPS, HIGH_BITS), bits.take(PLACE_STEPS, WIDE_BITS));
        Quaterniond turn = new Quaterniond(bits.take(TURN_STEPS, TURN_BITS), bits.take(TURN_STEPS, TURN_BITS), bits.take(TURN_STEPS, TURN_BITS), bits.take(TURN_STEPS, TURN_BITS));
        if (turn.lengthSquared() < 0.5) return null;
        turn.normalize();
        double bend = bits.take(BEND_STEPS, BEND_BITS);
        boolean asleep = bits.take(1.0, 2) != 0.0;
        return new LimbState(place, turn, bend, bits.takeVector(SPEED_STEPS, SPEED_BITS), bits.takeVector(SPIN_STEPS, SPIN_BITS),
                bits.take(BEND_SPEED_STEPS, BEND_SPEED_BITS), asleep);
    }

    /** Whether it lies as {@code other} does, to {@code distance} (blocks) and {@code angle} (radians). */
    public boolean isNear(LimbState other, double distance, double angle) {
        double cosine = Math.min(1.0, Math.abs(turn.dot(other.turn)));
        return place.distanceSquared(other.place) <= distance * distance && 2.0 * Math.acos(cosine) <= angle && Math.abs(bend - other.bend) <= angle;
    }
}
