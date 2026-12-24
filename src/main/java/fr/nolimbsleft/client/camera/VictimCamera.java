package fr.nolimbsleft.client.camera;

import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The view of a player whose head is being torn off, or who is being split in half: when the tear begins
 * ({@link GrabClient#isTearingHead}, {@link GrabClient#isBeingSplit}),
 * their camera leaves their eyes for a place beside the two bodies, from the grabber's side, and watches the
 * scene to its end; it stays through the death (the eyes are gone) until the player respawns. It comes back
 * to the eyes, and to the view the player had (first or third person), if the grab ends with the head still
 * on, or the scene ends and the player lives on; at once on respawning or leaving the world. Meanwhile the
 * player cannot turn the view, and the game is kept in a detached view so that their own body is drawn.
 *
 * <p>It comes closer while a neck tears, and back out as the head goes up. The camera follows the pair (the middle of the grabber's and the victim's eyes, turning with the
 * grabber), keeps out of the blocks as vanilla's third person does (pulled in towards the scene), and stays
 * where it was once the hold is over. Decides each tick ({@link #tick}, from {@code ClientEvents}); the
 * frame's place is applied by {@code mixin.client.mcX.camera.CameraMixin}. Game thread only.
 */
public final class VictimCamera {

    /** Where the camera is this frame and where it looks (degrees, as an entity's yaw and pitch). */
    public record Shot(Vec3 position, float yaw, float pitch) {}

    private enum Phase { OFF, WATCHING, LEAVING }

    private static Phase phase = Phase.OFF;
    @Nullable
    private static LocalPlayer subject;
    private static CameraType previousType = CameraType.FIRST_PERSON;
    /** Ticks since it began, since it began to leave, and since the scene ended without the player dying. */
    private static int ticks;
    private static int leavingTicks;
    private static int sceneOverTicks;
    /** How far it had come out of the eyes when it began to leave. */
    private static float blendAtLeaving;
    /** Which side of the grabber it watches from: 1 their right, -1 their left. */
    private static int side;
    /** The pair's facing (the grabber's, followed slowly), and what the camera looks at, at the last two ticks. */
    private static float yaw;
    private static float yawO;
    private static Vec3 target = Vec3.ZERO;
    private static Vec3 targetO = Vec3.ZERO;

    private VictimCamera() {}

    /** The end of a client tick. */
    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (phase == Phase.OFF) {
            if (player != null && player.isAlive() && dying(player) && player.getVehicle() != null) start(mc, player);
            return;
        }
        // Respawning makes a new player; leaving the world takes it away.
        if (player != subject || mc.level == null) {
            stop(mc);
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        follow(player);
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (phase == Phase.LEAVING) {
            if (++leavingTicks >= CameraTuning.TRANSITION_TICKS) stop(mc);
            return;
        }
        if (player.isDeadOrDying() || dying(player)) {
            sceneOverTicks = 0;
            return;
        }
        // Out of the scene, alive: with the head on and whole, the grab was let go first; else the death is on its way.
        if (LimbPresence.isPresent(player, Limb.HEAD) && !SplitRemains.hides(player) || ++sceneOverTicks > CameraTuning.DEATH_WAIT_TICKS) leave();
    }

    /** Whether a grab {@code player} is held in is killing them: their head torn off, or split in half. */
    private static boolean dying(LocalPlayer player) {
        return GrabClient.isTearingHead(player) || GrabClient.isBeingSplit(player);
    }

    /** Is the camera away from the player's eyes (the player cannot turn the view)? */
    public static boolean isActive() {
        return phase != Phase.OFF;
    }

    /** The camera of this frame for {@code viewer}, or null when the game's own goes. */
    @Nullable
    public static Shot shot(Entity viewer, float partialTick) {
        if (phase == Phase.OFF || viewer != subject) return null;
        float close = GrabClient.headCloseness(viewer, partialTick);
        Vec3 aim = targetO.lerp(target, partialTick).subtract(0.0, CameraTuning.CLOSE_LOWER * close, 0.0);
        Vec3 away = direction(Mth.rotLerp(partialTick, yawO, yaw), side);
        Vec3 place = aim.add(away.scale(Math.min(room(viewer.level(), viewer, aim, away), CameraTuning.DISTANCE * (1.0 - CameraTuning.CLOSER * close))));
        Vec3 look = aim.subtract(place);
        float placeYaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float placePitch = (float) Math.toDegrees(-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)));

        float blend = phase == Phase.LEAVING
                ? blendAtLeaving * (1.0F - ease((leavingTicks + partialTick) / CameraTuning.TRANSITION_TICKS))
                : ease((ticks + partialTick) / CameraTuning.TRANSITION_TICKS);
        if (blend >= 1.0F) return new Shot(place, placeYaw, placePitch);
        Vec3 eye = viewer.getEyePosition(partialTick);
        Vec3 out = place.subtract(eye);
        Vec3 from = eye.add(out.normalize().scale(Math.min(CameraTuning.HEAD_CLEARANCE, out.length())));
        return new Shot(from.lerp(place, blend), Mth.rotLerp(blend, viewer.getViewYRot(partialTick), placeYaw),
                Mth.lerp(blend, viewer.getViewXRot(partialTick), placePitch));
    }

    private static void start(Minecraft mc, LocalPlayer player) {
        subject = player;
        previousType = mc.options.getCameraType();
        phase = Phase.WATCHING;
        ticks = 0;
        sceneOverTicks = 0;
        Entity grabber = player.getVehicle();
        yaw = yawO = grabber.getYRot();
        target = targetO = aim(grabber, player);
        // The side with more room; when both have enough, the one the grabber's tearing arm is not in the way on (their right, for a split).
        double right = room(player.level(), player, target, direction(yaw, 1));
        double left = room(player.level(), player, target, direction(yaw, -1));
        int clear = GrabClient.tearingHand(player) == Limb.RIGHT_ARM ? -1 : 1;
        side = Math.min(right, left) >= CameraTuning.DISTANCE ? clear : right >= left ? 1 : -1;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    /** Follows the pair while the player is held; stays where it was afterwards. */
    private static void follow(LocalPlayer player) {
        yawO = yaw;
        targetO = target;
        Entity grabber = player.getVehicle();
        if (grabber == null || !GrabClient.isHeld(player)) return;
        yaw = Mth.rotLerp(CameraTuning.FOLLOW_TURN, yaw, grabber.getYRot());
        target = aim(grabber, player);
    }

    private static void leave() {
        blendAtLeaving = ease((float) ticks / CameraTuning.TRANSITION_TICKS);
        phase = Phase.LEAVING;
        leavingTicks = 0;
    }

    private static void stop(Minecraft mc) {
        if (phase != Phase.OFF) mc.options.setCameraType(previousType);
        phase = Phase.OFF;
        subject = null;
    }

    /** Leaving the world. */
    public static void clear() {
        stop(Minecraft.getInstance());
    }

    /** Between the two players' eyes, a little higher (the head goes up). */
    private static Vec3 aim(Entity grabber, Entity victim) {
        return grabber.getEyePosition().add(victim.getEyePosition()).scale(0.5).add(0.0, CameraTuning.TARGET_RAISE, 0.0);
    }

    /** From the scene towards the camera on {@code side}, for the pair facing {@code facing} (the grabber's yaw). */
    private static Vec3 direction(float facing, int side) {
        double turn = Math.toRadians(facing + side * (90.0 + CameraTuning.SIDE_ANGLE));
        double up = Math.toRadians(CameraTuning.ELEVATION);
        // As an entity's facing: yaw 0 faces +z, a quarter turn more faces the right-hand side.
        Vec3 horizontal = new Vec3(-Math.sin(turn), 0.0, Math.cos(turn));
        return horizontal.scale(Math.cos(up)).add(0.0, Math.sin(up), 0.0).normalize();
    }

    /**
     * How far from {@code from} the camera can go along {@code direction}, at most {@link CameraTuning#DISTANCE}:
     * as vanilla's third person, eight rays from the corners of a small box, so that no block face comes
     * nearer than the near plane.
     */
    private static double room(Level level, Entity viewer, Vec3 from, Vec3 direction) {
        double distance = CameraTuning.DISTANCE;
        double margin = CameraTuning.WALL_MARGIN;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 start = from.add(((corner & 1) * 2 - 1) * margin, ((corner >> 1 & 1) * 2 - 1) * margin, ((corner >> 2 & 1) * 2 - 1) * margin);
            Vec3 end = start.add(direction.scale(CameraTuning.DISTANCE + margin));
            HitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) distance = Math.min(distance, hit.getLocation().distanceTo(start) - margin);
        }
        return Math.max(distance, 0.0);
    }

    private static float ease(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
