package fr.nolimbsleft.limb;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

/**
 * Which entities can lose their limbs, and what they are made of: those built like a player (a head, a
 * body, two arms and two legs, each its own part of the model). Players (and mannequins); the zombies
 * (zombie, husk, drowned, zombie villager, zombified piglin) and the giant; the skeletons (skeleton,
 * stray, wither skeleton, bogged, parched); piglins and piglin brutes; the illagers (vindicator,
 * pillager, evoker, illusioner), villagers, wandering traders and witches, whose crossed arms come apart when
 * they are held or one is lost; endermen; armour stands. And on plans of their own ({@link BodyPlan}),
 * spiders, and creepers, which only have a head to lose. Common: the server keeps their limbs, the clients draw them.
 */
public final class LimbBodies {

    /** The giant's renderer draws a zombie six times as big. */
    private static final float GIANT_SCALE = 6.0F;
    /** And the cave spider's, a smaller spider. */
    private static final float CAVE_SPIDER_SCALE = 0.7F;
    /** The player renderer's own scale, and the illagers' (other mobs are drawn at 1). */
    private static final float PLAYER_MODEL_SCALE = 0.9375F;

    private static final float ENDERMAN_TORSO_TOP = -14.0F;
    private static final float CREEPER_TORSO_TOP = 6.0F;

    private LimbBodies() {}

    /** What {@code entity} is made of, or null if it cannot lose its limbs. */
    @Nullable
    public static BodyKind kind(Entity entity) {
        if (entity instanceof Player) return BodyKind.FLESH;
        //? if >=26.1 {
        /*if (entity instanceof net.minecraft.world.entity.Avatar) return BodyKind.FLESH;
        *///?}
        if (entity instanceof AbstractSkeleton) return BodyKind.BONE;
        if (entity instanceof ArmorStand) return BodyKind.WOOD;
        if (entity instanceof Warden) return BodyKind.FLESH;
        //? if forge && <1.20.5 {
        /*if (entity instanceof net.minecraft.world.entity.PathfinderMob && KnockerBodies.matches(entity)) return BodyKind.FLESH;
        HostileRig rig = HostileRig.of(entity);
        if (rig != null) return rig == HostileRig.THRASHER ? BodyKind.BONE : BodyKind.FLESH;
        *///?}
        if (entity instanceof IronGolem) return BodyKind.IRON;
        if (entity instanceof Spider) return BodyKind.CHITIN;
        if (entity instanceof Zombie || entity instanceof Giant || entity instanceof AbstractPiglin || entity instanceof AbstractIllager
                || isVillagerLike(entity) || entity instanceof EnderMan) {
            return BodyKind.FLESH;
        }
        if (entity instanceof Creeper) return BodyKind.POWDER;
        return null;
    }

    /** Whether {@code entity} is modelled as a villager: robed, its arms crossed. */
    public static boolean isVillagerLike(Entity entity) {
        return entity instanceof AbstractVillager || entity instanceof Witch;
    }

    /** How {@code entity}, which can lose its limbs, is built. */
    public static BodyPlan plan(Entity entity) {
        if (entity instanceof IronGolem) return BodyPlan.GOLEM;
        if (entity instanceof Creeper) return BodyPlan.CREEPER;
        if (entity instanceof Spider) return BodyPlan.SPIDER;
        return BodyPlan.HUMANOID;
    }

    /** How thick and long the limbs of {@code entity} are. */
    public static LimbBuild build(Entity entity) {
        if (entity instanceof AbstractSkeleton || HostileRig.of(entity) == HostileRig.THRASHER) return LimbBuild.SKELETON;
        if (entity instanceof EnderMan) return LimbBuild.ENDERMAN;
        if (entity instanceof Warden) return LimbBuild.WARDEN;
        if (entity instanceof IronGolem) return LimbBuild.GOLEM;
        if (entity instanceof Spider) return LimbBuild.SPIDER;
        return entity instanceof ArmorStand ? LimbBuild.ARMOR_STAND : LimbBuild.PLAYER;
    }

    public static float axis(Entity entity, Limb limb) {
        return entity instanceof Warden ? WardenBody.axis(limb) : limb.axisX(false);
    }

    public static boolean canLoseLimbs(Entity entity) {
        return kind(entity) != null;
    }

    /** Whether a player can grab {@code entity} (hold it up, or climb on it: {@link BodyPlan#hold}): any body that can lose its limbs, but the giant. */
    public static boolean canBeGrabbed(Entity entity) {
        return canLoseLimbs(entity) && !(entity instanceof Giant);
    }

    /** Where the top of {@code entity}'s torso is in its model (pixels, y down): 0, but for the endermen, taller, and the creepers, shorter. */
    public static float torsoTop(Entity entity) {
        HostileRig rig = HostileRig.of(entity);
        if (rig != null) return rig.pivot(Limb.HEAD).y();
        if (entity instanceof Warden) return WardenBody.NECK;
        if (entity instanceof IronGolem) return GolemBody.TORSO_TOP;
        if (entity instanceof Creeper) return CREEPER_TORSO_TOP;
        return (entity instanceof EnderMan) ? ENDERMAN_TORSO_TOP : 0.0F;
    }

    /** Where {@code limb} of {@code entity} hangs in its model (pixels): a player's, but for the iron golem's own. */
    public static Vector3fc pivot(Entity entity, Limb limb) {
        HostileRig rig = HostileRig.of(entity);
        if (rig != null) return rig.pivot(limb);
        if (entity instanceof Warden) return WardenBody.pivot(limb);
        return entity instanceof IronGolem ? GolemBody.pivot(limb) : limb.pivot();
    }

    /**
     * The scale of {@link BodyFrame} for {@code entity}'s model: a player's own scale; a mob but an
     * illager, a villager or a witch is drawn without the player's 0.9375, half as big as a baby (or a small armour stand), and the giant six
     * times as big.
     */
    public static float frameScale(LivingEntity entity) {
        //? if >=26.1 {
        /*boolean avatar = entity instanceof net.minecraft.world.entity.Avatar;
        *///?} else {
        boolean avatar = entity instanceof Player;
        //?}
        if (avatar || entity instanceof AbstractIllager) return entity.getScale();
        //? if >=26.1 {
        /*// A baby villager has a model of its own, drawn at 1.
        if (isVillagerLike(entity) && !entity.isBaby()) return entity.getScale();
        *///?} else {
        if (isVillagerLike(entity)) return entity.getScale() * ageScale(entity);
        //?}
        float model = entity instanceof Giant ? GIANT_SCALE : entity instanceof CaveSpider ? CAVE_SPIDER_SCALE : 1.0F;
        return entity.getScale() * ageScale(entity) * model / PLAYER_MODEL_SCALE;
    }

    /** A baby's size, which {@code getScale} leaves out since 1.20.5 (and counts in before). */
    private static float ageScale(LivingEntity entity) {
        //? if >=1.20.5 {
        return entity.getAgeScale();
        //?} else {
        /*return 1.0F;
        *///?}
    }
}
