package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.grab.TearResistance.Kind;
import fr.nolimbsleft.client.grab.TearResistance.Stage;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.grab.TearTimes;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.util.Mth;

/**
 * A head being torn off with its spine, at one moment: how hard the hand pulls, how far the head has come
 * up, and what still holds it. The neck stretches and holds, wrenched round; its vertebrae crack and it
 * slips up; the skin splits round it; the muscles rip; the last cords snap and the server takes the head
 * off. Then the spine comes out of the body in uneven heaves, the vertebrae catching and popping out, a
 * few at a time, the last tearing free; the head is held up, its weight in the hand, swung back and
 * thrown. Bone and wood do not stretch: they crack open at once, a little. Worked out by {@link GrabScene}
 * from the time alone; read by {@code gore.NeckTearRenderer}, {@code gore.SpineThreads} and
 * {@link HeadTearEvents}.
 */
public final class HeadTear {

    /** What the neck does as each stage begins, in the order of the tables' stages. */
    enum Event { SLACK, NECK_HOLDS, NECK_CRACKS, SKIN_SPLITS, MUSCLES_RIP, CORDS_HOLD, LAST_GIVES }

    /** How far the head is up when the two torn ends of its neck are just clear of each other: until then the neck is whole, stretched. */
    public static final float NECK_LENGTH = 3.0F;

    private static final TearResistance NECK_FLESH = new TearResistance(GrabTuning.HEAD_TENSION_TICKS,
            new Stage(Kind.STRAIN, 2.5F, 0.0F, 0.5F),
            new Stage(Kind.STRAIN, 5.5F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.5F, 0.16F, 0.25F),
            new Stage(Kind.STRAIN, 4.0F, 0.34F, 1.0F),
            new Stage(Kind.GIVE, 1.5F, 0.58F, 0.35F),
            new Stage(Kind.STRAIN, 4.5F, 0.84F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F));
    private static final TearResistance NECK_BRITTLE = new TearResistance(GrabTuning.HEAD_TENSION_TICKS,
            new Stage(Kind.STRAIN, 3.0F, 0.0F, 0.6F),
            new Stage(Kind.STRAIN, 6.0F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.68F, 0.3F),
            new Stage(Kind.STRAIN, 4.5F, 0.72F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.86F, 0.4F),
            new Stage(Kind.STRAIN, 4.0F, 0.9F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F));
    private static final TearResistance NECK_IRON = new TearResistance(TearTimes.of(BodyKind.IRON).headTension(),
            new Stage(Kind.STRAIN, 5.0F, 0.0F, 0.6F),
            new Stage(Kind.STRAIN, 10.0F, 0.0F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.42F, 0.4F),
            new Stage(Kind.STRAIN, 9.0F, 0.5F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 0.72F, 0.45F),
            new Stage(Kind.STRAIN, 9.0F, 0.82F, 1.0F),
            new Stage(Kind.GIVE, 1.0F, 1.0F, 0.8F));
    /** The spine coming out: four heaves, the opening being the share of it out. */
    private static final TearResistance SPINE = new TearResistance(GrabTuning.SPINE_PULL_TICKS,
            new Stage(Kind.STRAIN, 1.5F, 0.03F, 0.8F),
            new Stage(Kind.GIVE, 1.5F, 0.2F, 0.3F),
            new Stage(Kind.STRAIN, 2.5F, 0.26F, 1.0F),
            new Stage(Kind.GIVE, 1.2F, 0.38F, 0.4F),
            new Stage(Kind.STRAIN, 1.3F, 0.43F, 0.8F),
            new Stage(Kind.GIVE, 1.5F, 0.66F, 0.3F),
            new Stage(Kind.STRAIN, 3.0F, 0.74F, 1.0F),
            new Stage(Kind.GIVE, 2.0F, 1.0F, 0.0F));
    /** The last of its stages: it tears free. */
    static final int LAST_HEAVE = 7;
    /** Nothing in it to pull out: the head just goes up. */
    private static final TearResistance NO_SPINE = new TearResistance(GrabTuning.SPINE_PULL_TICKS, new Stage(Kind.GIVE, 1.0F, 1.0F, 0.0F));

    private final BodyKind kind;
    private final TearResistance neckTable;
    private final TearResistance spineTable;
    private final TearResistance.State neck;
    /** The spine's way out; null while the head is on. */
    private final TearResistance.State spine;
    /** Ticks into the pull (up to the snap), negative before it. */
    private final float pulledFor;
    /** Ticks since the head came off, negative while it is still on. */
    private final float sinceSnap;
    /** How much the hand has the head (0 to 1). */
    final float grip;
    /** How far the head is up from its place (model pixels along the pull; negative: pushed down). */
    final float lift;
    /** The head's turn: nodding (radians, positive: forwards) and wrenched round. */
    final float nod;
    final float wrench;
    /** How far the body is dragged up by the pull, and how far down it has been let (model pixels). */
    final float bodyDrag;
    final float bodyDrop;
    /** How hard it is being pulled, trembling (0 to 1). */
    final float tension;
    /** How far the grabber braces against the pull (0 to 1): feet apart, the other hand pushing the body down. */
    final float brace;
    /** How much the held body's arms clutch at the hand (0 to 1), and how limp it has gone. */
    final float clutch;
    final float limp;
    /** Held up, the head sinks with its weight (model pixels), then is swung back for the throw (0 to 1). */
    final float sag;
    final float swingBack;

