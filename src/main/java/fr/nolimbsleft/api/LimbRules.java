package fr.nolimbsleft.api;

import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Server-side rules another mod can lay over this one's, without this mod knowing it: a game mode decides
 * who may grab whom, how long a hold may last, and what losing a head does. Without any, this mod's own
 * settings decide ({@code allow_grabbing}, {@code decapitation_kills}): a player who loses their head
 * dies, at once, or when the grabber who tore it off is done with the head.
 *
 * <p>Set once at startup, from the other mod's common entry point; read on the server thread only.
 */
public final class LimbRules {

    /** A rule's answer: allow or deny outright, or leave it to this mod's own settings. */
    public enum Verdict { ALLOW, DENY, DEFAULT }

    @FunctionalInterface
    public interface GrabRule {
        /** May {@code grabber} grab {@code victim} (both checked alive, in the same world, in reach)? */
        Verdict test(ServerPlayer grabber, ServerPlayer victim);
    }

    @FunctionalInterface
    public interface DeathRule {
        /** Does losing the head kill {@code player} (ALLOW), or do they live on without it until they respawn (DENY)? */
        Verdict test(ServerPlayer player);
    }

    private static GrabRule grabRule = (grabber, victim) -> Verdict.DEFAULT;
    private static GrabRule keepHoldingRule = (grabber, held) -> Verdict.DEFAULT;
    private static DeathRule decapitationDeathRule = player -> Verdict.DEFAULT;
    private static final List<Consumer<ServerPlayer>> DECAPITATION_LISTENERS = new ArrayList<>();

    private LimbRules() {}

    /** Who may grab whom. A rule that denies may tell the grabber why (an action bar message). */
    public static void setGrabRule(GrabRule rule) {
        grabRule = rule;
    }

    /** Checked every tick of a hold: a denial lets go (a tear under way is not cut short by the game). */
    public static void setKeepHoldingRule(GrabRule rule) {
        keepHoldingRule = rule;
    }

    /**
     * Whether losing the head kills (asked when it goes, after the {@link #onDecapitated} listeners). A
     * rule that denies may do what its game wants instead, from its listener.
     */
    public static void setDecapitationDeathRule(DeathRule rule) {
        decapitationDeathRule = rule;
    }

    /** Called on the server thread when a player has just lost their head, by any means. */
    public static void onDecapitated(Consumer<ServerPlayer> listener) {
        DECAPITATION_LISTENERS.add(listener);
    }

    public static Verdict mayGrab(ServerPlayer grabber, ServerPlayer victim) {
        return grabRule.test(grabber, victim);
    }

    public static Verdict mayKeepHolding(ServerPlayer grabber, ServerPlayer held) {
        return keepHoldingRule.test(grabber, held);
    }

    public static Verdict decapitationKills(ServerPlayer player) {
        return decapitationDeathRule.test(player);
    }

    public static void decapitated(ServerPlayer player) {
        for (Consumer<ServerPlayer> listener : DECAPITATION_LISTENERS) listener.accept(player);
    }
}
