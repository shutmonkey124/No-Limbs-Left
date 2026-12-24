package fr.nolimbsleft.server;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.Handicaps;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SpiderHandicaps;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What missing limbs change for a mob (server, where its AI runs; a player's are the client's,
 * {@code client.handicap}), by the same rules as a player's ({@link Handicaps}):
 * <ul>
 *   <li>one leg: half its speed, a weaker jump; no legs: it crawls (drawn lying, {@code client.mob}) at a
 *       crawl's share of its speed, slower on one arm, still without arms, and never jumps;</li>
 *   <li>a hand whose arm is gone drops what it held, and picks nothing up; a bow or a crossbow needs both
 *       arms, so a skeleton or a pillager with one arm left drops it (a skeleton then fights with its
 *       fists, as vanilla does when it has no bow);</li>
 *   <li>without arms, no melee attack ({@code mixin.MobMixin}, {@code mixin.IronGolemMixin}); an iron golem, which swings both, hits half
 *       as hard with one;</li>
 *   <li>a spider has its own ({@link SpiderHandicaps}): slower, no leap, no climbing ({@code mixin.LeapAtTargetGoalMixin},
 *       {@code mixin.SpiderMixin}).</li>
 * </ul>
 * Kept up by {@link EntityLimbs}: on each change, and every tick for what a hand picked up since.
 */
public final class MobHandicaps {

    private static final ResourceLocation MISSING_LIMBS = NoLimbsLeft.id("missing_limbs");
    //? if <1.20.5 {
    /*private static final UUID MISSING_LIMBS_UUID = UUID.nameUUIDFromBytes(MISSING_LIMBS.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    *///?}
    private static final double ONE_ARM_DAMAGE = 0.5;
    /** Whether each mob that lost an arm could pick up loot before, to give it back with the arm. */
    private static final Map<UUID, Boolean> PICKED_UP_LOOT = new HashMap<>();

    private MobHandicaps() {}

    /** {@code mob} is now missing {@code missing}: its speed, its jump and what its hands may hold follow. */
    static void apply(LivingEntity mob, Set<Limb> missing) {
        if (LimbBodies.plan(mob) == BodyPlan.SPIDER) {
            applyToSpider(mob, SpiderHandicaps.of(limb -> !missing.contains(limb)));
            return;
        }
        Handicaps handicaps = Handicaps.of(limb -> !missing.contains(limb));
        modify(mob.getAttribute(Attributes.MOVEMENT_SPEED), speedFactor(mob, handicaps, missing));
        //? if >=1.20.5 {
        modify(mob.getAttribute(Attributes.JUMP_STRENGTH), jumpFactor(handicaps));
        //?}
        if (mob instanceof IronGolem) modify(mob.getAttribute(Attributes.ATTACK_DAMAGE), missing.contains(Limb.RIGHT_ARM) || missing.contains(Limb.LEFT_ARM) ? ONE_ARM_DAMAGE : 1.0);
        boolean armless = missing.contains(Limb.RIGHT_ARM) || missing.contains(Limb.LEFT_ARM);
        if (mob instanceof Mob pickingUp) {
            if (armless && !PICKED_UP_LOOT.containsKey(mob.getUUID())) {
                PICKED_UP_LOOT.put(mob.getUUID(), pickingUp.canPickUpLoot());
                pickingUp.setCanPickUpLoot(false);
            } else if (!armless && PICKED_UP_LOOT.containsKey(mob.getUUID())) {
                pickingUp.setCanPickUpLoot(PICKED_UP_LOOT.remove(mob.getUUID()));
            }
        }
        tick(mob, missing);
        VillagerRules.apply(mob, missing);
    }

    private static void applyToSpider(LivingEntity spider, SpiderHandicaps handicaps) {
        modify(spider.getAttribute(Attributes.MOVEMENT_SPEED), handicaps.speedFactor());
        //? if >=1.20.5 {
        modify(spider.getAttribute(Attributes.JUMP_STRENGTH), handicaps.canLeap() ? 1.0 : 0.0);
        //?}
    }

