package fr.nolimbsleft.limb;

import fr.nolimbsleft.ragdoll.Blow;
import fr.nolimbsleft.ragdoll.Pusher;
import fr.nolimbsleft.ragdoll.RagdollWorld;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * A client's own run of a {@link SeveredLimb}'s {@link LimbRagdoll}, kept to the server's. What the server says ({@link #follow}) is
 * compared with what this client had after as many ticks; if they differ, it goes on from the server's, over again up
 * to now, and what is drawn joins it over a few ticks: a gap that closes, not a jump.
 *
 * <p>Its own player's kicks show here at once. Until the server has seen one, what it says of the time after is not listened
 * to; then it is known how far ahead of the server's this client is.
 */
public final class LimbPrediction {

    /** How many of its last ticks it remembers: more than it goes over again. */
    private static final int REMEMBERED = 32;

    private final LimbRagdoll body;
    /** How many ticks it has had here; with {@link #ahead}, the server's count of them. */
    private int ticks;
    private int ahead;
    /** What the server said last: after how many of its ticks, and of which kick. */
    private int toldAt;
    private int toldKick;
    /** The tick of this player's kick the server has not seen yet, -1: none. */
    private int waitingSince = -1;
    private int touchedAt = -LimbTuning.KICK_WAIT;
    /** When a kick it had not felt was heard of. */
    private int heardAt = -LimbTuning.KICK_WAIT;
    /** Compares itself with what the server said last, though it is not new. */
    private boolean unsure;
    /** The last word it was put right to: not twice to the same, it may settle a hair off it each time. */
    private int rightedTo = -1;

    /** By {@link #ticks}: how it ended each, who pushed it, and how its player struck it. */
    private final LimbState[] past = new LimbState[REMEMBERED];
    private final List<List<Pusher>> pastPushers = new ArrayList<>(Collections.nCopies(REMEMBERED, List.<Pusher>of()));
    private final List<List<Blow>> pastBlows = new ArrayList<>(Collections.nCopies(REMEMBERED, List.<Blow>of()));

    /** How far from its place, its turn and its bend it is drawn, at the start and the end of this tick. */
    private final Vector3d offsetBefore = new Vector3d();
    private final Vector3d offset = new Vector3d();
    private final Quaternionf offTurnBefore = new Quaternionf();
    private final Quaternionf offTurn = new Quaternionf();
    private float offBendBefore;
    private float offBend;

    /** {@code body}, already put as the server says it was {@code at} ticks after it was torn off, last kicked at {@code kick}. */
    public LimbPrediction(LimbRagdoll body, int at, int kick) {
        this.body = body;
        this.ahead = this.toldAt = at;
        this.toldKick = kick;
        past[0] = body.state();
    }

    /** The server's count of its ticks. */
    public int age() {
        return ticks + ahead;
    }

    // --- Each tick: first this, then the tick itself, then ticked ---

    /** The server's last word: {@code said}, {@code at} ticks after it was torn off, last kicked at {@code kick}. Whether someone else just kicked it. */
    public boolean follow(Supplier<LimbState> said, int at, int kick, RagdollWorld world) {
        boolean kicked = heed(said, at, kick, world);
        offsetBefore.set(offset);
        offTurnBefore.set(offTurn);
        offBendBefore = offBend;
        offset.mul(LimbTuning.CORRECTION_KEPT);
        new Quaternionf().slerp(offTurnBefore, (float) LimbTuning.CORRECTION_KEPT, offTurn);
        offBend *= (float) LimbTuning.CORRECTION_KEPT;
        return kicked;
    }

