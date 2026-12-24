package fr.nolimbsleft.client.grab;

import net.minecraft.util.Mth;

/**
 * How a body part being pulled off holds, then gives, stage by stage: a table of {@link Stage}s fitted to
 * the time the pull lasts. While a part strains, the pull builds up and it opens a little; it gives all at
 * once, the pull let go with it; it rips along steadily. A pure function of time, the same on every
 * client: what the hand does ({@link State#strain}), how far the part has come away ({@link State#opening})
 * and when it had come away so far ({@link #when}: what a strand of tissue snaps by). {@link LimbTear}
 * has a limb's tables.
 */
public final class TearResistance {

    public enum Kind {
        /** It holds: the strain builds, it opens slowly, more towards the end. */
        STRAIN,
        /** It gives way: it opens at once, the strain goes. */
        GIVE,
        /** It rips along, in little stutters. */
        RIP
    }

    /** A stage: how long it lasts (before being fitted), how far open (0 to 1) and how strained (0 to 1) it is at its end. */
    public record Stage(Kind kind, float ticks, float opening, float strain) {}

    /**
     * @param stage     which stage it is in
     * @param sinceGive ticks since it last gave way (huge if it has not yet)
     */
    public record State(int stage, float opening, float strain, float sinceGive) {}

    private static final float NEVER = 1.0E6F;

    private final Stage[] stages;
    private final float fit;

    /** The stages, fitted to last {@code ticks} in all. */
    public TearResistance(float ticks, Stage... stages) {
        this.stages = stages;
        float total = 0.0F;
        for (Stage stage : stages) total += stage.ticks();
        fit = ticks / total;
    }

    /** {@code ticks} after the pull began (before: nothing yet; after the last stage: as it ends). */
    public State at(float ticks) {
        float start = 0.0F;
        float opening = 0.0F;
        float strain = 0.0F;
        float lastGive = -NEVER;
        for (int i = 0; i < stages.length; i++) {
            Stage stage = stages[i];
            float length = stage.ticks() * fit;
            if (stage.kind() == Kind.GIVE && ticks >= start) lastGive = start;
            if (ticks < start + length || i == stages.length - 1) {
                float u = Mth.clamp((ticks - start) / length, 0.0F, 1.0F);
                float opened = switch (stage.kind()) {
                    case STRAIN -> u * u;
                    case GIVE -> 1.0F - (1.0F - u) * (1.0F - u);
                    // Never going back.
                    case RIP -> u - 0.8F * Mth.sin(6.0F * Mth.PI * u) / (6.0F * Mth.PI);
                };
                float eased = GrabScene.smooth(stage.kind() == Kind.GIVE ? 1.6F * u : u);
                return new State(i, Mth.lerp(opened, opening, stage.opening()), Mth.lerp(eased, strain, stage.strain()), ticks - lastGive);
            }
            start += length;
            opening = stage.opening();
            strain = stage.strain();
        }
        throw new IllegalStateException("no stages");
    }

    /** How long after the pull began it is open by {@code opening} (0 to 1); never, past what the last stage opens it to. */
    public float when(float opening) {
        float start = 0.0F;
        float from = 0.0F;
        for (Stage stage : stages) {
            float length = stage.ticks() * fit;
            if (opening < stage.opening()) {
                float x = Math.max(0.0F, (opening - from) / (stage.opening() - from));
                float u = switch (stage.kind()) {
                    case STRAIN -> Mth.sqrt(x);
                    case GIVE -> 1.0F - Mth.sqrt(1.0F - x);
                    case RIP -> x;
                };
                return start + u * length;
            }
            start += length;
            from = stage.opening();
        }
        return NEVER;
    }
}