    /** Every tick: a hand without its arm holds nothing, and a single arm no bow. */
    static void tick(LivingEntity mob, Set<Limb> missing) {
        if (LimbBodies.plan(mob) != BodyPlan.HUMANOID) return;
        boolean oneArm = missing.contains(Limb.RIGHT_ARM) != missing.contains(Limb.LEFT_ARM);
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = mob.getItemInHand(hand);
            if (held.isEmpty()) continue;
            boolean noArm = missing.contains(arm(mob, hand));
            if (noArm || oneArm && held.getItem() instanceof ProjectileWeaponItem) drop(mob, hand, held);
        }
    }

    /** {@code mob} is gone: what was kept for it goes too. */
    static void forget(LivingEntity mob) {
        PICKED_UP_LOOT.remove(mob.getUUID());
    }

    //? if <1.20.5 {
    /*/^* Part of its base jump {@code mob} keeps, on the server ({@code mixin.LivingEntityJumpMixin}); 1 on a client. ^/
    public static float jumpFactor(LivingEntity mob) {
        if (mob.level().isClientSide()) return 1.0F;
        if (mob instanceof Spider spider) return canLeap(spider) ? 1.0F : 0.0F;
        return (float) jumpFactor(Handicaps.of(limb -> !EntityLimbs.isMissing(mob, limb)));
    }
    *///?}

    /**
     * What is left of {@code mob}'s speed attribute. The game has a mob go as the square of it: an iron golem's, whose arms haul its
     * torso along, is set for it to really go at that share of its pace, or it would hardly move.
     */
    private static double speedFactor(LivingEntity mob, Handicaps handicaps, Set<Limb> missing) {
        boolean legless = missing.contains(Limb.RIGHT_LEG) && missing.contains(Limb.LEFT_LEG);
        return mob instanceof IronGolem && legless ? Math.sqrt(handicaps.mobSpeedFactor()) : handicaps.mobSpeedFactor();
    }

    private static double jumpFactor(Handicaps handicaps) {
        return handicaps.canJump() ? handicaps.jumpFactor() : 0.0;
    }

    /** Whether {@code mob} has the legs to leap at its prey: only a spider's may be too few. */
    public static boolean canLeap(LivingEntity mob) {
        return !(mob instanceof Spider) || SpiderHandicaps.of(limb -> !EntityLimbs.isMissing(mob, limb)).canLeap();
    }

    public static boolean canClimb(Spider spider) {
        return SpiderHandicaps.of(limb -> !EntityLimbs.isMissing(spider, limb)).canClimb();
    }

    /** Whether {@code attacker} has an arm to hit with (players and whole mobs always), or bites. */
    public static boolean canHit(LivingEntity attacker) {
        if (attacker instanceof Spider) return true;
        return !EntityLimbs.isMissing(attacker, Limb.RIGHT_ARM) || !EntityLimbs.isMissing(attacker, Limb.LEFT_ARM);
    }

    private static Limb arm(LivingEntity mob, InteractionHand hand) {
        HumanoidArm side = hand == InteractionHand.MAIN_HAND ? mob.getMainArm() : mob.getMainArm().getOpposite();
        return side == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
    }

    private static void drop(LivingEntity mob, InteractionHand hand, ItemStack held) {
        mob.setItemInHand(hand, ItemStack.EMPTY);
        if (VillagerRules.vanishes(mob)) return;
        //? if >=26.1 {
        /*if (mob.level() instanceof net.minecraft.server.level.ServerLevel level) mob.spawnAtLocation(level, held);
        *///?} else {
        mob.spawnAtLocation(held);
        //?}
    }

    /** The mob's attribute at {@code factor} of its value (1: no modifier). */
    private static void modify(@Nullable AttributeInstance attribute, double factor) {
        if (attribute == null) return;
        //? if >=1.20.5 {
        attribute.removeModifier(MISSING_LIMBS);
        if (factor != 1.0) attribute.addTransientModifier(new AttributeModifier(MISSING_LIMBS, factor - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        //?} else {
        /*attribute.removeModifier(MISSING_LIMBS_UUID);
        if (factor != 1.0) attribute.addTransientModifier(new AttributeModifier(MISSING_LIMBS_UUID, MISSING_LIMBS.toString(), factor - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        *///?}
    }
}
