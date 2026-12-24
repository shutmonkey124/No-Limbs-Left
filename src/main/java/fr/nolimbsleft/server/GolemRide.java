package fr.nolimbsleft.server;

import fr.nolimbsleft.grab.Climb;
import fr.nolimbsleft.grab.ClimbTuning;
import fr.nolimbsleft.limb.GolemBody;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * An iron golem with a player hanging on to its back (server), for {@link Grabs}: it thinks of nothing but being rid of them. It
 * staggers about, turning one way then another, looking for them over its shoulders, clear of drops and lava; and in
 * the end throws them off ({@link Climb#isOver}). Then it is after them, as after anyone who hit it: but not one a player
 * built, which vanilla never turns on players.
 */
final class GolemRide {

    /** It looks this far ahead for a drop, this deep (blocks). */
    private static final double LOOK_AHEAD = 1.3;
    private static final double DEEPEST_STEP = 1.2;

    private final Mob golem;
    private final ServerPlayer climber;
    private final Climb climb;
    private float turn;
    private float turnGoal;
    private int turnTicks;

    GolemRide(Mob golem, ServerPlayer climber) {
        this.golem = golem;
        this.climber = climber;
        climb = Climb.begin(golem, climber.position());
        turnGoal = golem.getRandom().nextBoolean() ? ClimbTuning.TURN_SPEED : -ClimbTuning.TURN_SPEED;
    }

    Climb climb() {
        return climb;
    }

    /** The climber gets on: rides it. */
    boolean mount() {
        golem.getNavigation().stop();
        golem.setTarget(null);
        //? if >=26.1 {
        /*return climber.startRiding(golem, true, false);
        *///?} else {
        return climber.startRiding(golem, true);
        //?}
    }

    /** One tick; false once it throws the climber off. */
    boolean tick() {
        climb.tick();
        Set<Limb> missing = EntityLimbs.missing(golem);
        boolean legless = missing.contains(Limb.RIGHT_LEG) && missing.contains(Limb.LEFT_LEG);
        climb.sink(legless ? GolemBody.LEGLESS_SINK * GolemBody.PIXEL * golem.getScale() : 0.0);
        if (climb.isOver()) return false;
        stagger(legless);
        climber.yBodyRot = golem.getYRot();
        return true;
    }

    private void stagger(boolean legless) {
        if (climb.isHeadless()) {
            golem.setSpeed(0.0F);
            return;
        }
        if (--turnTicks <= 0) {
            turnTicks = ClimbTuning.TURN_MIN_TICKS + golem.getRandom().nextInt(ClimbTuning.TURN_MORE_TICKS);
            turnGoal = -Math.signum(turnGoal) * ClimbTuning.TURN_SPEED * (0.4F + 0.6F * golem.getRandom().nextFloat());
        }
        boolean drop = !isSafeAhead();
        float wanted = climb.isTearing() || legless ? 0.35F * turnGoal : drop ? Math.signum(turnGoal) * ClimbTuning.TURN_SPEED : turnGoal;
        turn += (wanted - turn) * ClimbTuning.TURN_FOLLOW;
        float yaw = golem.getYRot() + turn;
        golem.setYRot(yaw);
        golem.yBodyRot = yaw;
        golem.setYHeadRot(yaw + ClimbTuning.LOOK_BACK * Mth.sin(Mth.TWO_PI * climb.ticks() / ClimbTuning.LOOK_PERIOD));
        double share = drop ? 0.0 : climb.isTearing() ? ClimbTuning.TORN_SPEED : ClimbTuning.STAGGER_SPEED;
        golem.setSpeed((float) (golem.getAttributeValue(Attributes.MOVEMENT_SPEED) * share));
    }

    /** Whether the ground goes on in front of it, dry and without fire. */
    private boolean isSafeAhead() {
        double yaw = Math.toRadians(golem.getYRot());
        AABB ahead = golem.getBoundingBox().move(-Math.sin(yaw) * LOOK_AHEAD, 0.0, Math.cos(yaw) * LOOK_AHEAD);
        AABB under = new AABB(ahead.minX, golem.getY() - DEEPEST_STEP, ahead.minZ, ahead.maxX, golem.getY() + 0.5, ahead.maxZ);
        return !golem.level().noCollision(golem, under) && !golem.level().containsAnyLiquid(under);
    }

    /** They let go, or were made to: down behind it. */
    void end() {
        golem.setSpeed(0.0F);
        if (climber.getVehicle() == golem) climber.stopRiding();
        Climb.end(golem);
        if (!climb.isHeadless()) golem.setLastHurtByMob(climber);
    }

    /**
     * The tick after {@link #end}: it threw them off, a short flight they do not come down hurt from. Not at once: getting off, the
     * game puts the player where it has them, still.
     */
    void fling() {
        double yaw = Math.toRadians(golem.getYRot() + turn * 6.0F);
        climber.setDeltaMovement(new Vec3(Math.sin(yaw) * ClimbTuning.FLING_SPEED, ClimbTuning.FLING_UP, -Math.cos(yaw) * ClimbTuning.FLING_SPEED));
        //? if >=26.1 {
        /*climber.syncVelocity = true;
        *///?} else {
        climber.hurtMarked = true;
        //?}
        climber.fallDistance = -ClimbTuning.FLING_GRACE;
        golem.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 0.8F);
    }
}
