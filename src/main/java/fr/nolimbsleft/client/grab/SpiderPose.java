package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.gore.HeadPlacement;
import fr.nolimbsleft.client.mob.SpiderParts;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.SpiderBody;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * How a grab has a spider's legs and head this frame ({@link SpiderScene} fills it in, a part of its {@link GrabScene}): each leg's
 * turn, the pair being torn off, leg by leg, and the head, on or off in the hand. The renderer poses the model by it and draws what is torn
 * ({@code client.gore.SpiderGore}).
 */
public final class SpiderPose {

    /** Each leg's {@code ModelPart} angles (radians), how far it is pulled from its hip (model pixels), and stretched. */
    final Vector3f[] legs = new Vector3f[SpiderBody.LEGS];
    final Vector3f[] pulled = new Vector3f[SpiderBody.LEGS];
    final float[] stretch = new float[SpiderBody.LEGS];
    /** The pair being torn off, or just gone; each of its two legs' tear, in the order they go (null: not its turn yet). */
    @Nullable
    Limb tornPair;
    final LimbTear[] tears = new LimbTear[2];
    /** Where the pull has, or had as it went, each of the two (its hanging space): turned so in the model, its hip there. */
    final Quaternionf[] pieceTurn = new Quaternionf[2];
    final Vector3f[] pieceHip = new Vector3f[2];
    /** The head pulled from its place (model pixels), its turn in the model, and how much the grab holds it. */
    final Vector3f headOffset = new Vector3f();
    Quaternionf headTurn = new Quaternionf();
    float headWeight;
    @Nullable
    HeadTear headTear;
    /** Off, and as far as this client knows, still in the grabber's hand. */
    boolean headInHand;

    /** Whether {@code leg} is still on the body, whose pair the server says is there or not. */
    public boolean isOn(int leg, boolean pairPresent) {
        if (SpiderBody.pair(leg) != tornPair) return pairPresent;
        LimbTear tear = tears[SpiderBody.isSecond(leg) ? 1 : 0];
        if (tear != null) return !tear.isSnapped();
        // The second, before the hand comes for it.
        return true;
    }

    /** The tear of the first or the {@code second} leg of the pair being torn off, once it opens; null: there is nothing torn to draw. */
    @Nullable
    public LimbTear openTear(boolean second) {
        LimbTear tear = tears[second ? 1 : 0];
        return tear != null && tear.isOpen() ? tear : null;
    }

    /** Whether {@code leg} is drawn in two pieces, torn, rather than by its model. */
    public boolean isTorn(int leg) {
        return SpiderBody.pair(leg) == tornPair && openTear(SpiderBody.isSecond(leg)) != null;
    }

    @Nullable
    public HeadTear headTear() {
        return headTear;
    }

    /** Poses {@code parts}, as vanilla has them, by {@code weight} (0 to 1) of the way to this; each part handed to {@code remember} first. */
    public void pose(SpiderParts parts, float weight, Consumer<ModelPart> remember) {
        if (weight <= 0.0F) return;
        for (int leg = 0; leg < legs.length; leg++) {
            ModelPart part = parts.legs()[leg];
            remember.accept(part);
            part.xRot = Mth.lerp(weight, part.xRot, legs[leg].x);
            part.yRot = Mth.lerp(weight, part.yRot, legs[leg].y);
            part.zRot = Mth.lerp(weight, part.zRot, legs[leg].z);
            part.xScale *= Mth.lerp(weight, 1.0F, stretch[leg]);
            part.setPos(part.x + pulled[leg].x * weight, part.y + pulled[leg].y * weight, part.z + pulled[leg].z * weight);
        }
        ModelPart head = parts.head();
        remember.accept(head);
        float held = headWeight * weight;
        Quaternionf own = new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot);
        Vector3f angles = own.slerp(headTurn, held).getEulerAnglesZYX(new Vector3f());
        head.setRotation(angles.x, angles.y, angles.z);
        head.setPos(head.x + headOffset.x * held, head.y + headOffset.y * held, head.z + headOffset.z * held);
    }

    /** Where the first or {@code second} leg of the pair is in {@code frame}: {@code center} (its hanging space) in the world, turned as {@code limb.SeveredLimb} is; null if no pull has it. */
    @Nullable
    HeadPlacement piece(HeldFrame frame, boolean second, Vector3fc center) {
        int i = second ? 1 : 0;
        if (pieceTurn[i] == null) return null;
        return placed(frame, pieceTurn[i], pieceHip[i], center);
    }

    /** Where the head is in {@code frame}, the same way. */
    HeadPlacement head(HeldFrame frame, Vector3fc center) {
        return placed(frame, new Quaternionf(headTurn).mul(SpiderBody.hanging(Limb.HEAD)), new Vector3f(SpiderBody.NECK).add(headOffset), center);
    }

    private static HeadPlacement placed(HeldFrame frame, Quaternionf turn, Vector3f pivot, Vector3fc center) {
        return new HeadPlacement(frame.toWorld(turn.transform(new Vector3f(center)).add(pivot)), SpiderBody.thrown(frame.rotation(new Quaternionf()), turn), frame.scale());
    }
}
