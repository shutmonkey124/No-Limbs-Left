package fr.nolimbsleft.grab;

import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A player hanging on to an iron golem's back: where on it they are, and how it bucks to be rid of them. Each side (the server, and
 * each client from when it heard of the grab) runs its own from the same numbers, once a tick, before the entities
 * move; both place the player from it ({@code mixin.EntityMixin}), so nobody is teleported, and the clients draw both bodies from
 * it ({@code client.grab.ClimbScene}).
 */
public final class Climb {

    private static final Map<Integer, Climb> ON_SERVER = new ConcurrentHashMap<>();
    private static final Map<Integer, Climb> ON_CLIENT = new ConcurrentHashMap<>();
    private static final double MODEL_ORIGIN_HEIGHT = 1.501;
    private static final double MODEL_SCALE = 0.9375;

    /** Picks how it bucks: the same on both sides. */
    private final float seed;
    /** Where the climber was, round the golem as it was turned: which way from its back (radians), how far and how high (blocks). */
    private final double fromAngle;
    private final double fromDistance;
    private final double fromHeight;
    /** How far under the ground its model's soles are (blocks): without legs, it is down on its hips. */
    private double sink;
    private int ticks;
    private int throwAt = ClimbTuning.HOLD_TICKS;
    @Nullable
    private Limb tearing;
    private boolean headless;
    private float phase;
    private float fury;
    private float roll;
    private float pitch;
    private float previousRoll;
    private float previousPitch;
    private final Vector3f place = new Vector3f(0.0F, ClimbTuning.FEET_Y, ClimbTuning.FEET_Z);
    private final Vector3f previousPlace = new Vector3f(place);

    private Climb(Entity golem, Vec3 climberFeet) {
        seed = (golem.getUUID().hashCode() & 0xFFFF) / 997.0F;
        Vec3 from = climberFeet.subtract(golem.position()).yRot((float) Math.toRadians(golem.getYRot()));
        // Turned back so: +z is its front.
        fromAngle = Math.atan2(from.x, -from.z);
        fromDistance = Math.sqrt(from.x * from.x + from.z * from.z);
        fromHeight = from.y;
    }

    /** A climber whose feet are at {@code climberFeet} gets on to {@code golem}. */
    public static Climb begin(Entity golem, Vec3 climberFeet) {
        Climb climb = new Climb(golem, climberFeet);
        side(golem).put(golem.getId(), climb);
        return climb;
    }

    /** The climb on {@code golem}, or null if nobody hangs on to it. */
    @Nullable
    public static Climb of(Entity golem) {
        return side(golem).get(golem.getId());
    }

    public static void end(Entity golem) {
        side(golem).remove(golem.getId());
    }

    /** The client leaves its world; or the server stops. */
    public static void clear(boolean client) {
        (client ? ON_CLIENT : ON_SERVER).clear();
    }

    private static Map<Integer, Climb> side(Entity entity) {
        return entity.level().isClientSide() ? ON_CLIENT : ON_SERVER;
    }

    // --- What happens to it ---

    /** The climber goes for {@code limb}; null: back to holding on. */
    public void tear(@Nullable Limb limb) {
        tearing = limb;
    }

    /** {@code limb} has just come off: the golem goes wild, or without its head, still. */
    public void torn(Limb limb) {
        throwAt = Math.min(throwAt, ticks + ClimbTuning.ENRAGED_TICKS);
        if (limb.isHead()) headless = true;
    }

    /** Whether it throws the climber off now: not in the middle of a tear. */
    public boolean isOver() {
        return ticks >= throwAt && tearing == null && !headless;
    }

    public boolean isTearing() {
        return tearing != null;
    }

    public boolean isHeadless() {
        return headless;
    }

    public int ticks() {
        return ticks;
    }

    /** Heard of once under way: the climber is on its back already. */
    public void settle() {
        ticks = ClimbTuning.LEAP_TICKS + 1;
    }

    /** The golem's model is {@code blocks} lower than it stands on both legs. */
    public void sink(double blocks) {
        sink = blocks;
    }

