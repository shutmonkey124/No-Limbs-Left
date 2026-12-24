package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.grab.GrabTuning;
import net.minecraft.util.Mth;

/**
 * How far a split's tear has run down the body, {@code ticks} after it began, and how hard it is being
 * pulled: not a steady cut, but what a body gives way to. The skull holds while the hands strain, a crack
 * creeping down it in jerks, then opens along it in two goes; the neck tears quickly; the ribs hold and
 * give one after the other, sooner and sooner; the belly stretches and rips along; the pelvis holds
 * longest, cracking, then gives, and the halves are apart. Holding, the strain builds (the halves bend
 * further and shake, {@link SplitMotion}); giving, the tear jumps and the strain is let go at once (the
 * halves spring back). A pure function of time, the same on every client; read by the scene for the pose
 * and by {@link GrabClient} for the sounds.
 */
final class SplitTear {

    /** What a stage of the tear does. */
    enum Kind {
        /** The body holds: the tear creeps, the strain builds. */
        HOLD,
        /** It gives way: the tear jumps, the strain goes. */
        GIVE,
        /** It rips along, wet, without much of a fight. */
        RIP
    }

    /** What the body does as a stage begins, for its sounds: the skull straining then cracking, a rib snapping, the belly ripping. */
    enum Event { SKULL_STRAIN, CROWN_CRACK, SKULL_HOLD, SKULL_SHATTER, JAW_SNAP, STERNUM_STRAIN, UPPER_RIB_SNAP, RIBS_HOLD, LOWER_RIB_SNAP,
        BELLY_RIP, PELVIS_STRAIN, PELVIS_CRACK }

    /**
     * A stage of the tear: how long it lasts (before being fitted to the tear's length), where it brings
     * the tear, and how far down the body is cracked by its end (model pixels down from the neck), in how
     * many jerks (0: along with the tear).
     */
    private record Stage(Kind kind, Event event, float ticks, float to, float crack, int jerks) {}

    private static final Stage[] STAGES = {
            new Stage(Kind.HOLD, Event.SKULL_STRAIN, 8.0F, -7.8F, -4.4F, 3),
            new Stage(Kind.GIVE, Event.CROWN_CRACK, 2.0F, -4.8F, -4.0F, 0),
            new Stage(Kind.HOLD, Event.SKULL_HOLD, 4.0F, -4.5F, -1.6F, 2),
            new Stage(Kind.GIVE, Event.SKULL_SHATTER, 2.0F, -1.0F, 0.0F, 0),
            new Stage(Kind.RIP, Event.JAW_SNAP, 2.5F, 1.2F, 1.8F, 0),
            new Stage(Kind.HOLD, Event.STERNUM_STRAIN, 4.0F, 1.5F, 3.0F, 2),
            new Stage(Kind.GIVE, Event.UPPER_RIB_SNAP, 1.0F, 2.7F, 3.3F, 0),
            new Stage(Kind.HOLD, Event.RIBS_HOLD, 2.2F, 2.9F, 4.2F, 1),
            new Stage(Kind.GIVE, Event.UPPER_RIB_SNAP, 1.0F, 4.2F, 4.8F, 0),
            new Stage(Kind.HOLD, Event.RIBS_HOLD, 1.8F, 4.4F, 5.7F, 1),
            new Stage(Kind.GIVE, Event.LOWER_RIB_SNAP, 1.0F, 5.7F, 6.3F, 0),
            new Stage(Kind.HOLD, Event.RIBS_HOLD, 1.4F, 5.9F, 7.2F, 1),
            new Stage(Kind.GIVE, Event.LOWER_RIB_SNAP, 1.0F, 7.2F, 7.7F, 0),
            new Stage(Kind.RIP, Event.BELLY_RIP, 4.6F, 10.2F, 10.7F, 0),
            new Stage(Kind.HOLD, Event.PELVIS_STRAIN, 6.5F, 10.5F, 12.0F, 3),
            new Stage(Kind.GIVE, Event.PELVIS_CRACK, 2.0F, SplitPose.CROTCH, SplitPose.SOLES, 0),
    };
    /** The stages' own lengths are fitted to the server's: the halves are apart at {@link GrabTuning#SPLIT_APART_TICK}. */
    private static final float FIT;
    /** Each jerk of a crack runs over this share of its time, then waits for the next. */
    private static final float JERK_SHARE = 0.3F;

