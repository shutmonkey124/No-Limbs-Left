package fr.nolimbsleft.server;

import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * {@link Dismemberment} for a spider (server): where each leg, or the head, is on it ({@link SpiderBody}) and how it flies off, standing
 * or in a grabber's hands. Each leg is a {@link SeveredLimb} of its own, two to a pair.
 */
final class SpiderLimbs {

    private SpiderLimbs() {}

    /** A spider standing: {@code limb}'s two legs thrown off to its side, or its head off the front of it. */
    static void tear(LivingEntity spider, Limb limb) {
        BodyFrame frame = new BodyFrame(spider.position(), spider.yBodyRot, LimbBodies.frameScale(spider));
        Vec3 carried = spider.getDeltaMovement().scale(LimbTuning.CARRIED_MOTION);
        if (limb.isHead()) {
            Vec3 motion = frame.forward().scale(LimbTuning.HEAD_THROW_SIDE).add(0.0, LimbTuning.THROW_UP, 0.0).add(carried);
            throwHead(spider, frame, new Quaternionf(), new Vector3f(), motion);
            return;
        }
        RandomSource random = spider.getRandom();
        for (boolean second : new boolean[] {false, true}) {
            int leg = SpiderBody.leg(limb, second);
            Quaternionf turn = SpiderBody.turn(leg, SpiderBody.angles(leg, SpiderBody.restBack(leg), SpiderBody.restDown(leg)));
            Vector3f way = turn.transform(new Vector3f(0.0F, 1.0F, 0.0F)).mul(1.0F, 0.0F, 1.0F).normalize();
            Vec3 motion = GrabGeometry.toWorldDirection(frame, way).normalize().scale(LimbTuning.THROW_SPEED).add(0.0, LimbTuning.THROW_UP, 0.0)
                    .add(spread(random), spread(random), spread(random)).add(carried);
            throwLeg(spider, frame, leg, turn, new Vector3f(), motion);
        }
    }

    /** {@code leg}, pulled straight out of a spider held where {@code frame} is, flies off that way, carried along with the grabber's {@code carried} motion. */
    static void pulledOff(LivingEntity spider, int leg, BodyFrame frame, Vec3 carried) {
        Quaternionf held = SpiderBody.heldTurn(GrabGeometry.spiderPitch());
        Vector3f pull = GrabGeometry.spiderPull(leg);
        Vec3 motion = GrabGeometry.toWorldDirection(frame, held.transform(new Vector3f(pull))).normalize().scale(GrabTuning.TEAR_THROW_SPEED)
                .add(0.0, GrabTuning.TEAR_THROW_UP, 0.0).add(carried.scale(LimbTuning.CARRIED_MOTION));
        Quaternionf turn = held.mul(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), pull), new Quaternionf());
        throwLeg(spider, frame, leg, turn, pull.mul(GrabTuning.TEAR_SNAP_PULL), motion);
    }

    /** The grabber lets go of a spider with only the first leg of a pair torn off: the second, half off already, comes away and drops. */
    static void dropSecond(LivingEntity spider, Limb pair, BodyFrame frame, Vec3 carried) {
        int leg = SpiderBody.leg(pair, true);
        Quaternionf turn = SpiderBody.heldTurn(GrabGeometry.spiderPitch()).mul(SpiderBody.turn(leg, SpiderBody.angles(leg, SpiderBody.restBack(leg), 0.0F)));
        throwLeg(spider, frame, leg, turn, new Vector3f(), carried.scale(LimbTuning.CARRIED_MOTION));
    }

    /** As {@link Dismemberment#throwHead}, for a spider held where {@code frame} is. */
    static void throwHeldHead(LivingEntity spider, BodyFrame frame, float pullPixels, Vec3 motion) {
        throwHead(spider, frame, SpiderBody.heldTurn(GrabGeometry.spiderPitch()), new Vector3f(SpiderBody.headPull()).mul(pullPixels), motion);
    }

    /** {@code leg}, turned by {@code turn} (from hanging, in the model), its hip {@code pulled} from its place (model pixels). */
    private static void throwLeg(LivingEntity spider, BodyFrame frame, int leg, Quaternionf turn, Vector3f pulled, Vec3 motion) {
        Limb pair = SpiderBody.pair(leg);
        Vector3f place = turn.transform(new Vector3f(0.0F, LimbBodies.build(spider).placeY(pair, false), 0.0F)).add(SpiderBody.hip(leg)).add(pulled);
        launch(spider, pair, SpiderBody.isSecond(leg), frame, place, turn, motion);
    }

    /** The head of a spider turned by {@code held}, {@code pulled} from its place (its own space, model pixels). */
    private static void throwHead(LivingEntity spider, BodyFrame frame, Quaternionf held, Vector3f pulled, Vec3 motion) {
        Quaternionf turn = new Quaternionf(held).mul(SpiderBody.hanging(Limb.HEAD));
        Vector3f place = turn.transform(pulled.add(SeveredLimb.HEAD_CENTER)).add(SpiderBody.held(SpiderBody.NECK, held));
        launch(spider, Limb.HEAD, false, frame, place, turn, motion);
    }

    private static void launch(LivingEntity spider, Limb limb, boolean second, BodyFrame frame, Vector3f place, Quaternionf turn, Vec3 motion) {
        Dismemberment.launch(SeveredLimb.create(spider.level(), spider, limb, second, frame.toWorld(place),
                SpiderBody.thrown(Dismemberment.upright(frame), turn), motion, ServerConfig.severedLimbTicks()), spider);
    }

    private static double spread(RandomSource random) {
        return (random.nextDouble() * 2.0 - 1.0) * LimbTuning.THROW_SPREAD;
    }
}