    private boolean heed(Supplier<LimbState> word, int at, int kick, RagdollWorld world) {
        boolean fresh = at != toldAt;
        boolean newKick = kick != toldKick;
        boolean own = false;
        if (waitingSince >= 0) {
            if (newKick) {
                own = true;
                ahead = kick - waitingSince;
                waitingSince = -1;
            } else if (ticks - waitingSince > LimbTuning.KICK_WAIT) {
                // The server never saw it: as it said last.
                waitingSince = -1;
                unsure = true;
            } else if (at - ahead >= waitingSince) {
                return false;
            }
        }
        LimbState said = fresh || unsure ? word.get() : null;
        boolean check = said != null && (fresh || said.asleep());
        toldAt = at;
        toldKick = kick;
        unsure = false;
        if (check) check(said, at, fresh, world);
        if (newKick && !own) heardAt = ticks;
        return newKick && !own && ticks - touchedAt > LimbTuning.KICK_WAIT;
    }

    private void check(LimbState said, int at, boolean fresh, RagdollWorld world) {
        int since = ticks + ahead - at;
        if (said.asleep() || since < 0 || since > Math.min(ticks, LimbTuning.MAX_REPLAY)) {
            if (fresh) ahead = at - ticks;
            since = 0;
        }
        if (past[(ticks - since) % REMEMBERED].isNear(said, LimbTuning.SAME_PLACE, LimbTuning.SAME_ANGLE)) return;
        rightedTo = at;
        Vector3d drawnAt = place(1.0, new Vector3d());
        Quaternionf drawnTurn = turn(1.0F, new Quaternionf());
        float drawnBend = bend(1.0F);
        body.set(said);
        past[(ticks - since) % REMEMBERED] = said;
        for (int tick = ticks - since + 1; tick <= ticks; tick++) {
            body.tick(world, pastPushers.get(tick % REMEMBERED), pastBlows.get(tick % REMEMBERED));
            past[tick % REMEMBERED] = body.state();
        }
        drawFrom(drawnAt, drawnTurn, 1.0F);
        offBend = offBendBefore = drawnBend - body.bend(1.0);
        if (offset.length() <= LimbTuning.MAX_CORRECTION) return;
        offset.zero();
        offTurn.identity();
        offBend = 0.0F;
    }

    /** It has had its tick, {@code pushers} about, {@code touched} by them, {@code kicked}: for the first time in a while; it {@code fellAsleep}. */
    public void ticked(List<Pusher> pushers, boolean touched, boolean kicked, boolean fellAsleep) {
        ticked(pushers, List.of(), touched, kicked, fellAsleep);
    }

    /** The same, its player having struck {@code blows} on it. */
    public void ticked(List<Pusher> pushers, List<Blow> blows, boolean touched, boolean kicked, boolean fellAsleep) {
        ticks++;
        past[ticks % REMEMBERED] = body.state();
        pastPushers.set(ticks % REMEMBERED, pushers);
        pastBlows.set(ticks % REMEMBERED, blows);
        if (touched) touchedAt = ticks;
        // Heard of just before it is felt here, it is the same one.
        if (waitingSince < 0 && (!blows.isEmpty() || kicked && ticks - heardAt > LimbTuning.KICK_APART)) waitingSince = ticks;
        unsure |= fellAsleep && rightedTo != toldAt;
    }

    // --- Drawing ---

    /** From here on it is drawn from {@code place}, turned by {@code turn}, joining its own over the next ticks. */
    public void drawFrom(Vector3dc place, Quaternionfc turn, float partialTick) {
        place.sub(body.place(partialTick, new Vector3d()), offset);
        offsetBefore.set(offset);
        offTurn.set(turn).mul(body.turn(partialTick, new Quaternionf()).conjugate());
        offTurnBefore.set(offTurn);
    }

    /** As {@link LimbRagdoll#place}, as drawn. */
    public Vector3d place(double partialTick, Vector3d into) {
        return body.place(partialTick, into).add(offsetBefore.lerp(offset, partialTick, new Vector3d()));
    }

    public Quaternionf turn(float partialTick, Quaternionf into) {
        return offTurnBefore.slerp(offTurn, partialTick, new Quaternionf()).mul(body.turn(partialTick, new Quaternionf()), into);
    }

    public float bend(float partialTick) {
        return body.bend(partialTick) + offBendBefore + (offBend - offBendBefore) * partialTick;
    }
}
