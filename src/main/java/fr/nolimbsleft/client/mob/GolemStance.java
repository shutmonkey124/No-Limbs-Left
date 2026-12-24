package fr.nolimbsleft.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.camera.Quake;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.grab.ClimbTuning;
import fr.nolimbsleft.limb.GolemBody;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Function;

/**
 * How an iron golem without all its legs stands (client): on one, it limps, thrown over to the side it lost at each step; without
 * any, its torso comes down on the ground with a crash and it hauls itself along on what arms it has, one after the other, or sits there.
 * Read by each generation's {@code MobModels}; a golem climbed on goes from this to its {@code client.grab.ClimbScene}.
 */
public final class GolemStance {

    /** Degrees, but for the legless's arms' share of a stride. */
    private static final float LIMP_ROLL = 3.0F;
    private static final float LIMP_STEP_ROLL = 7.0F;
    private static final float LIMP_STEP_PITCH = 4.0F;
    private static final float LIMP_SINK = 1.2F;
    private static final float HAUL_PITCH = -9.0F;
    private static final float ARM_PLANTED = -61.0F;
    private static final float ARM_REACH = 30.0F;
    /** How far apart the walk's own steps are ({@code IronGolemModel}'s stride). */
    private static final float STRIDE = 13.0F;
    private static final float HAUL_STRIDE = 4.5F;
    /** How hard it goes at it, for how fast its limbs would swing. */
    private static final float LIMP_EFFORT = 2.5F;
    private static final float HAUL_EFFORT = 6.0F;
    private static final float CRASH = 1.0F;

    /** How far down each golem without legs has come, at the last tick and this one (0 to 1), by entity id. */
    private static final Map<Integer, float[]> FALLEN = new HashMap<>();

    /**
     * @param roll   how it leans, about its feet (degrees, positive to its left)
     * @param pitch  the same, positive back
     * @param sink   how much lower its model is drawn (model pixels)
     * @param down   how far it has come down on its torso (0 to 1)
     * @param stride where its arms are in hauling it along (radians), {@code effort} how hard (0 to 1)
     */
    public record Stance(float roll, float pitch, float sink, float down, float stride, float effort) {

        public static final Stance WHOLE = new Stance(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        /** Turns {@code poseStack}, at the body's feet and facing its way, as it stands. */
        public void lean(PoseStack poseStack) {
            if (this == WHOLE) return;
            Poses.rotateDegrees(poseStack, Axis.ZP, roll);
            Poses.rotateDegrees(poseStack, Axis.XP, pitch);
            poseStack.translate(0.0F, -sink / 16.0F, 0.0F);
        }

        /** Its arms, just posed by vanilla, hold it up and haul it (vanilla turns them this way again for each frame). */
        public void pose(Function<Limb, ModelPart> parts) {
            if (down <= 0.0F) return;
            for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
                float reach = effort * ARM_REACH * Math.max(0.0F, Mth.sin(stride + (arm.isRight() ? 0.0F : Mth.PI)));
                ModelPart part = parts.apply(arm);
                part.xRot = Mth.lerp(down, part.xRot, (ARM_PLANTED - reach) * Mth.DEG_TO_RAD);
            }
        }
    }

    private GolemStance() {}

    /** The end of a client tick: the golems that lost their legs come down. */
    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            FALLEN.clear();
            return;
        }
        if (mc.isPaused()) return;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof IronGolem golem && golem.isAlive() && isLegless(golem)) FALLEN.computeIfAbsent(golem.getId(), id -> new float[2]);
        }
        for (Iterator<Map.Entry<Integer, float[]>> it = FALLEN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, float[]> entry = it.next();
            if (!(mc.level.getEntity(entry.getKey()) instanceof IronGolem golem)) {
                it.remove();
                continue;
            }
            float[] fallen = entry.getValue();
            fallen[0] = fallen[1];
            fallen[1] = Mth.clamp(fallen[1] + (isLegless(golem) ? 1.0F : -1.0F) / ClimbTuning.SINK_TICKS, 0.0F, 1.0F);
            if (fallen[0] < 1.0F && fallen[1] == 1.0F) {
                Quake.shake(golem.position(), CRASH);
                golem.level().playLocalSound(golem.getX(), golem.getY(), golem.getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.7F, 0.5F, false);
            }
            if (fallen[0] == 0.0F && fallen[1] == 0.0F) it.remove();
        }
    }

    private static boolean isLegless(LivingEntity golem) {
        return !LimbPresence.isPresent(golem, Limb.RIGHT_LEG) && !LimbPresence.isPresent(golem, Limb.LEFT_LEG);
    }

    /** How {@code entity} stands at {@code partialTick}: on both legs, if it is no golem. */
    public static Stance of(LivingEntity entity, float partialTick) {
        if (!(entity instanceof IronGolem)) return Stance.WHOLE;
        boolean right = LimbPresence.isPresent(entity, Limb.RIGHT_LEG);
        boolean left = LimbPresence.isPresent(entity, Limb.LEFT_LEG);
        float[] fallen = FALLEN.get(entity.getId());
        if (right && left && fallen == null) return Stance.WHOLE;
        float walked = entity.walkAnimation.position(partialTick);
        boolean legless = !right && !left;
        // On its torso, it goes slowly but hauls with all it has.
        float effort = Math.min(1.0F, entity.walkAnimation.speed(partialTick) * (legless ? HAUL_EFFORT : LIMP_EFFORT));
        float stride = Mth.TWO_PI * walked / (legless ? HAUL_STRIDE : STRIDE);
        float progress = fallen == null ? 0.0F : Mth.lerp(partialTick, fallen[0], fallen[1]);
        // Falling, faster and faster.
        float down = progress * progress;
        float side = right == left ? 0.0F : left ? -1.0F : 1.0F;
        float step = 0.5F - 0.5F * Mth.cos(stride);
        boolean arms = LimbPresence.isPresent(entity, Limb.RIGHT_ARM) || LimbPresence.isPresent(entity, Limb.LEFT_ARM);
        float haul = arms ? HAUL_PITCH + 3.0F * effort * Mth.sin(2.0F * stride) : 0.0F;
        return new Stance(side * (LIMP_ROLL + LIMP_STEP_ROLL * effort * step) + down * 3.0F * effort * Mth.sin(stride),
                Mth.lerp(down, side == 0.0F ? 0.0F : -LIMP_STEP_PITCH * effort * step, haul),
                Mth.lerp(down, side == 0.0F ? 0.0F : LIMP_SINK * effort * step, GolemBody.LEGLESS_SINK), down, stride, effort);
    }

    /** Leaving the world. */
    public static void clear() {
        FALLEN.clear();
    }
}
