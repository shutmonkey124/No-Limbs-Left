package fr.nolimbsleft.client.mob.mc1;

import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.client.mob.SpiderStance;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.UUID;

/**
 * The limbs of one mob as the frame draws it (1.x), carried by its {@link EntityFrame}, taken when the
 * game starts drawing it ({@link #extract}): which parts it still has ({@link LimbPresence}), what it is
 * made of, and whether it crawls. Players have their own ({@code client.pose.LimbPose}): this is
 * inactive for them, and for anything that cannot lose its limbs. Read when the model is drawn
 * ({@link MobModels}) and its stumps drawn. Twin of {@code mc26.MobLimbs}.
 */
public final class MobLimbs {

    /** The head's height (model pixels): the name floats this much lower without it. */
    private static final float HEAD_PIXELS = 8.0F;

    private final boolean[] present = new boolean[Limb.values().length];
    WardenParts posedWarden;
    private boolean active;
    private BodyKind kind = BodyKind.FLESH;
    private UUID owner = new UUID(0L, 0L);
    private int entityId;
    private int variantSeed;
    private boolean crawling;
    private boolean drinking;
    private float drawScale = 1.0F;
    /** How a spider stands on its legs; null for any other body. */
    @Nullable
    private SpiderStance stance;

    public MobLimbs() {
        Arrays.fill(present, true);
    }

    public static MobLimbs of(EntityFrame frame) {
        return frame.mob();
    }

    /** The limbs of {@code entity} as this frame draws it, or null if it does not. */
    @Nullable
    public static MobLimbs of(Entity entity) {
        EntityFrame frame = EntityFrame.of(entity);
        return frame == null ? null : of(frame);
    }

    /**
     * The game starts drawing {@code entity} in {@code frame}: takes its limbs, and what a missing one takes
     * with it (a missing arm's held item, a missing head's worn skull). Without legs, it is drawn
     * crawling: the swimming pose out of water, laid down where its renderer turns it.
     */
    public static void extract(LivingEntity entity, EntityFrame frame) {
        MobLimbs limbs = of(frame);
        BodyKind kind = entity instanceof Player ? null : LimbBodies.kind(entity);
        limbs.active = kind != null;
        Arrays.fill(limbs.present, true);
        limbs.crawling = false;
        limbs.stance = null;
        limbs.drinking = entity instanceof Witch witch && witch.isDrinkingPotion() && !witch.getMainHandItem().isEmpty();
        if (kind == null) return;
        limbs.kind = kind;
        limbs.owner = entity.getUUID();
        limbs.entityId = entity.getId();
        limbs.variantSeed = entity.getUUID().hashCode();
        limbs.drawScale = LimbBodies.frameScale(entity) * Limb.PIXEL * 16.0F;
        for (Limb limb : Limb.values()) limbs.present[limb.ordinal()] = LimbPresence.isPresent(entity, limb);
        if (LimbBodies.plan(entity) == BodyPlan.SPIDER) limbs.stance = SpiderStance.of(entity, frame.partialTick());
        if (!limbs.isPresent(Limb.RIGHT_ARM)) frame.hideItem(HumanoidArm.RIGHT);
        if (!limbs.isPresent(Limb.LEFT_ARM)) frame.hideItem(HumanoidArm.LEFT);
        if (!limbs.isPresent(Limb.HEAD)) withoutHead(frame, limbs.drawScale);
        boolean legless = !limbs.isPresent(Limb.RIGHT_LEG) && !limbs.isPresent(Limb.LEFT_LEG);
        if (legless && kind.isAlive() && !entity.isInWater() && !entity.isPassenger() && canLie(entity)) limbs.crawling = true;
    }

    /** Whether {@code entity}'s model can be posed crawling: a humanoid one, which has the swimming pose, or one whose arms are the mod's (not an illager's). */
    private static boolean canLie(LivingEntity entity) {
        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?, ?> renderer
                && (renderer.getModel() instanceof HumanoidModel<?> || renderer.getModel() instanceof SeparateArms.Holder);
    }

    /** The helmet goes with the head part ({@link MobModels#draw}); the worn skull and the name are the frame's. */
    private static void withoutHead(EntityFrame frame, float drawScale) {
        frame.headGearHidden = true;
        frame.nameDrop = HEAD_PIXELS / 16.0F * drawScale;
    }

    /** Whether this is a mob that can lose its limbs (never a player). */
    public boolean isActive() {
        return active;
    }

    public boolean isPresent(Limb limb) {
        return present[limb.ordinal()];
    }

    /** Does any part differ from the vanilla model? */
    public boolean changesModel() {
        if (!active) return false;
        for (boolean part : present) if (!part) return true;
        return false;
    }

    public BodyKind kind() {
        return kind;
    }

    public UUID owner() {
        return owner;
    }

    public int entityId() {
        return entityId;
    }

    /** The same for a mob on every client (from its UUID): picks how its stumps are torn. */
    public int variantSeed() {
        return variantSeed;
    }

    /** Whether it is drawn crawling, without legs: lying down, its arms paddling. */
    public boolean isCrawling() {
        return crawling;
    }

    @Nullable
    public SpiderStance stance() {
        return stance;
    }

    /** Whether it is a witch lifting a potion to her mouth. */
    public boolean isDrinking() {
        return drinking;
    }

    /** How big its model is drawn (blocks a model block is: the giant's six). */
    public float drawScale() {
        return drawScale;
    }
}