    /**
     * The head of a body made of {@code kind}, {@code since} ticks after the hand went for it (as far as the
     * snap, once it has snapped), {@code sinceSnap} ticks after it came off (negative: it has not).
     */
    HeadTear(BodyKind kind, float since, float sinceSnap) {
        this.kind = kind;
        this.sinceSnap = sinceSnap;
        TearTimes times = TearTimes.of(kind);
        int thrown = times.lift() + times.show();
        neckTable = kind.stretches() ? NECK_FLESH : kind == BodyKind.IRON ? NECK_IRON : NECK_BRITTLE;
        spineTable = kind.hasSpine() ? SPINE : NO_SPINE;
        pulledFor = since - times.pullStart(Limb.HEAD);
        neck = neckTable.at(Math.max(0.0F, pulledFor));
        spine = isSnapped() ? spineTable.at(sinceSnap) : null;
        grip = GrabScene.smooth(since / times.reach(Limb.HEAD));

        float pulling = GrabScene.smooth(pulledFor / GrabAnimationTuning.BRACE_TICKS);
        float push = pulledFor < 0.0F
                ? Mth.sin(Mth.HALF_PI * GrabScene.smooth((since - times.reach(Limb.HEAD)) / times.windup()))
                : 1.0F - GrabScene.smooth(pulledFor / GrabAnimationTuning.SLACK_TICKS);
        float strain = neck.strain();
        boolean open = neck.opening() > 0.0F;
        float whole = kind.stretches() ? NECK_LENGTH : GrabAnimationTuning.NECK_CREAK;
        float slip = GrabAnimationTuning.HEAD_SLIP_BACK * dampedSwing(neck.sinceGive(), GrabAnimationTuning.GIVE_RECOIL_PERIOD);
        float up = whole * (open ? 1.0F : strain) + (snapLift(kind) - whole) * neck.opening() - GrabTuning.HEAD_WINDUP_PUSH * push;
        // Slipping back never brings the two ends of the neck into each other.
        if (up > NECK_LENGTH) up = Math.max(NECK_LENGTH + 0.02F, up - slip);

        // Wrenched round as the neck holds, further as it cracks, then easing off.
        float sinceCrack = open ? pulledFor - neckTable.when(1.0E-5F) : 0.0F;
        float turn = open ? GrabAnimationTuning.HEAD_WRENCH * (float) Math.exp(-sinceCrack / GrabAnimationTuning.HEAD_WRENCH_EASE)
                + GrabAnimationTuning.HEAD_WRENCH_CRACK * dampedSwing(sinceCrack, GrabAnimationTuning.GIVE_RECOIL_PERIOD)
                : GrabAnimationTuning.HEAD_WRENCH * strain * pulling;
        float back = GrabAnimationTuning.HEAD_WINDUP_NOD * push - GrabAnimationTuning.HEAD_TILT_BACK * pulling * (0.45F + 0.55F * strain);
        float recoil = GrabAnimationTuning.HEAD_BODY_RECOIL * dampedSwing(neck.sinceGive(), GrabAnimationTuning.GIVE_RECOIL_PERIOD);
        float drag = GrabAnimationTuning.HEAD_BODY_DRAG * strain * pulling - recoil;

        if (!isSnapped()) {
            lift = up;
            nod = back;
            wrench = turn;
            bodyDrag = drag;
            bodyDrop = GrabGeometry.headSnapDrop() * pulling;
            tension = strain * pulling;
            brace = pulling;
            clutch = pulling * (0.7F + 0.3F * strain);
            limp = 0.0F;
            sag = 0.0F;
            swingBack = 0.0F;
            return;
        }
        float out = spine.opening();
        float settled = GrabScene.smooth(sinceSnap / GrabAnimationTuning.HEAD_SETTLE_TICKS);
        lift = Mth.lerp(out, up, GrabTuning.HEAD_HELD_LIFT);
        nod = back * (1.0F - settled) - GrabAnimationTuning.SPINE_STRAIN_NOD * spine.strain() * settled;
        wrench = turn * (1.0F - settled);
        float heave = GrabAnimationTuning.SPINE_HEAVE * spine.strain()
                - GrabAnimationTuning.SPINE_RECOIL * dampedSwing(spine.sinceGive(), GrabAnimationTuning.GIVE_RECOIL_PERIOD);
        bodyDrag = drag * (1.0F - settled) + heave;
        float over = sinceSnap - thrown - GrabTuning.HEAD_FOLLOW_TICKS - GrabTuning.HEAD_RETURN_TICKS;
        bodyDrop = Mth.lerp(out, GrabGeometry.headSnapDrop(), GrabGeometry.headHeldDrop()) * (1.0F - GrabScene.smooth(over / GrabAnimationTuning.HEAD_RISE_TICKS));
        tension = Math.max(strain * (1.0F - settled), 0.8F * spine.strain());
        brace = 1.0F - GrabScene.smooth((sinceSnap - thrown) / (GrabTuning.HEAD_FOLLOW_TICKS + GrabTuning.HEAD_RETURN_TICKS));
        limp = GrabScene.smooth(sinceSnap / GrabAnimationTuning.LIMP_TICKS);
        clutch = pulling * (0.7F + 0.3F * strain) * (1.0F - limp);
        float held = sinceSnap - times.lift();
        sag = GrabAnimationTuning.HEAD_SAG * GrabScene.smooth(held / GrabAnimationTuning.HEAD_SAG_TICKS);
        swingBack = GrabScene.smooth((sinceSnap - thrown + GrabAnimationTuning.HEAD_SWING_BACK_TICKS) / GrabAnimationTuning.HEAD_SWING_BACK_TICKS);
    }

