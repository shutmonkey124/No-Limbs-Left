package fr.nolimbsleft.client.pose;

import fr.nolimbsleft.limb.Limb;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The hand-over-hand crawl of a player without legs, lying on the ground ({@code limb.Crawling}): where
 * each hand goes, in pixels of the lying model (y towards the feet, z towards the back, which is up),
 * from how far the player has crawled. With both arms, one hand pulls along the ground while the other
 * comes forward above it; with one, the hand pulls, then comes back quickly. A pulling hand moves back
 * as fast as the body moves forward, so it stays put on the ground. Seen the same by every client,
 * since every client knows how far a player has gone. Read by the drawing of each generation; draws
 * nothing.
 */
public final class CrawlStroke {

    /** Vanilla's walk animation goes forward by 4 for every block travelled (slower than a quarter block a tick). */
    private static final float WALK_ANIMATION_PER_BLOCK = 4.0F;

    private CrawlStroke() {}

    /** How far below vanilla's the lying model is drawn (blocks, for a scale of 1), to lie on the ground. */
    public static double bodyDrop() {
        return PoseTuning.CRAWL_BODY_DROP;
    }

    /**
     * Where {@code arm}'s hand goes (model pixels), {@code walkAnimation} being the player's
     * walk animation position and {@code bothArms} whether the other arm is there too.
     */
    public static Vector3f hand(Limb arm, float walkAnimation, boolean bothArms) {
        float stroke = PoseTuning.CRAWL_REACH + PoseTuning.CRAWL_PULL_BACK;
        float pullShare = bothArms ? 0.5F : PoseTuning.ONE_ARM_CRAWL_PULL_SHARE;
        float crawled = walkAnimation / WALK_ANIMATION_PER_BLOCK / Limb.PIXEL;
        float phase = crawled / (stroke / pullShare) + (bothArms && !arm.isRight() ? 0.5F : 0.0F);
        phase -= Mth.floor(phase);

        Vector3f pivot = new Vector3f(arm.pivot());
        float ahead = pivot.y - PoseTuning.CRAWL_REACH;
        float behind = pivot.y + PoseTuning.CRAWL_PULL_BACK;
        float y;
        float lift;
        if (phase < pullShare) {
            y = Mth.lerp(phase / pullShare, ahead, behind);
            lift = 0;
        } else {
            float t = (phase - pullShare) / (1 - pullShare);
            float eased = t * t * (3 - 2 * t);
            y = Mth.lerp(eased, behind, ahead);
            lift = PoseTuning.CRAWL_HAND_LIFT * Mth.sin(t * Mth.PI);
        }
        float out = Mth.lerp((y - ahead) / (behind - ahead), PoseTuning.CRAWL_HAND_OUT_AHEAD, PoseTuning.CRAWL_HAND_OUT_BEHIND);
        if (arm.isRight()) out = -out;
        return new Vector3f(pivot.x + out, y, pivot.z + PoseTuning.CRAWL_HAND_GROUND + lift);
    }
}