    static {
        float total = 0.0F;
        for (Stage stage : STAGES) total += stage.ticks();
        FIT = GrabTuning.SPLIT_TEAR_TICKS / total;
    }

    private final float hinge;
    private final float crack;
    private final float strain;
    private final float sinceGive;
    private final int stage;
    private final int jerk;

    private SplitTear(float hinge, float crack, float strain, float sinceGive, int stage, int jerk) {
        this.hinge = hinge;
        this.crack = crack;
        this.strain = strain;
        this.sinceGive = sinceGive;
        this.stage = stage;
        this.jerk = jerk;
    }

    /** The tear {@code ticks} after it began (before: at the top of the head; after: apart). */
    static SplitTear at(float ticks) {
        float from = SplitPose.TOP;
        float crackFrom = SplitPose.TOP;
        float start = 0.0F;
        float lastGive = -1.0E6F;
        for (int i = 0; i < STAGES.length; i++) {
            Stage s = STAGES[i];
            float length = s.ticks() * FIT;
            if (s.kind() == Kind.GIVE && ticks >= start) lastGive = start;
            if (ticks < start + length) {
                float u = Mth.clamp((ticks - start) / length, 0.0F, 1.0F);
                int jerk = s.jerks() == 0 ? 0 : (int) (u * s.jerks() + JERK_SHARE);
                float crack = Mth.lerp(s.jerks() == 0 ? u : jerks(u, s.jerks()), crackFrom, s.crack());
                return switch (s.kind()) {
                    // Barely moving, the hands pulling harder and harder.
                    case HOLD -> new SplitTear(Mth.lerp(u * u, from, s.to()), crack, (float) Math.pow(GrabScene.smooth(u), 1.5), ticks - lastGive, i, jerk);
                    // All at once, the strain gone with it.
                    case GIVE -> new SplitTear(Mth.lerp(1.0F - (1.0F - u) * (1.0F - u), from, s.to()), Mth.lerp(1.0F - (1.0F - u) * (1.0F - u), crackFrom, s.crack()),
                            1.0F - GrabScene.smooth(Math.min(1.0F, 2.0F * u)), ticks - lastGive, i, 0);
                    // Along, in little stutters (always on: never going back).
                    case RIP -> {
                        float v = u - 0.08F * Mth.sin(6.0F * Mth.PI * u) / (6.0F * Mth.PI);
                        yield new SplitTear(Mth.lerp(v, from, s.to()), Mth.lerp(v, crackFrom, s.crack()), 0.35F * Mth.sin(Mth.PI * u), ticks - lastGive, i, 0);
                    }
                };
            }
            from = s.to();
            crackFrom = s.crack();
            start += length;
        }
        return new SplitTear(SplitPose.CROTCH, SplitPose.SOLES, 0.0F, ticks - lastGive, STAGES.length - 1, 0);
    }

    /** 0 to 1 in {@code count} jerks, the last ending at 1, with a wait before each. */
    private static float jerks(float u, int count) {
        float x = u * count;
        int done = Math.min(count - 1, (int) x);
        return (done + GrabScene.smooth((x - done - 1.0F + JERK_SHARE) / JERK_SHARE)) / count;
    }

    /** Where the tear is: the halves are open above it (model pixels down from the neck). */
    float hinge() {
        return hinge;
    }

    /** How far down the body is cracked, ahead of the tear. */
    float crack() {
        return crack;
    }

    /** How hard it is pulled (0 to 1). */
    float strain() {
        return strain;
    }

    /** Ticks since the last give began (huge if none yet): the halves spring back from it. */
    float sinceGive() {
        return sinceGive;
    }

    /** Which stage the tear is in (an index, the same for every tear: a change of stage is an event). */
    int stage() {
        return stage;
    }

    /** How many times the crack has jerked on in this stage. */
    int jerk() {
        return jerk;
    }

    Kind kind() {
        return kind(stage);
    }

    static Kind kind(int stage) {
        return STAGES[stage].kind();
    }

    /** What the body does as {@code stage} begins. */
    static Event event(int stage) {
        return STAGES[stage].event();
    }
}
