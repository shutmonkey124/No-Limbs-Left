package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.grab.TearResistance.Kind;
import fr.nolimbsleft.client.grab.TearResistance.Stage;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.grab.TearTimes;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * An arm or a leg being torn off, at one moment: how hard the hand pulls, how far the limb has come out
 * of its joint, and what still holds it. The pull takes up the slack; the joint holds, the body dragged
 * along; it pops out, the cloth and the skin beginning to split round it; the muscle rips; the last
 * tendons stretch and snap one after another; then the server takes the limb off. Bone and wood do not
 * stretch: they crack open in the same stages, by much less. After the snap, the body and the shoulder
 * spring back. Worked out by {@link GrabScene} from the time alone; read by {@code gore.LimbTearRenderer},
 * which draws the limb in two pieces from the moment it {@link #isOpen}, and by {@link LimbTearEvents}.
 */
public final class LimbTear {

    /** What the joint does as each stage begins, in the order of the tables' stages. */
    enum Event { SLACK, JOINT_HOLDS, JOINT_POPS, SKIN_TEARS, MUSCLE_RIPS, TENDONS_HOLD, LAST_GIVES }

    private static final Stage[] ARM = {
            new Stage(Kind.STRAIN, 3.0F, 0.0F, 0.55F),
            new Stage(Kind.STRAIN, 4.0F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.5F, 0.2F, 0.25F),
            new Stage(Kind.STRAIN, 3.5F, 0.34F, 0.95F),
            new Stage(Kind.GIVE, 1.5F, 0.6F, 0.35F),
            new Stage(Kind.STRAIN, 3.5F, 0.82F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F),
    };
    private static final Stage[] LEG = {
            new Stage(Kind.STRAIN, 3.5F, 0.0F, 0.5F),
            new Stage(Kind.STRAIN, 6.0F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.5F, 0.17F, 0.3F),
            new Stage(Kind.STRAIN, 5.0F, 0.32F, 1.0F),
            new Stage(Kind.GIVE, 1.5F, 0.56F, 0.4F),
            new Stage(Kind.STRAIN, 4.5F, 0.8F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F),
    };
    private static final Stage[] BRITTLE = {
            new Stage(Kind.STRAIN, 3.5F, 0.0F, 0.7F),
            new Stage(Kind.STRAIN, 4.0F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.35F, 0.35F),
            new Stage(Kind.STRAIN, 4.0F, 0.4F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.75F, 0.4F),
            new Stage(Kind.STRAIN, 3.5F, 0.8F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F),
    };
    private static final TearResistance ARM_FLESH = new TearResistance(GrabTuning.ARM_TENSION_TICKS, ARM);
    private static final TearResistance LEG_FLESH = new TearResistance(GrabTuning.LEG_TENSION_TICKS, LEG);
    private static final TearResistance ARM_BRITTLE = new TearResistance(GrabTuning.ARM_TENSION_TICKS, BRITTLE);
    private static final TearResistance LEG_BRITTLE = new TearResistance(GrabTuning.LEG_TENSION_TICKS, BRITTLE);

    /** Iron holds, groaning, far longer than it takes to give: a rivet, a plate, then the core. */
    private static final Stage[] IRON = {
            new Stage(Kind.STRAIN, 5.0F, 0.0F, 0.6F),
            new Stage(Kind.STRAIN, 9.0F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.28F, 0.4F),
            new Stage(Kind.STRAIN, 7.0F, 0.36F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.66F, 0.45F),
            new Stage(Kind.STRAIN, 8.0F, 0.78F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F),
    };
    private static final TearResistance ARM_IRON = new TearResistance(TearTimes.of(BodyKind.IRON).tension(Limb.RIGHT_ARM), IRON);
    private static final TearResistance LEG_IRON = new TearResistance(TearTimes.of(BodyKind.IRON).tension(Limb.RIGHT_LEG), IRON);

    private final Limb limb;
    private final BodyKind kind;
    private final Vector3fc pull;
    private final TearResistance resistance;
    private final TearResistance.State state;
    /** Ticks into the pull (up to the snap), negative before it. */
    private final float pulledFor;
    /** Ticks since the limb went, negative while it is still on. */
    private final float sinceSnap;
    /** How much the hand has the limb (0 to 1). */
    final float grip;
    /** How far the body is dragged along the pull (model pixels). */
    final float bodyDrag;
    /** How far the body is turned and leant to the pull (0 to 1), and how hard it is being pulled, trembling (0 to 1). */
    final float twist;
    final float tension;
    /** How far the grabber braces against the pull: feet apart, the other hand pushing on the body (0 to 1). */
    final float brace;
    /** How much the pain throws the held body's head back (0 to 1). */
    final float agony;
    private final float stretch;
    private final Vector3f offset = new Vector3f();
    /** The limb's turn askew once out of its joint, and what is left on the body's turn as the limb sees it. */
    private final Quaternionf askewTurn = new Quaternionf();
    private final Quaternionf stumpInPiece = new Quaternionf();

    /**
     * {@code limb} of a body made of {@code kind}, {@code since} ticks after the hand went for it (as far as
     * the snap, once it has snapped), {@code sinceSnap} ticks after it went (negative: it has not).
     */
    LimbTear(Limb limb, BodyKind kind, float since, float sinceSnap) {
        this(limb, kind, since, sinceSnap, GrabGeometry.pullDirection(kind, limb));
    }

    /** The same, pulled towards {@code pull} (model space, unit). */
    LimbTear(Limb limb, BodyKind kind, float since, float sinceSnap, Vector3fc pull) {
        this.pull = pull;
        this.limb = limb;
        this.kind = kind;
        this.sinceSnap = sinceSnap;
        TearTimes times = TearTimes.of(kind);
        resistance = switch (kind) {
            case FLESH, CHITIN -> limb.isArm() ? ARM_FLESH : LEG_FLESH;
            case IRON -> limb.isArm() ? ARM_IRON : LEG_IRON;
            default -> limb.isArm() ? ARM_BRITTLE : LEG_BRITTLE;
        };
        pulledFor = since - times.pullStart(limb);
        state = resistance.at(Math.max(0.0F, pulledFor));
        grip = GrabScene.smooth(since / times.reach(limb));

        float push = GrabAnimationTuning.WINDUP_PUSH * (pulledFor < 0.0F
                ? Mth.sin(Mth.HALF_PI * GrabScene.smooth((since - times.reach(limb)) / times.windup()))
                : 1.0F - GrabScene.smooth(pulledFor / GrabAnimationTuning.SLACK_TICKS));
        float strain = state.strain();
        float opening = state.opening();
        // Given way, the body springs back from the pull, once.
        float recoil = GrabAnimationTuning.GIVE_RECOIL * dampedSwing(state.sinceGive(), GrabAnimationTuning.GIVE_RECOIL_PERIOD);
        float drag = (limb.isArm() ? GrabAnimationTuning.ARM_DRAG : GrabAnimationTuning.LEG_DRAG)
                * Mth.lerp(GrabAnimationTuning.STRAIN_DRAG_SHARE, opening, strain) - recoil;
        float pulling = GrabScene.smooth(pulledFor / GrabAnimationTuning.BRACE_TICKS);
        float turned = pulling * (0.55F + 0.45F * strain);

        float left = 1.0F;
        float sway = 1.0F;
        if (isSnapped()) {
            left = 1.0F - GrabScene.smooth(sinceSnap / (GrabTuning.TEAR_FOLLOW_TICKS + GrabTuning.TEAR_RETURN_TICKS));
            sway = (float) Math.exp(-sinceSnap / GrabAnimationTuning.SNAP_SWAY_DAMPING)
                    * Mth.cos(Mth.TWO_PI * sinceSnap / GrabAnimationTuning.SNAP_SWAY_PERIOD) * left;
        }
        bodyDrag = (push * GrabAnimationTuning.BODY_PUSH_SHARE + drag) * sway;
        twist = turned * sway;
        tension = strain * (isSnapped() ? 1.0F - GrabScene.smooth(sinceSnap / GrabTuning.TEAR_FOLLOW_TICKS) : 1.0F);
        brace = pulling * left;
        agony = pulling * (0.6F + 0.4F * strain) * left;

        boolean flesh = kind.isSoft();
        stretch = 1.0F + (flesh ? GrabAnimationTuning.LIMB_STRETCH * strain * (1.0F - opening) : 0.0F) / (limb.endY() - limb.topY());
        if (opening <= 0.0F) return;
        // Out of its joint, the limb slips a little aside, and hangs askew.
        float slipped = GrabScene.smooth(opening / GrabAnimationTuning.SLIP_OPENING);
        Vector3f aside = new Vector3f(pull).cross(0.0F, 0.0F, 1.0F).normalize();
        Vector3f across = new Vector3f(pull).cross(aside).normalize();
        float slip = GrabAnimationTuning.SLIP_MIN + (flesh ? GrabAnimationTuning.JOINT_SLIP : GrabAnimationTuning.CRACK_SLIP) * slipped;
        offset.set(pull).mul(gap()).add(aside.mul(slip)).add(new Vector3f(across).mul(0.6F * slip));
        float askew = (flesh ? GrabAnimationTuning.JOINT_ASKEW : GrabAnimationTuning.CRACK_ASKEW) * slipped * Mth.DEG_TO_RAD;
        askewTurn.rotationAxis(limb.isRight() ? askew : -askew, across.x, across.y, across.z);
    }

    /** A swing out and back, dying away: 0 at 0, first positive. */
    private static float dampedSwing(float t, float period) {
        return t > 4.0F * period ? 0.0F : (float) Math.exp(-1.5F * t / period) * Mth.sin(Mth.TWO_PI * t / period);
    }

    public Limb limb() {
        return limb;
    }

    /** The way it is pulled (model space, unit). */
    Vector3fc pull() {
        return pull;
    }

    public BodyKind kind() {
        return kind;
    }

    /** Whether the limb has begun to come away: it is drawn in two pieces from then on. */
    public boolean isOpen() {
        return state.opening() > 0.0F;
    }

    /** Whether the limb is gone. */
    public boolean isSnapped() {
        return sinceSnap >= 0.0F;
    }

    /** How far the limb has come away (0: not at all, 1: as far as it goes before the last of it gives). */
    public float opening() {
        return state.opening();
    }

    /** How far open the joint is along the pull (model pixels). */
    public float gap() {
        return maxGap() * state.opening();
    }

    /** {@link #gap} just before the limb goes. */
    public float maxGap() {
        if (kind == BodyKind.IRON) return ClimbAnimationTuning.IRON_GAP;
        if (!kind.isSoft()) return GrabAnimationTuning.CRACK_GAP;
        return limb.isArm() ? GrabAnimationTuning.ARM_GAP : GrabAnimationTuning.LEG_GAP;
    }

    /** How far the limb is from where it hangs (model pixels). */
    public Vector3fc offset() {
        return offset;
    }

    /** How much the limb is stretched along its length (1: not at all). */
    public float stretch() {
        return stretch;
    }

    /** What is left on the body's turn, relative to the limb's (which hangs askew). */
    public Quaternionfc stumpInPiece() {
        return stumpInPiece;
    }

    /**
     * How long ago (ticks) what holds until the joint is open by {@code opening} snapped, at the latest with
     * the limb; negative while it holds.
     */
    public float brokenFor(float opening) {
        float when = resistance.when(opening);
        return isSnapped() ? Math.max(0.0F, pulledFor - when) + sinceSnap : pulledFor - when;
    }

    /** Of the shreds left on the body when the limb went, what still shows (1, down to 0 as the hand comes back). */
    public float remains() {
        if (!isSnapped()) return 1.0F;
        return 1.0F - GrabScene.smooth((sinceSnap - GrabTuning.TEAR_FOLLOW_TICKS) / GrabTuning.TEAR_RETURN_TICKS);
    }

    /** The stage of the pull it is in; null before the pull. */
    Event event() {
        return pulledFor < 0.0F ? null : Event.values()[state.stage()];
    }

    /** Ticks since the joint last gave way (huge if it has not). */
    float sinceGive() {
        return state.sinceGive();
    }

    /** The limb's turn once out of its joint, for the part left on the body turned by {@code stump}. */
    Quaternionf pieceTurn(Quaternionfc stump) {
        Quaternionf piece = new Quaternionf(askewTurn).mul(stump);
        stumpInPiece.set(piece).conjugate().mul(stump);
        return piece;
    }

    /** What is left on the body springing back, from where the pull held it ({@code pulled}) to its {@code rest}. */
    Quaternionf stumpAfterSnap(Quaternionfc pulled, Quaternionfc rest) {
        float back = 1.0F - (float) Math.exp(-sinceSnap / GrabAnimationTuning.STUMP_RETURN_DAMPING)
                * Mth.cos(Mth.TWO_PI * sinceSnap / GrabAnimationTuning.STUMP_RETURN_PERIOD);
        return new Quaternionf(pulled).slerp(rest, back);
    }
}
