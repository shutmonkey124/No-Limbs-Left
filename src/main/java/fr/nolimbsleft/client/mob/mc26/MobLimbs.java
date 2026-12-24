package fr.nolimbsleft.client.mob.mc26;

import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.mob.GolemStance;
import fr.nolimbsleft.client.mob.SpiderStance;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.entity.state.WitchRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.UUID;

/**
 * The limbs of one mob as the frame draws it (26.x), carried by its render state ({@link Holder}, added by
 * {@code mixin.client.mc26.mob.LivingEntityRenderStateMixin}), taken at extraction ({@link #extract}):
 * which parts it still has ({@link LimbPresence}), what it is made of, and whether it crawls. Players
 * have their own ({@code client.pose.LimbPose}): this is inactive for them, and for anything that
 * cannot lose its limbs. Read when the model is drawn ({@link MobModels}) and its stumps submitted.
 */
public final class MobLimbs {

    /** What a living entity's render state carries. */
    public interface Holder {
        MobLimbs nolimbsleft$mobLimbs();
    }

    /** The head's height (model pixels): the name floats this much lower without it. */
    private static final float HEAD_PIXELS = 8.0F;

    private final boolean[] present = new boolean[Limb.values().length];
    private boolean active;
    private BodyKind kind = BodyKind.FLESH;
    private UUID owner = new UUID(0L, 0L);
    private int entityId;
    private int variantSeed;
    private boolean crawling;
    private boolean drinking;
    private float drawScale = 1.0F;
    private GolemStance.Stance golemStance = GolemStance.Stance.WHOLE;
    /** How a spider stands on its legs; null for any other body. */
    @Nullable
    private SpiderStance stance;

    public MobLimbs() {
        Arrays.fill(present, true);
    }

    public static MobLimbs of(LivingEntityRenderState state) {
        return ((Holder) state).nolimbsleft$mobLimbs();
    }

    /**
     * {@code state} has just been extracted for {@code entity}: takes its limbs, and what a missing one
     * takes with it (a missing arm's held item, a missing head's helmet or worn skull). Without legs, it is
     * drawn crawling: the swimming pose out of water, laid down where its renderer turns it.
     */
    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        MobLimbs limbs = of(state);
        BodyKind kind = state instanceof AvatarRenderState ? null : LimbBodies.kind(entity);
        limbs.active = kind != null;
        Arrays.fill(limbs.present, true);
        limbs.crawling = false;
        limbs.golemStance = GolemStance.of(entity, partialTick);
        limbs.stance = null;
        limbs.drinking = entity instanceof Witch witch && witch.isDrinkingPotion() && !witch.getMainHandItem().isEmpty();
        if (kind == null) return;
        limbs.kind = kind;
        limbs.owner = entity.getUUID();
        limbs.entityId = entity.getId();
        limbs.variantSeed = entity.getUUID().hashCode();
        limbs.drawScale = LimbBodies.frameScale(entity) * Limb.PIXEL * 16.0F;
        for (Limb limb : Limb.values()) limbs.present[limb.ordinal()] = LimbPresence.isPresent(entity, limb);
        if (LimbBodies.plan(entity) == BodyPlan.SPIDER) limbs.stance = SpiderStance.of(entity, partialTick);
        if (state instanceof ArmedEntityRenderState armed) {
            if (!limbs.isPresent(Limb.RIGHT_ARM)) armed.rightHandItemState.clear();
            if (!limbs.isPresent(Limb.LEFT_ARM)) armed.leftHandItemState.clear();
        }
        if (state instanceof HoldingEntityRenderState holding && !limbs.isPresent(Limb.RIGHT_ARM) && !limbs.isPresent(Limb.LEFT_ARM)) holding.heldItem.clear();
        if (!limbs.isPresent(Limb.HEAD)) withoutHead(state, limbs.drawScale);
        boolean legless = !limbs.isPresent(Limb.RIGHT_LEG) && !limbs.isPresent(Limb.LEFT_LEG);
        if (legless && kind.isAlive() && state instanceof HumanoidRenderState humanoid && !humanoid.isInWater && !entity.isPassenger()) {
            limbs.crawling = true;
            humanoid.isVisuallySwimming = true;
            humanoid.swimAmount = 1.0F;
        }
        if (legless && (state instanceof VillagerRenderState || state instanceof WitchRenderState) && !state.isInWater && !entity.isPassenger()) limbs.crawling = true;
    }

    private static void withoutHead(LivingEntityRenderState state, float drawScale) {
        state.headItem.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        if (state instanceof HumanoidRenderState humanoid) humanoid.headEquipment = ItemStack.EMPTY;
        if (state.nameTagAttachment != null) {
            state.nameTagAttachment = state.nameTagAttachment.subtract(0.0, HEAD_PIXELS / 16.0F * drawScale, 0.0);
        }
    }

    /** How it stands, an iron golem without a leg or both. */
    public GolemStance.Stance golemStance() {
        return golemStance;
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
