package fr.nolimbsleft.client.handicap;

import fr.nolimbsleft.api.client.ClientLimbHooks;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.HandicapTuning;
import fr.nolimbsleft.limb.Handicaps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The missing limbs' {@link Handicaps} applied to vanilla's movement of the local player (the client
 * decides where its player goes; the server follows). Called by {@code mixin.client.LivingEntityMixin}
 * where {@code LivingEntity.aiStep} jumps and travels, and where the travel moves the player:
 * <ul>
 *   <li>one leg: the movement keys are scaled so that the hops go at {@link Handicaps#groundSpeedFactor} of
 *       the usual speed, every landing with a key held relaunches a hop, and a jump is weaker, needs a fresh press and gets no
 *       sprint boost;</li>
 *   <li>no legs: vanilla crawls already (the pose comes from {@code limb.Crawling}); the keys can no
 *       longer bring the speed past {@link Handicaps#crawlSpeed}, and there is no jump;</li>
 *   <li>no limbs: the keys do nothing and the body turns with the camera.</li>
 * </ul>
 * Vanilla is left alone with every leg, while another mod moves the player
 * ({@link ClientLimbHooks#isMovementOwned}), and wherever legs do not carry it: flying, swimming, riding,
 * gliding, on a ladder, levitating. A push from outside slides and stops as usual.
 */
public final class HandicapMovement {

    /** Below this length (squared) the movement keys give no direction. */
    private static final double NO_INPUT = 1.0E-7;

    /** The jump key has been held since the last one-legged jump: no other until it is pressed again. */
    private static boolean jumpHeld;
    /** The horizontal speed the current travel may not go past, or a negative value for no limit. */
    private static double speedLimit = -1;

    private HandicapMovement() {}

    /** Before {@code travel}: what is left of the movement keys {@code input}. */
    public static Vec3 beforeTravel(LivingEntity entity, Vec3 input, boolean jumping) {
        speedLimit = -1;
        if (!(entity instanceof LocalPlayer player) || !applies(player)) return input;
        if (!jumping) jumpHeld = false;
        Handicaps handicaps = handicaps(player);
        if (!handicaps.changesMovement()) return input;
        if (!handicaps.canMove()) {
            player.setYBodyRot(player.getYRot());
            return Vec3.ZERO;
        }
        if (handicaps.isCrawling()) {
            Vec3 motion = player.getDeltaMovement();
            // The keys may not add speed past the crawl's; whatever is faster already (a push) only slows down.
            speedLimit = Math.max(handicaps.crawlSpeed(), Math.sqrt(motion.x * motion.x + motion.z * motion.z));
            return input;
        }
        boolean keys = input.x * input.x + input.z * input.z > NO_INPUT;
        if (handicaps.isHopping() && keys && player.onGround()) {
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, Math.max(motion.y, HandicapTuning.HOP_VELOCITY), motion.z);
        }
        return input.scale(handicaps.groundSpeedFactor() / (handicaps.isHopping() ? HandicapTuning.VANILLA_HOP_SPEED_SHARE : 1));
    }

    /** After {@code travel}. */
    public static void afterTravel() {
        speedLimit = -1;
    }

    /**
     * The move {@code travel} makes the player take this tick ({@code movement}, its velocity), held to the
     * crawl's speed. The velocity is held too, so that it does not build up past what the player moves.
     */
    public static Vec3 limitMove(LivingEntity entity, Vec3 movement) {
        if (speedLimit < 0 || !(entity instanceof LocalPlayer)) return movement;
        double speed = Math.sqrt(movement.x * movement.x + movement.z * movement.z);
        if (speed <= speedLimit) return movement;
        double kept = speedLimit / speed;
        Vec3 limited = new Vec3(movement.x * kept, movement.y, movement.z * kept);
        entity.setDeltaMovement(limited);
        return limited;
    }

    /** In place of vanilla's {@code jumpFromGround} ({@code vanillaJump}), as the legs left allow. */
    public static void jump(LivingEntity entity, Runnable vanillaJump) {
        if (!(entity instanceof LocalPlayer player) || !applies(player)) {
            vanillaJump.run();
            return;
        }
        Handicaps handicaps = handicaps(player);
        if (!handicaps.canJump()) return;
        if (handicaps.canChainJumps()) {
            vanillaJump.run();
            return;
        }
        if (jumpHeld) return;
        jumpHeld = true;
        Vec3 before = player.getDeltaMovement();
        vanillaJump.run();
        double up = player.getDeltaMovement().y * handicaps.jumpFactor();
        player.setDeltaMovement(before.x, Math.max(before.y, up), before.z);
    }

    private static boolean applies(LocalPlayer player) {
        return player == Minecraft.getInstance().player && !ClientLimbHooks.isMovementOwned(player)
                && !player.getAbilities().flying && !player.isPassenger() && !player.isFallFlying() && !player.isSpectator()
                && !player.isInWater() && !player.isInLava() && !player.onClimbable() && !player.hasEffect(MobEffects.LEVITATION);
    }

    private static Handicaps handicaps(LocalPlayer player) {
        return Handicaps.of(limb -> LimbPresence.isPresent(player, limb));
    }
}
