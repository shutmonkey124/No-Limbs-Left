package fr.nolimbsleft.server;

import fr.nolimbsleft.limb.Limb;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;

import java.util.Set;

/**
 * What being held or maimed changes for villagers, wandering traders and witches, beyond what it does for any mob
 * ({@link MobHandicaps}) (server):
 * <ul>
 *   <li>a villager or a trader held, or without arms, does not trade: it shakes its head ({@code mixin.VillagerTradeMixin});</li>
 *   <li>a witch held, or without arms, neither drinks nor throws potions ({@code mixin.WitchMixin}): held, she stops
 *       in the middle of a draught, and goes on once let go;</li>
 *   <li>with one arm left, that is the one they use;</li>
 *   <li>tearing a villager apart is as much a crime as hurting or killing it, for those of its village.</li>
 * </ul>
 */
public final class VillagerRules {

    /** How long a villager shakes its head (ticks), as vanilla's. */
    private static final int UNHAPPY_TICKS = 40;
    /** How far a villager sees a murder (blocks), as vanilla's. */
    private static final double WITNESS_RANGE = 16.0;

    private VillagerRules() {}

    /** Whether {@code mob} can use its hands: it has one, and nobody holds it. */
    public static boolean canUseHands(LivingEntity mob) {
        return MobHandicaps.canHit(mob) && !Grabs.isHeld(mob);
    }

    /** Whether {@code witch}, on her feet, lost the potion she was drinking with its arm: vanilla's end of the draught, of nothing then, sets her right. */
    public static boolean spilled(Witch witch) {
        return !Grabs.isHeld(witch) && witch.isDrinkingPotion() && witch.getMainHandItem().isEmpty();
    }

    /** {@code villager} will not trade. */
    public static void refuse(AbstractVillager villager) {
        villager.setUnhappyCounter(UNHAPPY_TICKS);
        villager.playSound(villager instanceof WanderingTrader ? SoundEvents.WANDERING_TRADER_NO : SoundEvents.VILLAGER_NO, 1.0F, villager.getVoicePitch());
    }

    /** {@code victim} is about to be grabbed: it wakes up, and whoever trades with it stops. */
    static void onGrabbed(LivingEntity victim) {
        if (!(victim instanceof AbstractVillager villager)) return;
        if (villager.isSleeping()) villager.stopSleeping();
        stopTrading(villager);
    }

    private static void stopTrading(AbstractVillager villager) {
        if (villager.getTradingPlayer() instanceof ServerPlayer customer) customer.closeContainer();
    }

    /** {@code mob} is now missing {@code missing}; what its lost hand held is already gone. */
    static void apply(LivingEntity mob, Set<Limb> missing) {
        if (!(mob instanceof AbstractVillager) && !(mob instanceof Witch)) return;
        boolean right = !missing.contains(Limb.RIGHT_ARM);
        boolean left = !missing.contains(Limb.LEFT_ARM);
        if (right != left) ((Mob) mob).setLeftHanded(left);
        if (!right && !left && mob instanceof AbstractVillager villager) stopTrading(villager);
    }

    /**
     * Whether what {@code mob} held when its arm went is not really its own, and must not be dropped: a villager shows its goods, and a
     * trader drinks, from copies made for the occasion.
     */
    static boolean vanishes(LivingEntity mob) {
        return mob instanceof AbstractVillager;
    }

    /** {@code grabber} has just torn a limb off {@code victim}: what a player's blow is to a villager. */
    static void maimed(LivingEntity victim, ServerPlayer grabber) {
        if (victim instanceof Villager villager) villager.setLastHurtByMob(grabber);
    }

    /** {@code grabber} is about to kill {@code victim}, by its head or in half: the villagers who see it hold it against them, as vanilla's do. */
    static void murdered(LivingEntity victim, ServerPlayer grabber) {
        if (!(victim instanceof Villager) || !(victim.level() instanceof ServerLevel level)) return;
        for (Villager witness : level.getEntitiesOfClass(Villager.class, victim.getBoundingBox().inflate(WITNESS_RANGE))) {
            if (witness != victim && witness.isAlive() && witness.hasLineOfSight(victim)) level.onReputationEvent(ReputationEventType.VILLAGER_KILLED, grabber, witness);
        }
    }
}
