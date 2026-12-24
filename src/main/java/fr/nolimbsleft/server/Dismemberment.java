package fr.nolimbsleft.server;

import fr.nolimbsleft.api.LimbRules;
import fr.nolimbsleft.grab.ClimbGeometry;
import fr.nolimbsleft.grab.ClimbTuning;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Collection;

/**
 * Tearing limbs and heads off a player or a mob (server): each torn limb is thrown off the body as a
 * {@link SeveredLimb}, from where it was, away from the body, or in the pull's direction when a grabber's
 * hand tears it. A head torn off by a grabber stays in their hand while the spine comes out, and is
 * thrown afterwards ({@link #throwHead}). Called by {@link EntityLimbs} for the parts a change takes
 * away, and by {@link Grabs}; the clients see the tear itself from the state they receive.
 */
final class Dismemberment {

    /** How long a grabber who tore a mob's head off counts as its killer (ticks, as long as a player's hit). */
    private static final int LAST_HURT_TICKS = 100;

    private Dismemberment() {}

    static void tear(LivingEntity body, Collection<Limb> limbs) {
        Level level = body.level();
        BodyFrame frame = new BodyFrame(body.position(), body.yBodyRot, LimbBodies.frameScale(body));
        RandomSource random = body.getRandom();
        int lifetime = ServerConfig.severedLimbTicks();
        for (Limb limb : limbs) {
            if (LimbBodies.plan(body) == BodyPlan.SPIDER) {
                SpiderLimbs.tear(body, limb);
                continue;
            }
            if (limb.isHead()) {
                throwHeadUp(body, frame, random, lifetime);
                continue;
            }
            Vec3 at = frame.toWorld(new Vector3f(LimbBodies.pivot(body, limb)).add(LimbBodies.axis(body, limb), placeY(body, limb), 0.0F));
            Vec3 side = frame.right().scale(limb.isRight() ? 1.0 : -1.0);
            // Arms fly off sideways; legs drop and kick out a little, forwards or back.
            Vec3 away = limb.isArm() ? side : side.scale(0.4).add(frame.forward().scale(random.nextDouble() - 0.5));
            Vec3 motion = away.scale(LimbTuning.THROW_SPEED)
                    .add(0.0, LimbTuning.THROW_UP, 0.0)
                    .add(spread(random), spread(random), spread(random))
                    .add(body.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION));
            launch(SeveredLimb.create(level, body, limb, at, upright(frame), motion, lifetime), body);
        }
    }

    /**
     * {@code limb}, pulled straight out by a grabber's hand ({@link GrabGeometry#pullDirection}) from a
     * body placed as {@code frame}, flies off that way, carried along with the grabber's {@code carried} motion.
     */
    static void pulledOff(LivingEntity body, Limb limb, BodyFrame frame, Vec3 carried) {
        Level level = body.level();
        BodyKind kind = LimbBodies.kind(body);
        Vector3fc pull = GrabGeometry.pullDirection(kind, limb);
        // Stretched out along the pull.
        Vector3f place = new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), pull).transform(new Vector3f(LimbBodies.axis(body, limb), placeY(body, limb), 0.0F))
                .add(new Vector3f(pull).mul(GrabTuning.TEAR_SNAP_PULL)).add(LimbBodies.pivot(body, limb));
        Quaternionf turn = upright(frame).mul(new Quaternionf().rotationTo(new Vector3f(0.0F, -1.0F, 0.0F), new Vector3f(-pull.x(), -pull.y(), pull.z())));
        boolean heavy = kind == BodyKind.IRON;
        Vec3 motion = GrabGeometry.toWorldDirection(frame, pull).normalize()
                .scale(heavy ? ClimbTuning.THROW_SPEED : GrabTuning.TEAR_THROW_SPEED)
                .add(0.0, heavy ? ClimbTuning.THROW_UP : GrabTuning.TEAR_THROW_UP, 0.0)
                .add(carried.scale(LimbTuning.CARRIED_MOTION));
        launch(SeveredLimb.create(level, body, limb, frame.toWorld(place), turn, motion, ServerConfig.severedLimbTicks()), body);
    }

    /** Against a wall the limb's place may be inside it: it starts from the middle of the body instead. */
    static void launch(SeveredLimb severed, LivingEntity body) {
        if (!body.level().noCollision(severed)) severed.setPos(body.getX(), severed.getY(), body.getZ());
        body.level().addFreshEntity(severed);
    }

    /** How far down from the pivot of {@code limb} of {@code body} its place is once torn off (model pixels). */
    private static float placeY(LivingEntity body, Limb limb) {
        return LimbBodies.build(body).placeY(limb, LimbBodies.kind(body).bends());
    }

    /** Hanging straight down from a body placed as {@code frame}. */
    static Quaternionf upright(BodyFrame frame) {
        return new Quaternionf().rotationY((float) Math.toRadians(180.0F - frame.bodyYaw()));
    }

    /** The head off the limb command: up out of the neck, a little to one side, the spine whipping out after it. */
    private static void throwHeadUp(LivingEntity body, BodyFrame frame, RandomSource random, int lifetime) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        Vec3 motion = new Vec3(Math.cos(angle) * LimbTuning.HEAD_THROW_SIDE, LimbTuning.HEAD_THROW_UP, Math.sin(angle) * LimbTuning.HEAD_THROW_SIDE)
                .add(body.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION));
        spawnHead(body, frame.toWorld(headCenter(body)), motion, frame, lifetime);
    }

    /**
     * The head a grabber tore off, thrown away from their hand: where it was then, its pull
     * {@code pullPixels} along {@link GrabGeometry#pullDirection} from the neck of the body placed as
     * {@code frame} and let down by {@code dropPixels}, carried along with the grabber's {@code carried} motion.
     */
    static void throwHead(LivingEntity body, BodyFrame frame, float pullPixels, float dropPixels, Vec3 carried) {
        Vec3 motion = GrabGeometry.toWorldDirection(frame, GrabGeometry.headThrowDirection()).normalize()
                .scale(GrabTuning.HEAD_THROW_SPEED)
                .add(0.0, GrabTuning.HEAD_THROW_UP, 0.0)
                .add(carried.scale(LimbTuning.CARRIED_MOTION));
        if (LimbBodies.plan(body) == BodyPlan.SPIDER) {
            SpiderLimbs.throwHeldHead(body, frame, pullPixels, motion);
            return;
        }
        Vector3f center = new Vector3f(GrabGeometry.pullDirection(Limb.HEAD)).mul(pullPixels).add(headCenter(body)).add(0.0F, dropPixels, 0.0F);
        spawnHead(body, frame.toWorld(center), motion, frame, ServerConfig.severedLimbTicks());
    }

    /**
     * An iron golem's head, held up in both the climber's hands and thrown behind them: where they held it, over the neck of
     * the golem placed as {@code frame}.
     */
    static void throwGolemHead(LivingEntity body, BodyFrame frame) {
        Vector3f center = new Vector3f(ClimbGeometry.HEAD_HELD).add(headCenter(body));
        Vec3 motion = GrabGeometry.toWorldDirection(frame, ClimbGeometry.HEAD_THROW).normalize().scale(ClimbTuning.THROW_SPEED).add(0.0, ClimbTuning.THROW_UP, 0.0);
        spawnHead(body, frame.toWorld(center), motion, frame, ServerConfig.severedLimbTicks());
    }

    /** The middle of {@code body}'s head, in its place (model pixels). */
    private static Vector3f headCenter(LivingEntity body) {
        return new Vector3f(LimbBodies.pivot(body, Limb.HEAD).x(), LimbBodies.torsoTop(body) + LimbBodies.build(body).headMiddle(), LimbBodies.pivot(body, Limb.HEAD).z());
    }

    private static void spawnHead(LivingEntity body, Vec3 center, Vec3 motion, BodyFrame frame, int lifetime) {
        launch(SeveredLimb.create(body.level(), body, Limb.HEAD, center, upright(frame), motion, lifetime), body);
    }

    /**
     * {@code entity} has just lost its head ({@code grabber}'s doing, if not null). A player: another mod
     * may hear of it ({@link LimbRules}), and it kills them unless a rule or the server setting says
     * otherwise ({@link DecapitationDeaths}). A living mob dies of it, killed by the grabber; an armour
     * stand stands on.
     */
    static void decapitated(LivingEntity entity, @Nullable ServerPlayer grabber) {
        if (entity instanceof ServerPlayer player) {
            LimbRules.decapitated(player);
            DecapitationDeaths.onDecapitated(player);
            return;
        }
        BodyKind kind = LimbBodies.kind(entity);
        if (kind == null || !kind.isAlive() || !entity.isAlive() || !(entity.level() instanceof ServerLevel level)) return;
        if (grabber != null) VillagerRules.murdered(entity, grabber);
        //? if >=26.1 {
        /*if (grabber != null) entity.setLastHurtByPlayer(grabber, LAST_HURT_TICKS);
        entity.kill(level);
        *///?} else {
        if (grabber != null) entity.setLastHurtByPlayer(grabber);
        entity.kill();
        //?}
    }

    /**
     * {@code entity} has been split in half by {@code grabber} (its halves are the clients' to draw): a
     * player dies of it, the grabber credited ({@link ModDamage#SPLIT_IN_HALF}); a mob, or an armour stand,
     * is killed by them.
     */
    static void splitInHalf(LivingEntity entity, ServerPlayer grabber) {
        if (entity instanceof ServerPlayer player) {
            ModDamage.kill(player, ModDamage.SPLIT_IN_HALF, grabber, ModDamage.SPLIT_APART);
            return;
        }
        if (!entity.isAlive() || !(entity.level() instanceof ServerLevel level)) return;
        VillagerRules.murdered(entity, grabber);
        //? if >=26.1 {
        /*entity.setLastHurtByPlayer(grabber, LAST_HURT_TICKS);
        entity.kill(level);
        *///?} else {
        entity.setLastHurtByPlayer(grabber);
        entity.kill();
        //?}
    }

    private static double spread(RandomSource random) {
        return (random.nextDouble() * 2.0 - 1.0) * LimbTuning.THROW_SPREAD;
    }
}
