package fr.nolimbsleft.client.blow;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.BloodLook;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.network.BlowPayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.Struck;
import fr.nolimbsleft.ragdoll.Blow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The attack button on what is left of a body: a torn-off limb or head, a corpse, half of one. The first of them under the crosshair,
 * nearer than what the game would hit, takes the blow in place of it ({@code mixin.client.MinecraftMixin}): it goes off
 * the way it was struck, by where it was struck ({@code ragdoll.Ragdoll#strike}). It shows here at once; the
 * server is told, moves the limbs, and tells the others ({@link #seen}).
 */
public final class Blows {

    private static final UUID NOBODY = new UUID(0L, 0L);
    /** From this strength on, a blow is heard as a strong one. */
    private static final double STRONG = 0.8;
    private static final int DROPS = 7;
    private static final RandomSource RANDOM = RandomSource.create();

    /** The button that struck is still down: it does not go on to dig what was behind. */
    private static boolean spent;

    private Blows() {}

    /** The attack button has just been pressed; whether something was struck, and the game is to do nothing of it. */
    public static boolean attack(Minecraft mc) {
        LocalPlayer player = mc.player;
        spent = false;
        if (player == null || mc.level == null || player.isSpectator() || player.isHandsBusy() || GrabClient.isHolding(player) || GrabClient.isHeld(player)) return false;
        Vec3 eyes = player.getEyePosition();
        Vec3 way = player.getViewVector(1.0F);
        double reach = LimbTuning.BLOW_REACH * Math.max(1.0F, player.getScale());
        HitResult ahead = mc.hitResult;
        if (ahead != null && ahead.getType() != HitResult.Type.MISS) reach = Math.min(reach, ahead.getLocation().distanceTo(eyes));
        double charge = player.getAttackStrengthScale(0.5F);
        double strength = (LimbTuning.BLOW_TIRED + (1.0 - LimbTuning.BLOW_TIRED) * charge * charge) * (player.isSprinting() ? LimbTuning.BLOW_SPRINTING : 1.0);
        Struck struck = aim(mc.level, eyes, way, reach, strength);
        if (struck == null) return false;
        spent = true;
        //? if >=26.1 {
        /*player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
        *///?} else {
        player.swing(InteractionHand.MAIN_HAND);
        //?}
        player.resetAttackStrengthTicker();
        BodyKind kind = land(mc.level, struck, true);
        if (kind != null) effects(mc.level, struck, kind);
        ModNetwork.sendToServer(new BlowPayload(struck));
        return true;
    }

    /** Whether the attack button, held {@code down}, has struck something and is not to dig. */
    public static boolean isSpent(boolean down) {
        spent &= down;
        return spent;
    }

    /** What is left of a body that is first met from {@code eyes} along {@code way}, and the blow it takes; null: nothing. */
    @Nullable
    private static Struck aim(ClientLevel level, Vec3 eyes, Vec3 way, double reach, double strength) {
        Struck nearest = null;
        for (var entity : level.entitiesForRendering()) {
            if (!(entity instanceof SeveredLimb limb) || limb.distanceToSqr(eyes) > 4.0 * reach * reach + 64.0) continue;
            Blow.Aim aim = limb.aim(eyes, way, reach);
            if (aim == null) continue;
            reach = aim.distance();
            nearest = struck(Struck.What.LIMB, limb.getId(), NOBODY, aim, eyes, way, strength);
        }
        Corpses.Aimed corpse = Corpses.aim(eyes, way, reach);
        if (corpse != null) {
            reach = corpse.aim().distance();
            nearest = struck(Struck.What.CORPSE, -1, corpse.dead().getUUID(), corpse.aim(), eyes, way, strength);
        }
        SplitRemains.Aimed half = SplitRemains.aim(eyes, way, reach);
        if (half == null) return nearest;
        return struck(half.side() > 0.0F ? Struck.What.LEFT_HALF : Struck.What.RIGHT_HALF, -1, half.body().getUUID(), half.aim(), eyes, way, strength);
    }

    private static Struck struck(Struck.What what, int limb, UUID owner, Blow.Aim aim, Vec3 eyes, Vec3 way, double strength) {
        return new Struck(what, limb, owner, aim.strike(way.x, way.y, way.z, strength), eyes.add(way.scale(aim.distance())));
    }

    /** Another player has struck something, as the server says. */
    public static void seen(Struck struck) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        BodyKind kind = land(level, struck, false);
        if (kind != null) effects(level, struck, kind);
    }

    /** What was struck takes the blow, but for a limb struck by another player, whose motion is the server's to say. Returns what it is made of, null if it is not here. */
    @Nullable
    private static BodyKind land(ClientLevel level, Struck struck, boolean own) {
        LivingEntity body = switch (struck.what()) {
            case LIMB -> {
                if (!(level.getEntity(struck.limb()) instanceof SeveredLimb limb)) yield null;
                if (own) limb.strike(struck.blow());
                yield null;
            }
            case CORPSE -> Corpses.strike(struck.owner(), struck.at(), struck.blow());
            case LEFT_HALF -> SplitRemains.strike(struck.owner(), 1.0F, struck.at(), struck.blow());
            case RIGHT_HALF -> SplitRemains.strike(struck.owner(), -1.0F, struck.at(), struck.blow());
        };
        if (body != null) return TearEffects.kindOf(body);
        return level.getEntity(struck.limb()) instanceof SeveredLimb limb ? limb.bodyKind() : null;
    }

    private static void effects(ClientLevel level, Struck struck, BodyKind kind) {
        Vec3 at = struck.at();
        double strength = struck.blow().strength();
        var blow = strength > 1.0 ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : strength > STRONG ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_WEAK;
        level.playLocalSound(at.x, at.y, at.z, blow, SoundSource.PLAYERS, 0.8F, 0.9F + 0.2F * RANDOM.nextFloat(), false);
        level.playLocalSound(at.x, at.y, at.z, SeveredLimb.hitSound(kind), SoundSource.NEUTRAL, (float) Math.min(1.0, 0.4 + 0.5 * strength), 0.7F + 0.3F * RANDOM.nextFloat(), false);
        if (!kind.bleeds() || !ClientConfig.gore()) return;
        Vec3 way = new Vec3(struck.blow().wayX(), 0.4, struck.blow().wayZ());
        Blood.burst(BloodLook.of(kind), at, way, Vec3.ZERO, (int) Math.round(DROPS * strength), 0);
    }
}