    /** How far up the head of a body made of {@code kind} is as it comes off (model pixels). */
    private static float snapLift(BodyKind kind) {
        return switch (kind) {
            case FLESH, CHITIN, POWDER -> GrabTuning.HEAD_SNAP_LIFT;
            case IRON -> ClimbAnimationTuning.NECK_SNAP_LIFT;
            default -> GrabAnimationTuning.NECK_CRACK_LIFT;
        };
    }

    /** A swing out and back, dying away: 0 at 0, first positive. */
    static float dampedSwing(float t, float period) {
        return t > 4.0F * period ? 0.0F : (float) Math.exp(-1.5F * t / period) * Mth.sin(Mth.TWO_PI * t / period);
    }

    public BodyKind kind() {
        return kind;
    }

    /** Whether the head is off. */
    public boolean isSnapped() {
        return sinceSnap >= 0.0F;
    }

    /** Ticks since the head came off, negative while it is still on. */
    float sinceSnap() {
        return sinceSnap;
    }

    /** How far the neck is torn (0: whole, 1: as far as it goes before the last of it gives). */
    public float opening() {
        return neck.opening();
    }

    /** How hard the neck, or once it is off the spine, is being pulled (0 to 1). */
    public float strain() {
        return tension;
    }

    /** How far the two ends of the neck are apart just before the head comes off (model pixels). */
    public float maxGap() {
        return snapLift(kind) - NECK_LENGTH;
    }

    /**
     * How long ago (ticks) what holds until the neck is open by {@code opening} snapped, at the latest with
     * the head; negative while it holds.
     */
    public float brokenFor(float opening) {
        float when = neckTable.when(opening);
        return isSnapped() ? Math.max(0.0F, pulledFor - when) + sinceSnap : pulledFor - when;
    }

    /** Of the shreds of the neck left on either side, what still shows (1, down to 0 while the spine comes out). */
    public float remains() {
        if (!isSnapped()) return 1.0F;
        return 1.0F - GrabScene.smooth((sinceSnap - GrabAnimationTuning.NECK_SHREDS_TICKS) / GrabAnimationTuning.NECK_SHREDS_TICKS);
    }

    /** How long ago (ticks) the head, off, was {@code up} model pixels from its place; negative if it is not there yet. */
    public float raisedFor(float up) {
        float from = snapLift(kind);
        if (!isSnapped()) return -1.0F;
        return sinceSnap - (up <= from ? 0.0F : spineTable.when((up - from) / (GrabTuning.HEAD_HELD_LIFT - from)));
    }

    /** How close the victim's camera watches (0: from its place, 1: closest): in on the neck, back out as the head comes off. */
    public float closeness() {
        float in = GrabScene.smooth(pulledFor / TearTimes.of(kind).headTension());
        return isSnapped() ? in * (1.0F - GrabScene.smooth(sinceSnap / GrabAnimationTuning.HEAD_SETTLE_TICKS)) : in;
    }

    /** The stage of the neck's pull it is in; null before the pull. */
    Event event() {
        return pulledFor < 0.0F ? null : Event.values()[neck.stage()];
    }

    /** The heave the spine is in: even stages strain, odd ones give; -1 while the head is on, or without a spine. */
    int heave() {
        return spine == null || spineTable == NO_SPINE || sinceSnap > GrabTuning.SPINE_PULL_TICKS ? -1 : spine.stage();
    }

    /** Ticks since the neck, or the spine, last gave way (huge if neither has). */
    float sinceGive() {
        return spine != null ? Math.min(sinceSnap, spine.sinceGive()) : neck.sinceGive();
    }
}
