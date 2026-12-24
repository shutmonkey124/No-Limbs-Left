package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.gore.HeadPlacement;
import fr.nolimbsleft.client.gore.SeveredLimbDrawing;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

/**
 * What a grabber tears off a spider, from their hand to its own flight, as this client sees it: each leg goes on from where the hand had
 * it (its head as any other: {@code gore.Decapitations}). The second leg of a pair gives way the moment the server's shows up: no frame has both, or neither.
 * Called by {@link GrabClient}.
 */
final class SpiderHandOver {

    private SpiderHandOver() {}

    /** The start of a frame, before any entity is placed for it. */
    static void beginFrame(GrabClient.Hold hold, ClientLevel level, float partialTick) {
        if (hold.tearing == null || hold.tearing.isHead() || Float.isNaN(hold.snapAt)) return;
        if (!(level.getEntity(hold.heldId) instanceof LivingEntity spider) || !(level.getEntity(hold.grabberId) instanceof Player grabber)) return;
        if (!hold.limbHandedOver) hold.limbHandedOver = handOver(hold, level, spider, grabber, false, partialTick)
                || GrabClient.time(partialTick) - hold.snapAt > GrabAnimationTuning.HAND_OVER_TICKS;
        if (Float.isNaN(hold.secondSnapAt) && handOver(hold, level, spider, grabber, true, partialTick)) secondGone(hold, spider);
    }

    /** The second leg gives way now. */
    static void secondGone(GrabClient.Hold hold, LivingEntity spider) {
        hold.secondSnapAt = GrabClient.time(0.0F);
        TearEffects.tearSecond(spider, hold.tearing);
    }

    private static boolean handOver(GrabClient.Hold hold, ClientLevel level, LivingEntity spider, Player grabber, boolean second, float partialTick) {
        SeveredLimb leg = find(level, spider, hold.tearing, second);
        if (leg == null) return false;
        GrabScene scene = GrabScene.compute(hold, grabber, spider, partialTick);
        goOn(leg, scene.spider.piece(scene.heldFrame, second, drawnPoint(leg)), partialTick);
        return true;
    }

    private static void goOn(SeveredLimb severed, @Nullable HeadPlacement at, float partialTick) {
        if (at != null) SeveredLimbDrawing.goOnFrom(severed, at.center(), at.rotation(), partialTick);
    }

    private static Vector3fc drawnPoint(SeveredLimb severed) {
        return SeveredLimbDrawing.drawnPoint(severed);
    }

    /** What has just come off {@code spider}; null if this client has not heard of it yet. */
    @Nullable
    private static SeveredLimb find(ClientLevel level, LivingEntity spider, Limb limb, boolean second) {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb() == limb && severed.isSecond() == second
                    && severed.tickCount <= GrabAnimationTuning.HAND_OVER_TICKS && severed.owner().equals(spider.getUUID())) return severed;
        }
        return null;
    }
}