    public void tick() {
        ticks++;
        float wild = headless ? 0.0F : throwAt - ticks < ClimbTuning.WARNING_TICKS && tearing == null ? ClimbTuning.WILD_BUCK
                : Mth.lerp(0.5F, ClimbTuning.CALM_BUCK, ClimbTuning.WILD_BUCK) * (tearing == null ? 1.0F : ClimbTuning.TORN_SHARE);
        if (ticks < ClimbTuning.LEAP_TICKS && !headless) wild = ClimbTuning.CALM_BUCK;
        fury += (wild - fury) * ClimbTuning.FURY_FOLLOW;
        phase += Mth.TWO_PI / ClimbTuning.BUCK_PERIOD * (0.85F + 0.35F * fury / ClimbTuning.WILD_BUCK);
        previousRoll = roll;
        previousPitch = pitch;
        roll = fury * (0.75F * Mth.sin(0.62F * phase + seed) + 0.25F * Mth.sin(1.3F * phase));
        pitch = fury * (0.6F * Mth.sin(phase + 0.7F * seed) + 0.4F * Mth.sin(1.71F * phase + 1.0F));

        previousPlace.set(place);
        place.lerp(goal(), ClimbTuning.SHIFT);
    }

    /** Where the climber's soles go for what they do. */
    private Vector3f goal() {
        if (tearing == null) return new Vector3f(0.0F, ClimbTuning.FEET_Y, ClimbTuning.FEET_Z);
        float side = tearing.isRight() ? -1.0F : 1.0F;
        if (tearing.isHead()) return new Vector3f(0.0F, ClimbTuning.HEAD_FEET_Y, ClimbTuning.FEET_Z);
        return tearing.isArm() ? new Vector3f(side * ClimbTuning.ARM_FEET_X, ClimbTuning.ARM_FEET_Y, ClimbTuning.FEET_Z)
                : new Vector3f(side * ClimbTuning.LEG_FEET_X, ClimbTuning.LEG_FEET_Y, ClimbTuning.LEG_FEET_Z);
    }

    // --- Where everything is ---

    /** How the golem leans at {@code partialTick}, about its feet: roll, then pitch (degrees), as {@code client.grab.HeldFrame} turns it. */
    public float[] lean(float partialTick) {
        return new float[] {Mth.lerp(partialTick, previousRoll, roll), Mth.lerp(partialTick, previousPitch, pitch)};
    }

    /** Where the climber's soles are on it (its model pixels). */
    public Vector3f place(float partialTick) {
        return previousPlace.lerp(place, partialTick, new Vector3f());
    }

    /** How far the climber has got on to its back (0 to 1). */
    public float mounted(float partialTick) {
        float t = Mth.clamp((ticks - 1 + partialTick) / ClimbTuning.LEAP_TICKS, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** The climber's feet at the end of the tick, the golem placed as {@code golem}. */
    public Vec3 feet(BodyFrame golem) {
        Vector3f at = place(1.0F);
        float[] lean = lean(1.0F);
        Vector3f local = new Vector3f((float) (-at.x / 16.0 * MODEL_SCALE), (float) ((MODEL_ORIGIN_HEIGHT - at.y / 16.0) * MODEL_SCALE),
                (float) (at.z / 16.0 * MODEL_SCALE));
        new Matrix4f().rotateY((float) Math.toRadians(180.0 - golem.bodyYaw())).rotateZ((float) Math.toRadians(lean[0]))
                .rotateX((float) Math.toRadians(lean[1])).transformPosition(local);
        float scale = golem.scale();
        return onTheWay(golem, golem.feet().add(local.x * scale, local.y * scale - sink, local.z * scale), 1.0F);
    }

    /** Where a climber comes down, {@code y} high: behind a golem at {@code golem}, turned {@code yaw}. */
    public static Vec3 behind(Vec3 golem, float yaw, double y) {
        double turn = Math.toRadians(yaw);
        return new Vec3(golem.x + Math.sin(turn) * ClimbTuning.DROP_BEHIND, y, golem.z - Math.cos(turn) * ClimbTuning.DROP_BEHIND);
    }

    /** The climber on the way from where they were to {@code back} (world), on its back: round it, never through it. */
    public Vec3 onTheWay(BodyFrame golem, Vec3 back, float partialTick) {
        float share = mounted(partialTick);
        if (share >= 1.0F) return back;
        float yaw = (float) Math.toRadians(golem.bodyYaw());
        Vec3 to = back.subtract(golem.feet()).yRot(yaw);
        double angle = Mth.lerp(share, fromAngle, Math.atan2(to.x, -to.z));
        double aside = Math.sin(Math.PI * share);
        double wide = Math.abs(Math.sin(angle)) * ClimbTuning.LEAP_WIDE * aside;
        double distance = Mth.lerp(share, fromDistance, Math.sqrt(to.x * to.x + to.z * to.z)) + wide;
        double height = Mth.lerp(share, fromHeight, to.y) + ClimbTuning.LEAP_HIGH * aside;
        return golem.feet().add(new Vec3(Math.sin(angle) * distance, height, -Math.cos(angle) * distance).yRot(-yaw));
    }
}
