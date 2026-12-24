package fr.nolimbsleft.client.dev;

import com.mojang.logging.LogUtils;
import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.client.KeyBindings;
//? if >=26.1 {
/*import fr.nolimbsleft.client.dev.mc26.TestWorld;
*///?} else {
import fr.nolimbsleft.client.dev.mc1.TestWorld;
//?}
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * Automatic visual test, inactive unless {@code -D<mod id>.autotest=true} ({@code gradlew runAutotest}).
 * Creates a flat creative world, then runs the steps, written feature by feature in {@code *Steps}
 * classes ({@link LimbSteps}), pressing the mod's real keys and taking a screenshot at each key
 * moment ({@code run/screenshots/<mod id>-*.png}). Logs prefixed with [AUTOTEST], ends with
 * "RESULT: OK" or "RESULT: FAILED", then closes the game. With {@link #LAN} set, the two-client test
 * ({@link LanSyncSteps}) instead: the host creates the world, the guest joins it.
 */
public final class DevAutoTest {

    /**
     * Environment variable <MOD ID>_AUTOTEST_FROM: name of a step to jump to once the world is loaded,
     * to test one feature without running everything. Empty: the whole test.
     */
    private static final String FROM = environment("FROM");
    /** Not a test but something to walk around in ({@link JointSteps#show}): with sound, and the game stays open (unless {@link #UNTIL} is set). */
    private static final boolean SHOW = FROM.equals(JointSteps.SHOW) && environment("UNTIL").isEmpty();
    /** Environment variable <MOD ID>_AUTOTEST_UNTIL: with {@link #FROM}, the last step to run before the report. Empty: up to the end. */
    private static final String UNTIL = environment("UNTIL");
    /**
     * Environment variable <MOD ID>_AUTOTEST_LAN: {@code host} ({@code runAutotest}) or {@code guest}
     * ({@code runClient2}, which this variable alone turns into a test) for the two-client test of the
     * limbs' sync; {@code grab-host} and {@code grab-guest} for the grab's ({@link GrabSteps});
     * {@code split-host} and {@code split-guest} for the split's ({@link SplitLanSteps});
     * {@code blow-host} and {@code blow-guest} for the struck remains' ({@link BlowSteps});
     * {@code kick-host} and {@code kick-guest} for the kicked limbs' ({@link KickSteps});
     * {@code golem-host} and {@code golem-guest} for a climb on an iron golem ({@link GolemSteps}).
     */
    private static final String LAN = environment("LAN");
    public static final boolean ENABLED = Boolean.getBoolean(NoLimbsLeft.MOD_ID + ".autotest") || !LAN.isEmpty();
    private static final Logger LOG = LogUtils.getLogger();
    /** The guest tries again to join the host this long (ticks) after a try failed, at most {@link #JOIN_TRIES} times (about three minutes). */
    private static final int JOIN_RETRY_TICKS = 60;
    private static final int JOIN_TRIES = 60;

    /** A step: what to do, then the number of ticks to wait before the next step. */
    record Step(String name, int waitAfter, Runnable action) {}

    private static boolean muted;
    private static boolean worldCreated;
    /** The guest's tries at joining the host (who may not have opened its world yet), and the ticks until the next. */
    private static int joinTries;
    private static int nextJoinIn;
    private static Step[] steps;
    private static int stepIndex = -1;
    private static int wait;
    private static int failures;
    private static Runnable watcher = () -> {};
    @Nullable
    private static BooleanSupplier awaited;
    private static String awaitedName = "";
    private static int awaitedTicksLeft;

    private DevAutoTest() {}

    public static void tick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (!muted && !SHOW) {
            // The test runs in the background: no sound. Only in memory (the options are never saved
            // here), so runClient, which shares options.txt, keeps its volume.
            mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            muted = true;
        }
        if (!worldCreated) {
            if (DevGame.screen(mc) instanceof TitleScreen) start(mc);
            return;
        }
        if (joinTries > 0 && mc.level == null) {
            retryJoin(mc);
            return;
        }
        joinTries = 0;
        // The limb wheel and the victim's death screen are screens the grab test goes on with, the settings screen the settings test.
        if (mc.player == null || mc.level == null || DevGame.screen(mc) != null && !goesOnWith(DevGame.screen(mc))) return;
        watcher.run();
        if (awaited != null) {
            if (awaited.getAsBoolean()) {
                log("done waiting for " + awaitedName);
                awaited = null;
            } else if (--awaitedTicksLeft <= 0) {
                fail("timed out waiting for " + awaitedName);
                awaited = null;
            } else {
                return;
            }
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (steps == null) steps = FROM.isEmpty() ? allSteps(mc) : fromStep(allSteps(mc));
        stepIndex++;
        if (stepIndex >= steps.length) return;
        Step step = steps[stepIndex];
        log("step \"" + step.name() + "\" (position " + mc.player.blockPosition().toShortString() + ", fps " + mc.getFps() + ")");
        step.action().run();
        wait = step.waitAfter();
    }

    private static boolean goesOnWith(Screen screen) {
        return GrabSteps.goesOnWith(screen) || SettingsScreenSteps.isRunning() || VillagerSteps.goesOnWith(screen);
    }

    /** The whole test, feature by feature, in the order it runs. The first step prepares the world. */
    private static Step[] allSteps(Minecraft mc) {
        List<Step> all = new ArrayList<>();
        if (LAN.endsWith("guest")) {
            all.addAll(switch (LAN) {
                case "grab-guest" -> GrabSteps.guest(mc);
                case "golem-guest" -> GolemSteps.guest(mc);
                case "kick-guest" -> KickSteps.guest(mc);
                case "blow-guest" -> BlowSteps.guest(mc);
                case "split-guest" -> SplitLanSteps.guest(mc);
                default -> LanSyncSteps.guest(mc);
            });
            all.add(endStep(mc));
            return all.toArray(new Step[0]);
        }
        all.add(new Step("world", 100, () -> {
            DevGame.gameRule(mc, "doDaylightCycle", false);
            DevGame.gameRule(mc, "doMobSpawning", false);
            DevGame.command(mc, "time set noon");
        }));
        if (LAN.endsWith("host")) {
            all.addAll(switch (LAN) {
                case "grab-host" -> GrabSteps.host(mc);
                case "golem-host" -> GolemSteps.host(mc);
                case "kick-host" -> KickSteps.host(mc);
                case "blow-host" -> BlowSteps.host(mc);
                case "split-host" -> SplitLanSteps.host(mc);
                default -> LanSyncSteps.host(mc);
            });
            all.add(endStep(mc));
            return all.toArray(new Step[0]);
        }
        all.addAll(BodySteps.steps(mc));
        all.addAll(LimbSteps.steps(mc));
        all.addAll(DismemberSteps.steps(mc));
        all.addAll(DecapitationSteps.steps(mc));
        all.addAll(KickSteps.steps(mc));
        all.addAll(HandicapSteps.steps(mc));
        all.addAll(MobSteps.steps(mc));
        all.addAll(TearSteps.steps(mc, FROM.startsWith("tear") && !FROM.startsWith("tear-head")));
        all.addAll(TearSteps.headSteps(mc, FROM.startsWith("tear-head")));
        all.addAll(SplitSteps.steps(mc));
        all.addAll(CorpseSteps.steps(mc));
        all.addAll(RagdollSteps.steps(mc));
        all.addAll(JointSteps.steps(mc));
        all.addAll(WoundSteps.steps(mc));
        all.addAll(SplitFilm.steps(mc));
        all.addAll(SettingsScreenSteps.steps(mc));
        if (FROM.equals(JointSteps.LIT)) all.addAll(JointSteps.lit(mc));
        if (FROM.equals(JointSteps.SHOW)) all.addAll(JointSteps.show(mc));
        if (FROM.startsWith("warden")) all.addAll(WardenSteps.steps(mc));
        if (FROM.startsWith("load")) all.addAll(LoadSteps.steps(mc));
        if (FROM.startsWith("golem")) all.addAll(GolemSteps.steps(mc));
        if (FROM.startsWith("creeper")) all.addAll(CreeperSteps.steps(mc));
        if (FROM.startsWith(SpiderSteps.PREFIX)) all.addAll(SpiderSteps.steps(mc));
        if (FROM.startsWith("blow")) all.addAll(BlowSteps.steps(mc));
        if (FROM.startsWith("villager")) all.addAll(VillagerSteps.steps(mc));
        all.add(endStep(mc));
        return all.toArray(new Step[0]);
    }

    private static Step endStep(Minecraft mc) {
        return new Step("end", 0, () -> {
            log(failures == 0 ? "RESULT: OK" : "RESULT: FAILED (" + failures + " failed checks)");
            if (!SHOW) mc.stop();
        });
    }

    /** The world step, then the steps from {@link #FROM} on (up to {@link #UNTIL}). */
    private static Step[] fromStep(Step[] all) {
        List<Step> list = new ArrayList<>();
        list.add(all[0]);
        boolean found = false;
        boolean until = UNTIL.isEmpty();
        for (Step step : all) {
            found |= step.name().equals(FROM);
            if (found) list.add(step);
            if (found && step.name().equals(UNTIL)) {
                until = true;
                break;
            }
        }
        if (!found) fail("no step named " + FROM);
        if (!until) fail("no step named " + UNTIL + " after " + FROM);
        list.add(all[all.length - 1]);
        return list.toArray(new Step[0]);
    }

    /** Creates the test world, or joins the host's on LAN for the guest. */
    private static void start(Minecraft mc) {
        worldCreated = true;
        // Keep running when the window loses focus (not saved: runClient keeps its own setting).
        mc.options.pauseOnLostFocus = false;
        if (LAN.endsWith("guest")) {
            join(mc);
            return;
        }
        String name = NoLimbsLeft.MOD_ID + "-autotest-" + System.currentTimeMillis();
        log("creating world " + name);
        TestWorld.create(mc, name);
    }

    private static void join(Minecraft mc) {
        joinTries++;
        nextJoinIn = JOIN_RETRY_TICKS;
        log("joining localhost:" + LanSyncSteps.PORT + (joinTries > 1 ? " (try " + joinTries + ")" : ""));
        DevGame.join(mc, "localhost:" + LanSyncSteps.PORT);
    }

    /** The guest not in the host's world yet: {@link #JOIN_RETRY_TICKS} after a try failed, a new one, until {@link #JOIN_TRIES}. */
    private static void retryJoin(Minecraft mc) {
        if (!DevGame.failedToJoin(mc) || --nextJoinIn > 0) return;
        if (joinTries < JOIN_TRIES) {
            join(mc);
            return;
        }
        joinTries = 0;
        fail("could not join the host at localhost:" + LanSyncSteps.PORT + " in " + JOIN_TRIES + " tries: is its test running?");
        log("RESULT: FAILED (" + failures + " failed checks)");
        mc.stop();
    }

    /** Runs {@code sampler} at the end of every tick from now on, in place of the previous one: lets steps measure what happens between them. */
    static void watch(Runnable sampler) {
        watcher = sampler;
    }

    /**
     * Holds the next step until {@code condition} holds (checked at the end of every tick), at most
     * {@code timeoutTicks}: past that, a failed check and the test goes on.
     */
    static void waitUntil(String what, int timeoutTicks, BooleanSupplier condition) {
        awaited = condition;
        awaitedName = what;
        awaitedTicksLeft = timeoutTicks;
    }

    /** The name of the step running now (or last run). */
    static String stepName() {
        return steps == null || stepIndex < 0 || stepIndex >= steps.length ? "-" : steps[stepIndex].name();
    }

    /** Presses a mod key the way the player would. */
    static void press(KeyMapping key) {
        KeyMapping.click(KeyBindings.boundKey(key));
    }

    static void shot(Minecraft mc, String name) {
        DevGame.shot(mc, NoLimbsLeft.MOD_ID + "-" + name + ".png");
    }

    static void fail(String message) {
        failures++;
        LOG.error("[AUTOTEST] FAILED {}", message);
    }

    static void log(String message) {
        LOG.info("[AUTOTEST] {}", message);
    }

    private static String environment(String name) {
        return System.getenv().getOrDefault(NoLimbsLeft.MOD_ID.toUpperCase(Locale.ROOT) + "_AUTOTEST_" + name, "");
    }
}
