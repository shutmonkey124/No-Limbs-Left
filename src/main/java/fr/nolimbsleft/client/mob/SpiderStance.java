package fr.nolimbsleft.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How a spider stands on the legs it has left: its body sinks, leaning to where the legs are missing, down to its belly once it has
 * none; the legs left spread out as it does, their feet still on the ground, and keep vanilla's walk. Eased from one stance to the next
 * in the entity's own time, whatever the frame rate.
 *
 * @param roll  to its left (degrees, about the thorax)
 * @param pitch face up (degrees)
 * @param drop  how much lower its thorax is (model pixels)
 */
public record SpiderStance(float roll, float pitch, float drop) {

    private static final SpiderStance WHOLE = new SpiderStance(0.0F, 0.0F, 0.0F);

    /** For each pair more on a side than on the other (degrees). */
    private static final float ROLL = 8.0F;
    private static final float PITCH = 5.0F;
    /** For so many pairs lost (model pixels). */
    private static final float[] DROP = {0.0F, 1.6F, 3.2F, 4.4F, 5.0F};
    /** The thorax's height above the feet, and how near the ground its belly comes (model pixels). */
    private static final float HEIGHT = 9.0F;
    private static final float BELLY_GAP = 0.25F;
    /** The lowest corners of the head and the abdomen, from the thorax's middle (x to its left, y down, z to its back). */
    private static final float[][] BELLY = {{-4.0F, 4.0F, -11.0F}, {4.0F, 4.0F, -11.0F}, {-5.0F, 4.0F, 15.0F}, {5.0F, 4.0F, 15.0F}, {-5.0F, 4.0F, 3.0F}, {5.0F, 4.0F, 3.0F}};
    /** How far down and up a leg reaches for the ground (radians). */
    private static final float LOWEST = 1.4F;
    private static final float HIGHEST = -0.9F;
    private static final int SEARCH_STEPS = 12;

    private static final float EASE_TICKS = 3.5F;
    private static final int MAX_KEPT = 128;

    /** Where each spider's stance is on its way, by entity id. */
    private static final Map<Integer, Eased> EASED = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Eased> eldest) {
            return size() > MAX_KEPT;
        }
    };

    private record Eased(SpiderStance stance, float time) {}

    /** How {@code spider} stands at {@code partialTick}. */
    public static SpiderStance of(LivingEntity spider, float partialTick) {
        SpiderStance goal = goal(spider);
        float time = spider.tickCount + partialTick;
        Eased before = EASED.get(spider.getId());
        SpiderStance now = goal;
        if (before != null && time >= before.time) {
            float way = 1.0F - (float) Math.exp((before.time - time) / EASE_TICKS);
            SpiderStance from = before.stance;
            now = new SpiderStance(Mth.lerp(way, from.roll, goal.roll), Mth.lerp(way, from.pitch, goal.pitch), Mth.lerp(way, from.drop, goal.drop));
        }
        EASED.put(spider.getId(), new Eased(now, time));
        return now;
    }

    /** How much lower {@code spider} was last drawn standing (blocks). */
    public static double sunk(LivingEntity spider) {
        Eased eased = EASED.get(spider.getId());
        return eased == null ? 0.0 : eased.stance.drop * Limb.PIXEL * LimbBodies.frameScale(spider);
    }

    private static SpiderStance goal(LivingEntity spider) {
        int right = 0;
        int front = 0;
        int present = 0;
        for (Limb pair : Limb.LIMBS) {
            if (!LimbPresence.isPresent(spider, pair)) continue;
            present++;
            if (pair.isRight()) right++;
            if (pair.isArm()) front++;
        }
        if (present == Limb.LIMBS.size()) return WHOLE;
        SpiderStance leaning = new SpiderStance(ROLL * (2 * right - present), PITCH * (2 * front - present), DROP[Limb.LIMBS.size() - present]);
        // Never into the ground.
        float lowest = Float.MAX_VALUE;
        for (float[] corner : BELLY) lowest = Math.min(lowest, leaning.height(corner[0], corner[1], corner[2]));
        return new SpiderStance(leaning.roll, leaning.pitch, leaning.drop + Math.min(0.0F, lowest - BELLY_GAP));
    }

    /** This stance, only {@code weight} (0 to 1) of it. */
    public SpiderStance weighted(float weight) {
        return weight >= 1.0F ? this : new SpiderStance(roll * weight, pitch * weight, drop * weight);
    }

    private boolean isWhole() {
        return roll == 0.0F && pitch == 0.0F && drop == 0.0F;
    }

    /** After vanilla turned the model by its body's yaw, before its flip: the body lowered and leaning, the model drawn {@code drawScale} times its size. */
    public void place(PoseStack poseStack, float drawScale) {
        if (isWhole()) return;
        float pivot = HEIGHT / 16.0F * drawScale;
        poseStack.translate(0.0F, pivot - drop / 16.0F * drawScale, 0.0F);
        Poses.rotateDegrees(poseStack, Axis.ZP, roll);
        Poses.rotateDegrees(poseStack, Axis.XP, pitch);
        poseStack.translate(0.0F, -pivot, 0.0F);
    }

    /** How much further down than standing whole {@code leg} points for its foot to be on the ground all the same (radians). */
    public float legDown(int leg) {
        if (isWhole()) return 0.0F;
        float rest = SpiderBody.restDown(leg);
        float ground = WHOLE.footHeight(leg, rest);
        float low = LOWEST;
        float high = HIGHEST;
        for (int step = 0; step < SEARCH_STEPS; step++) {
            float middle = (low + high) / 2.0F;
            if (footHeight(leg, middle) < ground) low = middle;
            else high = middle;
        }
        return (low + high) / 2.0F - rest;
    }

    private float footHeight(int leg, float down) {
        Vector3f foot = SpiderBody.turn(leg, SpiderBody.angles(leg, SpiderBody.restBack(leg), down)).transform(new Vector3f(0.0F, SpiderBody.LEG_LENGTH, 0.0F))
                .add(SpiderBody.hip(leg)).sub(SpiderBody.THORAX);
        return height(foot.x, foot.y, foot.z);
    }

    /** How high above the ground a point of the body is, from the thorax's middle (model pixels, y down). */
    private float height(float x, float y, float z) {
        float r = roll * Mth.DEG_TO_RAD;
        float p = pitch * Mth.DEG_TO_RAD;
        float up = -y * Mth.cos(p) - z * Mth.sin(p);
        return HEIGHT - drop - x * Mth.sin(r) + up * Mth.cos(r);
    }

    /** Leaving the world. */
    public static void clear() {
        EASED.clear();
    }
}
