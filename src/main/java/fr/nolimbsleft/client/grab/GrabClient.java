package fr.nolimbsleft.client.grab;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.Hud;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.HeadGear;
import fr.nolimbsleft.client.gore.HeadPlacement;
import fr.nolimbsleft.client.gore.SeveredLimbDrawing;
import fr.nolimbsleft.client.gore.SplitLanding;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.mob.GolemStance;
import fr.nolimbsleft.grab.Climb;
import fr.nolimbsleft.grab.ClimbTuning;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.grab.TearTimes;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.BodyPlan;
import fr.nolimbsleft.limb.GolemBody;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.SeveredLimb;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

//? if >=26.1 {
/*import fr.nolimbsleft.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.nolimbsleft.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * The grabs this client knows of, as the server said ({@link GrabStatePayload}), and the local player's
 * part in them: the grab key ({@link KeyBindings#GRAB}: grab the player in front, or let go), holding
 * the use button while holding someone to open the limb wheel ({@link LimbWheelScreen}). Keeps the
 * clock every grab is animated by (client ticks: the start of a grab, of a tear and its snap are the
 * moments this client heard of them, so each client plays the same animation at the same pace), and
 * each held body's swing. Decides only: {@link GrabScene} works out each frame. Game thread only.
 */
public final class GrabClient {

    /** By the grabber's entity id. */
    private static final Map<Integer, Hold> HOLDS = new HashMap<>();
    private static long ticks;
    @Nullable
    private static ClientLevel level;
    private static boolean toldHeld;

    /** One grab as this client sees it. Read by {@link GrabScene}. */
    static final class Hold {
        final int grabberId;
        final int heldId;
        /** How the held body is built. */
        BodyPlan plan = BodyPlan.HUMANOID;
        /** Whether this client saw it begin (else it caught up with one under way: no lift). */
        final boolean fresh;
        final float start;
        /** An iron golem, which the grabber hangs on to; null: a body held up. */
        @Nullable
        final Climb climb;
        final TearTimes times;
        /** Where the held player stood, from where they are held at the start (world), and their body's turn. */
        Vec3 liftFrom = Vec3.ZERO;
        float liftFromYaw;
        /** Picks the held player's struggle, the same on every client. */
        float phaseSeed;
        @Nullable
        Limb tearing;
        Limb hand = Limb.RIGHT_ARM;
        float tearStart;
        /** Whether the grabber is splitting the held body in half, and since when (this client's clock). */
        boolean splitting;
        float splitStart;
        /** The split's tear stage at the last tick, to play each of its events once. */
        int splitStage = -1;
        /** And how many times the crack had jerked on in that stage. */
        int splitJerk;
        /** A limb's tear, as it was at the last tick, to play each of its events once. */
        @Nullable
        private LimbTear.Event tearEvent;
        /** Whether the limb torn off goes on from where the hand had it ({@link #handOver}). */
        boolean limbHandedOver;
        /** The second of a spider's two legs torn off: when it gave way ({@link SpiderHandOver}). */
        float secondSnapAt = Float.NaN;
        /** Let go with a limb half torn off: which one, and how far into its tear (ticks). */
        @Nullable
        Limb releasedTear;
        float releasedTearFor;
        private final RandomSource sounds = RandomSource.create();
        float snapAt = Float.NaN;
        float releasedAt = Float.NaN;
        float releasedYaw;
        /** How the held body was tilted (degrees, roll then pitch). */
        float[] releasedTilt = new float[2];
        /** From the held body's own place to where it was drawn when let go (world). */
        Vec3 releasedOffset = Vec3.ZERO;
        /** The head's tear, as it was at the last tick, to play each of its events once. */
        @Nullable
        private HeadTear.Event headEvent;
        private int heave = -1;
        final Vector3f[] releasedHands = new Vector3f[Limb.values().length];
        /** How long the arms were then; and how far a climber leaned (roll, pitch). */
        final float[] releasedLengths = new float[Limb.values().length];
        float[] releasedLean = new float[2];
        private float roll;
        private float pitch;
        private float previousRoll;
        private float previousPitch;
        private float rollSpeed;
        private float pitchSpeed;
        @Nullable
        private Vec3 lastMotion;

        /** A little variety in the pitch of a sound (0 to 1). */
        float random() {
            return sounds.nextFloat();
        }

        Hold(int grabberId, int heldId, boolean fresh, float start, @Nullable Climb climb, TearTimes times) {
            this.grabberId = grabberId;
            this.heldId = heldId;
            this.fresh = fresh;
            this.start = start;
            this.climb = climb;
            this.times = times;
        }

        boolean isReleased() {
            return !Float.isNaN(releasedAt);
        }

        float swingRoll(float partialTick) {
            return Mth.lerp(partialTick, previousRoll, roll);
        }

        float swingPitch(float partialTick) {
            return Mth.lerp(partialTick, previousPitch, pitch);
        }

        /** The body hangs from the hands like a pendulum: the grabber's change of speed swings it (a damped spring). */
        void swing(Player grabber) {
            previousRoll = roll;
            previousPitch = pitch;
            Vec3 motion = grabber.position().subtract(grabber.xo, grabber.yo, grabber.zo);
            Vec3 change = lastMotion == null ? Vec3.ZERO : motion.subtract(lastMotion);
            lastMotion = motion;
            BodyFrame frame = new BodyFrame(grabber.position(), grabber.getYRot(), 1.0F);
            rollSpeed += (float) change.dot(frame.right()) * GrabAnimationTuning.SWING_GAIN;
            pitchSpeed += (float) change.dot(frame.forward()) * GrabAnimationTuning.SWING_GAIN;
            rollSpeed += -GrabAnimationTuning.SWING_STIFFNESS * roll - GrabAnimationTuning.SWING_DAMPING * rollSpeed;
            pitchSpeed += -GrabAnimationTuning.SWING_STIFFNESS * pitch - GrabAnimationTuning.SWING_DAMPING * pitchSpeed;
            roll = Mth.clamp(roll + rollSpeed, -GrabAnimationTuning.SWING_MAX, GrabAnimationTuning.SWING_MAX);
            pitch = Mth.clamp(pitch + pitchSpeed, -GrabAnimationTuning.SWING_MAX, GrabAnimationTuning.SWING_MAX);
        }
    }

    private GrabClient() {}

    /**
     * When a packet handled now takes effect on the grabs' clock: packets are handled during a tick,
     * before {@link #tick} counts it, so the frames that follow already read one tick more. Stamping
     * {@code ticks} would start every animation a tick in (a grab's arms jumping to a sixth of the way).
     */
    private static float received() {
        return ticks + 1;
    }

    /** The grabs' clock: client ticks, plus the frame's partial tick. */
    static float time(float partialTick) {
        return ticks + partialTick;
    }

    // --- From the server ---

    public static void onState(GrabStatePayload state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GrabGeometry.setLongArms(state.longArms());
        Hold current = HOLDS.get(state.grabber());
        if (!state.holds()) {
            if (current != null && !current.isReleased()) release(current, mc);
            return;
        }
        Entity grabber = mc.level.getEntity(state.grabber());
        Entity held = mc.level.getEntity(state.held());
        boolean climbed = grabber != null && held instanceof LivingEntity body && LimbBodies.plan(body).hold() == BodyPlan.Hold.CLIMBED;
        // Heard of again: the golem was not there yet the first time.
        if (current == null || current.isReleased() || current.heldId != state.held() || climbed && current.climb == null) {
            Climb climb = climbed ? Climb.begin(held, grabber.position()) : null;
            if (climb != null && !state.fresh()) climb.settle();
            current = new Hold(state.grabber(), state.held(), state.fresh(), received(), climb, TearTimes.of(held instanceof LivingEntity body ? TearEffects.kindOf(body) : BodyKind.FLESH));
            if (climb != null) {
                current.phaseSeed = (held.getUUID().hashCode() & 0xFFFF) / 997.0F;
            } else if (held != null) {
                if (LimbBodies.canLoseLimbs(held)) current.plan = LimbBodies.plan(held);
                current.phaseSeed = (held.getUUID().hashCode() & 0xFFFF) / 997.0F;
                current.liftFromYaw = held instanceof LivingEntity living ? living.yBodyRot : held.getYRot();
                if (grabber instanceof Player grabbing && state.fresh()) {
                    current.liftFrom = held.position().subtract(GrabGeometry.heldFeet(grabbing.position(), grabbing.getYRot(), grabbing.getScale(), held));
                }
            }
            HOLDS.put(state.grabber(), current);
            if (state.fresh() && held != null) {
                play(held, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.9F, 0.7F);
                play(held, cry(held), 0.6F, 1.2F);
            }
        }
        if (state.split() && state.fresh() && !current.splitting) {
            current.splitting = true;
            current.splitStart = received();
        }
        if (state.tearing() != null && state.fresh()) {
            current.tearing = state.tearing();
            current.hand = state.hand() != null ? state.hand() : Limb.RIGHT_ARM;
            current.tearStart = received();
            current.snapAt = Float.NaN;
            current.tearEvent = null;
            current.headEvent = null;
            if (current.climb != null) current.climb.tear(current.tearing);
            if (current.tearing.isHead() && held != null) HeadGear.forget(held.getUUID());
            current.heave = -1;
            current.limbHandedOver = false;
            current.secondSnapAt = Float.NaN;
        }
    }

    /** The server took {@code limbs} off {@code player}: a tear under way on them snaps now. */
    public static void onTorn(UUID player, Set<Limb> limbs) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (Hold hold : HOLDS.values()) {
            Entity held = mc.level.getEntity(hold.heldId);
            if (held != null && held.getUUID().equals(player) && hold.tearing != null && limbs.contains(hold.tearing) && Float.isNaN(hold.snapAt)) {
                hold.snapAt = received();
                if (hold.climb != null) hold.climb.torn(hold.tearing);
            }
        }
    }

    /** Let go: the grabber's arms and the held player's limbs blend back from where they were. */
    private static void release(Hold hold, Minecraft mc) {
        Entity grabber = mc.level.getEntity(hold.grabberId);
        Entity held = mc.level.getEntity(hold.heldId);
        if (grabber instanceof Player grabbing) {
            GrabScene last = GrabScene.compute(hold, grabbing, held instanceof LivingEntity living ? living : null, 1.0F);
            hold.releasedLean = last.climber() == null ? new float[2] : last.climber().tiltRollPitch();
            // A climber's feet too.
            for (Limb arm : Limb.LIMBS) {
                hold.releasedLengths[arm.ordinal()] = last.armScale(arm);
                // A hand that has let go already (of the halves of a split body) has nothing to come back from.
                hold.releasedHands[arm.ordinal()] = last.handWeight(arm) > 0.0F && last.handModel[arm.ordinal()] != null ? last.handModel[arm.ordinal()] : null;
            }
            hold.releasedYaw = last.heldFrame().bodyYaw();
            hold.releasedTilt = last.heldFrame().tiltRollPitch();
            if (hold.climb == null) hold.releasedOffset = last.heldFrame().feet().subtract(GrabGeometry.heldFeet(grabbing.position(), grabbing.getYRot(), grabbing.getScale(), held));
            if (hold.climb == null && held instanceof LivingEntity living) {
                living.yBodyRot = living.yBodyRotO = hold.releasedYaw;
            }
        }
        if (hold.tearing != null && Float.isNaN(hold.snapAt)) {
            hold.releasedTear = hold.tearing;
            hold.releasedTearFor = Math.min(received() - hold.tearStart, hold.times.snap(hold.tearing));
        }
        hold.tearing = null;
        hold.releasedAt = received();
    }

    // --- Each tick ---

    /** The start of a client tick, before vanilla reads its keys: the grab key and the wheel. */
    public static void tickInput(Minecraft mc) {
        // The golems climbed on move on before the entities do, their climbers with them.
        if (mc.level != null && !mc.isPaused()) for (Hold hold : HOLDS.values()) if (hold.climb != null) hold.climb.tick();
        LocalPlayer player = mc.player;
        if (player == null) return;
        while (KeyBindings.GRAB.consumeClick()) {
            if (holding(player) != null) {
                ModNetwork.sendToServer(GrabActionPayload.release());
            } else if (heldBy(player) == null) {
                LivingEntity target = target(mc, player);
                if (target != null) ModNetwork.sendToServer(GrabActionPayload.grab(target.getId()));
                else Hud.actionBar(player, Component.translatable("message.nolimbsleft.grab.nobody"));
            }
        }
        Hold hold = holding(player);
        if (hold == null) return;
        // Both hands are taken: the use button opens the wheel instead.
        boolean asked = false;
        while (mc.options.keyUse.consumeClick()) asked = true;
        if (asked) openWheel(mc, player, hold);
    }

    private static void openWheel(Minecraft minecraft, LocalPlayer player, Hold hold) {
        Entity held = minecraft.level.getEntity(hold.heldId);
        if (!(held instanceof LivingEntity victim)) return;
        if (hold.tearing != null) return;
        boolean anyPart = false;
        for (Limb limb : LimbBodies.plan(victim).tearable()) anyPart |= LimbPresence.isPresent(victim, limb);
        if (!anyPart) {
            Hud.actionBar(player, Component.translatable("message.nolimbsleft.grab.no_limbs"));
            return;
        }
        minecraft.setScreen(new LimbWheelScreen(victim));
    }

    /** The wheel chose {@code limb} of the held player. */
    public static void tear(Limb limb) {
        ModNetwork.sendToServer(GrabActionPayload.tear(limb));
    }

    /** The wheel's button: split the held body in half. */
    public static void split() {
        ModNetwork.sendToServer(GrabActionPayload.split());
    }

    /**
     * Whether {@code grabber} could split {@code held} in half now (the server checks it again): both of
     * the grabber's arms, the held body's head, grown, and nothing else under way.
     */
    public static boolean canSplit(Player grabber, LivingEntity held) {
        Hold hold = holding(grabber);
        return hold != null && hold.heldId == held.getId() && hold.tearing == null && !hold.splitting && !held.isBaby()
                && LimbBodies.plan(held).splits()
                && LimbPresence.isPresent(held, Limb.HEAD) && LimbPresence.isPresent(grabber, Limb.RIGHT_ARM)
                && LimbPresence.isPresent(grabber, Limb.LEFT_ARM);
    }

    /** The end of a client tick: the clock, the bodies' turns and swing, the end of tears and releases. */
    public static void tick(Minecraft mc) {
        if (mc.level != level) {
            HOLDS.clear();
            Climb.clear(true);
            level = mc.level;
        }
        if (mc.level == null || mc.isPaused()) return;
        ticks++;
        for (Iterator<Hold> it = HOLDS.values().iterator(); it.hasNext(); ) {
            Hold hold = it.next();
            float now = ticks;
            Entity grabber = mc.level.getEntity(hold.grabberId);
            // Let go, they are drawn off its back only once they are off it.
            if (hold.climb != null && hold.isReleased() && (grabber == null || grabber.getVehicle() == null || grabber.getVehicle().getId() != hold.heldId)) {
                endClimb(mc, hold);
            }
            if (!(grabber instanceof Player grabbing) || hold.isReleased() && now - hold.releasedAt > GrabAnimationTuning.RELEASE_TICKS) {
                endClimb(mc, hold);
                it.remove();
                continue;
            }
            if (hold.isReleased()) continue;
            if (hold.climb == null) {
                hold.swing(grabbing);
                // The bodies turn with the grabber's facing (as on the server): wounds and blood are placed from them.
                grabbing.yBodyRot = grabbing.getYRot();
                if (mc.level.getEntity(hold.heldId) instanceof LivingEntity held) held.yBodyRot = GrabGeometry.heldYaw(grabbing.getYRot());
            } else if (mc.level.getEntity(hold.heldId) instanceof LivingEntity golem) {
                carry(hold.climb, grabbing, golem);
                if (grabbing instanceof LocalPlayer && hold.tearing != null && now - hold.tearStart < hold.times.pullStart(hold.tearing)) lookAt(grabbing, golem, hold.tearing);
            }
            if (hold.splitting) splitting(mc, hold, grabbing, now - hold.splitStart);
            if (hold.tearing != null) {
                int snapTick = hold.times.snap(hold.tearing);
                int afterSnap = hold.times.total(hold.tearing) - snapTick + (hold.tearing.isHead() && hold.climb == null ? GrabAnimationTuning.HEAD_RISE_TICKS : 0);
                boolean snapDone = !Float.isNaN(hold.snapAt) && now - hold.snapAt >= afterSnap;
                boolean snapMissed = Float.isNaN(hold.snapAt) && now - hold.tearStart > snapTick + GrabAnimationTuning.SNAP_WAIT_TICKS;
                if (snapDone || snapMissed) {
                    hold.tearing = null;
                    if (hold.climb != null) hold.climb.tear(null);
                } else if (mc.level.getEntity(hold.heldId) instanceof LivingEntity held) {
                    GrabScene scene = GrabScene.compute(hold, grabbing, held, 0.0F);
                    if (scene.headTear() == null) {
                        hold.tearEvent = LimbTearEvents.tick(scene, held, hold.tearEvent, hold.random());
                    } else {
                        hold.headEvent = HeadTearEvents.neck(scene, held, hold.headEvent, hold.random());
                        hold.heave = HeadTearEvents.spine(scene, held, hold.heave, hold.random());
                    }
                }
            }
            if (mc.level.getEntity(hold.heldId) instanceof Creeper creeper) CreeperFuse.tick(creeper, GrabScene.compute(hold, grabbing, creeper, 1.0F));
        }
        tellHeld(mc);
    }

    /** A climber's body turns with {@code golem}'s; and the local player's view, which may look about from there. */
    private static void carry(Climb climb, Player climber, LivingEntity golem) {
        golem.yBodyRot = golem.getYRot();
        climb.sink(GolemStance.of(golem, 1.0F).sink() * GolemBody.PIXEL * golem.getScale());
        climber.yBodyRot = golem.getYRot();
        if (!(climber instanceof LocalPlayer)) return;
        float turned = Mth.wrapDegrees(golem.getYRot() - golem.yRotO);
        float aside = Mth.wrapDegrees(climber.getYRot() + turned - golem.getYRot());
        // Getting on, they come to look the way it does.
        float mounting = climb.mounted(1.0F) - climb.mounted(0.0F);
        float allowed = Mth.clamp(aside, -ClimbTuning.VIEW_TURN, ClimbTuning.VIEW_TURN);
        climber.setYRot(climber.getYRot() + turned + (allowed - aside) * 0.3F - Mth.clamp(aside * mounting * 1.6F, -Math.abs(aside), Math.abs(aside)));
    }

    /** The climber's view comes round to what their hand goes for, then is theirs again. */
    private static void lookAt(Player climber, LivingEntity golem, Limb limb) {
        Vector3f at = new Vector3f(GrabGeometry.pullDirection(BodyKind.IRON, limb)).mul(ClimbAnimationTuning.LOOK_ALONG).add(GolemBody.pivot(limb));
        Vec3 way = new BodyFrame(golem.position(), golem.getYRot(), LimbBodies.frameScale(golem)).toWorld(at).subtract(climber.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z)));
        climber.setYRot(climber.getYRot() + Mth.wrapDegrees(yaw - climber.getYRot()) * ClimbAnimationTuning.LOOK_SHARE);
        climber.setXRot(climber.getXRot() + (Mth.clamp(pitch, -30.0F, 50.0F) - climber.getXRot()) * ClimbAnimationTuning.LOOK_SHARE);
    }

    private static void endClimb(Minecraft mc, Hold hold) {
        Entity golem = hold.climb == null || mc.level == null ? null : mc.level.getEntity(hold.heldId);
        if (golem != null && Climb.of(golem) == hold.climb) Climb.end(golem);
    }

    /**
     * {@code ticks} into a split, its sounds and blood, from what the tear is doing ({@link SplitTear}): a
     * cry as the hands squeeze, and while the head and chest still hold; at each anatomical event, layered
     * cracks of bone and wet tearing, played where the tear is ({@link #tearSound}), with blood; small cracks
     * as the bone strains; the halves coming apart, then landing, one after the other.
     */
    private static void splitting(Minecraft mc, Hold hold, Player grabber, float ticks) {
        if (!(mc.level.getEntity(hold.heldId) instanceof LivingEntity held)) return;
        BodyKind kind = TearEffects.kindOf(held);
        boolean gore = ClientConfig.gore() && kind.bleeds();
        int tearTick = GrabTuning.SPLIT_TEAR_TICK;
        if (ticks == tearTick - GrabTuning.SPLIT_WINDUP_TICKS) play(held, cry(held), 0.8F, 1.3F);
        if (ticks >= tearTick && ticks < GrabTuning.SPLIT_APART_TICK) {
            SplitTear tear = SplitTear.at(ticks - tearTick);
            GrabScene scene = GrabScene.compute(hold, grabber, held, 1.0F);
            Vec3 at = scene.splitTear() != null ? scene.splitTear() : held.position();
            // Every stage begun since the last tick: the shortest last no longer than one.
            for (int stage = hold.splitStage + 1; stage <= tear.stage(); stage++) {
                SplitTear.Event event = SplitTear.event(stage);
                tearSound(held.level(), at, event, kind, hold.random());
                switch (event) {
                    case SKULL_STRAIN -> play(held, cry(held), 0.8F, 1.3F);
                    case SKULL_HOLD -> play(held, cry(held), 0.9F, 1.45F);
                    // Little breath left.
                    case STERNUM_STRAIN -> play(held, cry(held), 0.6F, 0.95F);
                    case CROWN_CRACK, SKULL_SHATTER, PELVIS_CRACK -> bleed(scene, gore, 9, 2);
                    case UPPER_RIB_SNAP, LOWER_RIB_SNAP -> bleed(scene, gore, 4, 1);
                    default -> {}
                }
                hold.splitJerk = 0;
            }
            hold.splitStage = tear.stage();
            if (tear.jerk() > hold.splitJerk) {
                hold.splitJerk = tear.jerk();
                crackSound(held.level(), at, kind, hold.splitJerk, hold.random());
                if (hold.splitStage > 0 || hold.splitJerk > 1) bleed(scene, gore, 2, 0);
            }
            if (tear.kind() == SplitTear.Kind.RIP) bleed(scene, gore, 2, (int) ticks % 2);
            drip(scene, gore, hold);
        }
        if (ticks == GrabTuning.SPLIT_APART_TICK) {
            GrabScene scene = GrabScene.compute(hold, grabber, held, 1.0F);
            tearSound(held.level(), scene.splitTear() != null ? scene.splitTear() : held.position(), null, kind, hold.random());
            bleed(scene, gore, 10, 3);
        }
        for (float side : new float[] {1.0F, -1.0F}) {
            if (ticks != Mth.ceil(SplitMotion.impact(side, hold.heldId))) continue;
            // Drawn, its halves fall and land on their own.
            if (SplitRemains.hides(held)) continue;
            GrabScene scene = GrabScene.compute(hold, grabber, held, 1.0F);
            SplitPose split = scene.split();
            if (split == null) continue;
            SplitLanding.play(held.level(), side, kind, gore, split.top(),
                    at -> scene.heldFrame().toWorld(split.place(side, at.x, at.y, at.z, new Vector3f())));
        }
    }

    /** The bone cracking a little further under the strain, higher each time. */
    private static void crackSound(Level level, Vec3 at, BodyKind kind, int jerk, float random) {
        if (!ClientConfig.gore() && kind.bleeds()) {
            playAt(level, at, SoundEvents.WOOL_STEP, 0.7F, 0.6F + 0.1F * jerk);
            return;
        }
        playAt(level, at, SoundEvents.TURTLE_EGG_CRACK, 0.45F + 0.12F * jerk, 0.8F + 0.12F * jerk + 0.1F * random);
        playAt(level, at, SoundEvents.BONE_BLOCK_STEP, 0.5F + 0.1F * jerk, 0.65F + 0.1F * jerk);
    }

    /** Blood dripping off the torn halves, somewhere above the tear. */
    private static void drip(GrabScene scene, boolean gore, Hold hold) {
        SplitPose split = scene.split();
        if (!gore || split == null || split.hinge() - split.top() < 3.0F) return;
        float side = hold.random() < 0.5F ? 1.0F : -1.0F;
        float y = Mth.lerp(hold.random(), split.top() + 1.0F, split.hinge());
        float z = (hold.random() - 0.5F) * 3.0F;
        Vec3 at = scene.heldFrame().toWorld(split.place(side, -side * 0.1F, y, z, new Vector3f()));
        Blood.burst(at, new Vec3(0.0, -1.0, 0.0), new Vec3(0.0, 0.12, 0.0), 1, 0);
    }

    /**
     * The sounds of {@code event} (null: the halves coming apart), layered, at {@code at}. Without gore a
     * body that bleeds only thuds like wool; bone (a skeleton) and wood crack all the same.
     */
    private static void tearSound(Level level, Vec3 at, @Nullable SplitTear.Event event, BodyKind kind, float random) {
        boolean gore = ClientConfig.gore() && kind.bleeds();
        float jitter = (random - 0.5F) * 0.12F;
        if (!gore && kind.bleeds()) {
            playAt(level, at, event == null ? SoundEvents.WOOL_BREAK : SoundEvents.WOOL_HIT, 0.85F, 0.75F + jitter);
            return;
        }
        if (event == null) {
            playAt(level, at, SoundEvents.TURTLE_EGG_BREAK, 1.0F, 0.45F + jitter);
            playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 1.0F, 0.48F + jitter);
            if (gore) {
                playAt(level, at, SoundEvents.MUD_BREAK, 0.95F, 0.50F + jitter);
                playAt(level, at, SoundEvents.SLIME_SQUISH, 0.95F, 0.45F + jitter);
            }
            return;
        }
        switch (event) {
            case SKULL_STRAIN -> {
                playAt(level, at, SoundEvents.TURTLE_EGG_CRACK, 0.7F, 0.65F);
                playAt(level, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.6F, 0.55F);
            }
            case CROWN_CRACK -> {
                playAt(level, at, SoundEvents.TURTLE_EGG_CRACK, 0.95F, 0.72F + jitter);
                playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 0.85F, 0.70F + jitter);
                if (gore) playAt(level, at, SoundEvents.HONEY_BLOCK_BREAK, 0.70F, 0.60F + jitter);
            }
            case SKULL_SHATTER -> {
                playAt(level, at, SoundEvents.TURTLE_EGG_BREAK, 1.0F, 0.55F + jitter);
                playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 0.95F, 0.62F + jitter);
                if (gore) playAt(level, at, SoundEvents.SLIME_SQUISH, 0.75F, 0.65F + jitter);
            }
            case JAW_SNAP -> {
                playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 0.90F, 0.98F + jitter);
                playAt(level, at, SoundEvents.TURTLE_EGG_CRACK, 0.85F, 1.05F + jitter);
                if (gore) playAt(level, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.75F, 0.70F + jitter);
            }
            case STERNUM_STRAIN -> {
                playAt(level, at, SoundEvents.BONE_BLOCK_STEP, 0.85F, 0.55F + jitter);
                if (gore) {
                    playAt(level, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.90F, 0.52F + jitter);
                    playAt(level, at, SoundEvents.MUD_BREAK, 0.65F, 0.65F + jitter);
                }
            }
            case UPPER_RIB_SNAP -> {
                playAt(level, at, SoundEvents.TURTLE_EGG_BREAK, 0.95F, 0.68F + jitter);
                playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 0.95F, 0.86F + jitter);
                if (gore) playAt(level, at, SoundEvents.SLIME_SQUISH_SMALL, 0.80F, 0.60F + jitter);
            }
            case LOWER_RIB_SNAP -> {
                playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 0.90F, 1.08F + jitter);
                playAt(level, at, SoundEvents.TURTLE_EGG_CRACK, 0.85F, 0.88F + jitter);
                if (gore) playAt(level, at, SoundEvents.MUD_BREAK, 0.75F, 0.70F + jitter);
            }
            case BELLY_RIP -> {
                if (gore) {
                    playAt(level, at, SoundEvents.HONEY_BLOCK_BREAK, 0.95F, 0.68F + jitter);
                    playAt(level, at, SoundEvents.SLIME_SQUISH, 0.90F, 0.55F + jitter);
                    playAt(level, at, SoundEvents.MUD_BREAK, 0.80F, 0.55F + jitter);
                } else {
                    playAt(level, at, SoundEvents.BONE_BLOCK_STEP, 0.75F, 0.95F + jitter);
                }
            }
            case PELVIS_STRAIN -> {
                playAt(level, at, SoundEvents.BONE_BLOCK_STEP, 0.90F, 0.50F + jitter);
                playAt(level, at, SoundEvents.TURTLE_EGG_CRACK, 0.80F, 0.62F + jitter);
                if (gore) playAt(level, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.90F, 0.48F + jitter);
            }
            case PELVIS_CRACK -> {
                playAt(level, at, SoundEvents.TURTLE_EGG_BREAK, 1.0F, 0.50F + jitter);
                playAt(level, at, SoundEvents.BONE_BLOCK_BREAK, 1.0F, 0.56F + jitter);
                if (gore) playAt(level, at, SoundEvents.SLIME_SQUISH, 0.85F, 0.50F + jitter);
            }
            // The body holding on between two gives: nothing new to hear.
            case SKULL_HOLD, RIBS_HOLD -> {}
        }
    }

    /** Blood out of the tear of {@code scene}, outwards and up: {@code drops} drops and {@code bits} bits of flesh. */
    private static void bleed(GrabScene scene, boolean gore, int drops, int bits) {
        Vec3 at = scene.splitTear();
        SplitPose split = scene.split();
        if (!gore || at == null || split == null) return;
        Vec3 out = at.subtract(scene.heldFrame().toWorld(new Vector3f(0.0F, split.hinge(), 0.0F))).normalize();
        Blood.burst(at, out.add(0.0, 0.6, 0.0), Vec3.ZERO, drops, bits);
    }

    /**
     * The start of a frame, before any entity is placed for it: a limb this client has just seen torn off
     * flies on from where the hand had it, turned as it was, instead of from where the server threw it.
     */
    public static void handOver(float partialTick) {
        for (Hold hold : HOLDS.values()) {
            if (hold.plan == BodyPlan.SPIDER) {
                SpiderHandOver.beginFrame(hold, level, partialTick);
                continue;
            }
            if (hold.tearing == null || hold.tearing.isHead() || Float.isNaN(hold.snapAt) || hold.limbHandedOver) continue;
            if (time(partialTick) - hold.snapAt > GrabAnimationTuning.HAND_OVER_TICKS) {
                hold.limbHandedOver = true;
                continue;
            }
            if (!(level.getEntity(hold.heldId) instanceof LivingEntity body) || !(level.getEntity(hold.grabberId) instanceof Player grabber)) continue;
            for (Entity entity : level.entitiesForRendering()) {
                if (!(entity instanceof SeveredLimb severed) || severed.limb() != hold.tearing || severed.tickCount > GrabAnimationTuning.HAND_OVER_TICKS
                        || !severed.owner().equals(body.getUUID())) continue;
                HeadPlacement at = GrabScene.compute(hold, grabber, body, partialTick).snappedLimb(SeveredLimbDrawing.drawnPoint(severed));
                if (at != null) SeveredLimbDrawing.goOnFrom(severed, at.center(), at.rotation(), partialTick);
                hold.limbHandedOver = true;
                break;
            }
        }
    }

    /** Replaces vanilla's "press sneak to dismount" (sneaking does not let go here) with who holds the local player. */
    private static void tellHeld(Minecraft mc) {
        LocalPlayer player = mc.player;
        Hold hold = player == null ? null : heldBy(player);
        boolean riding = hold != null && player.getVehicle() != null && player.getVehicle().getId() == hold.grabberId;
        if (riding && !toldHeld) {
            Hud.actionBar(player, Component.translatable("message.nolimbsleft.grab.held", player.getVehicle().getDisplayName()));
        }
        toldHeld = riding;
    }

    // --- Questions ---

    /** The grab {@code grabber} is holding someone in (not let go), or null. */
    @Nullable
    static Hold holding(Entity grabber) {
        Hold hold = HOLDS.get(grabber.getId());
        return hold != null && !hold.isReleased() ? hold : null;
    }

    /** The grab {@code held} is held in (not let go), or null. */
    @Nullable
    static Hold heldBy(Entity held) {
        for (Hold hold : HOLDS.values()) if (hold.heldId == held.getId() && !hold.isReleased()) return hold;
        return null;
    }

    public static boolean isHolding(Entity player) {
        return holding(player) != null;
    }

    public static boolean isHeld(Entity player) {
        return heldBy(player) != null;
    }

    /** Whether {@code player} is held by someone tearing their head off. */
    public static boolean isTearingHead(Entity player) {
        Hold hold = heldBy(player);
        return hold != null && hold.tearing == Limb.HEAD;
    }

    /** How close to look at {@code player}'s neck being torn through (0 to 1; 0 when their head is not being torn off). */
    public static float headCloseness(Entity player, float partialTick) {
        GrabScene scene = player instanceof LivingEntity body ? asHeld(body, partialTick) : null;
        return scene == null || scene.headTear() == null ? 0.0F : scene.headTear().closeness();
    }

    /** The hand tearing something off {@code player}, held; null when there is none. */
    @Nullable
    public static Limb tearingHand(Entity player) {
        Hold hold = heldBy(player);
        return hold == null || hold.tearing == null ? null : hold.hand;
    }

    /** Whether {@code player} is held by someone whose hand has {@code limb}, to tear it off. */
    public static boolean isTearing(Entity player, Limb limb, float partialTick) {
        Hold hold = heldBy(player);
        return hold != null && hold.tearing == limb && time(partialTick) - hold.tearStart >= GrabTuning.TEAR_REACH_TICKS;
    }

    /** Whether {@code player} is held by someone splitting them in half. */
    public static boolean isBeingSplit(Entity player) {
        Hold hold = heldBy(player);
        return hold != null && hold.splitting;
    }

    /** The scene {@code player} takes part in this frame as grabber (also while letting go), or null. */
    @Nullable
    public static GrabScene asGrabber(Player player, float partialTick) {
        Hold hold = HOLDS.get(player.getId());
        if (hold == null || Minecraft.getInstance().level == null) return null;
        Entity held = Minecraft.getInstance().level.getEntity(hold.heldId);
        return GrabScene.compute(hold, player, held instanceof LivingEntity victim ? victim : null, partialTick);
    }

    /** The scene {@code player} (or mob) takes part in this frame as the one held (also while let go), or null. */
    @Nullable
    public static GrabScene asHeld(LivingEntity player, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        for (Hold hold : HOLDS.values()) {
            if (hold.heldId != player.getId()) continue;
            if (mc.level.getEntity(hold.grabberId) instanceof Player grabber) return GrabScene.compute(hold, grabber, player, partialTick);
        }
        return null;
    }

    /**
     * For the automatic test: where the grab of {@code grabber} is, in ticks of this client's clock since
     * it began, since its tear began and since the tear snapped (NaN when it did not), and the limb being
     * torn; null when {@code grabber} holds nobody.
     */
    public record Timing(float sinceGrab, float sinceTear, float sinceSnap, @Nullable Limb tearing, float snapAfter, float sinceSplit) {}

    @Nullable
    public static Timing timing(Entity grabber) {
        Hold hold = holding(grabber);
        if (hold == null) return null;
        float now = ticks;
        return new Timing(now - hold.start, hold.tearing == null ? Float.NaN : now - hold.tearStart, now - hold.snapAt, hold.tearing,
                hold.snapAt - hold.tearStart, hold.splitting ? now - hold.splitStart : Float.NaN);
    }

    /** The local player's view roll from a grab they are in (degrees). */
    public static float cameraRoll(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0.0F;
        GrabScene scene = asGrabber(mc.player, partialTick);
        if (scene == null) scene = asHeld(mc.player, partialTick);
        return scene == null ? 0.0F : scene.cameraRoll();
    }

    /**
     * Whom the grab key would take: the player (or mob that can lose its limbs) under the crosshair, or
     * else the nearest one in front, within reach ({@link GrabTuning#REACH}, the server checks it again).
     */
    @Nullable
    static LivingEntity target(Minecraft mc, LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        double reach = GrabTuning.REACH * player.getScale();
        if (mc.crosshairPickEntity instanceof LivingEntity picked && picked != player && picked.isAlive() && LimbBodies.canBeGrabbed(picked)
                && distanceToBox(eye, picked.getBoundingBox()) <= reach) {
            return picked;
        }
        Vec3 look = player.getViewVector(1.0F);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity other : mc.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach + 1.0))) {
            if (other == player || other.isSpectator() || !other.isAlive() || !LimbBodies.canBeGrabbed(other)) continue;
            double distance = distanceToBox(eye, other.getBoundingBox());
            Vec3 towards = other.getBoundingBox().getCenter().subtract(eye).normalize();
            if (distance <= reach && towards.dot(look) > 0.8 && distance < bestDistance) {
                best = other;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static double distanceToBox(Vec3 point, AABB box) {
        double x = Math.max(Math.max(box.minX - point.x, 0.0), point.x - box.maxX);
        double y = Math.max(Math.max(box.minY - point.y, 0.0), point.y - box.maxY);
        double z = Math.max(Math.max(box.minZ - point.z, 0.0), point.z - box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** A held body's own cry (a player's for a player). */
    private static SoundEvent cry(Entity held) {
        return held instanceof LivingEntity living ? TearEffects.cry(living) : SoundEvents.PLAYER_HURT;
    }

    private static void play(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level().playLocalSound(at.getX(), at.getY() + 1.0, at.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    private static void playAt(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    /** Leaving the world. */
    public static void clear() {
        HOLDS.clear();
        Climb.clear(true);
        CreeperFuse.clear();
        level = null;
        toldHeld = false;
    }
}
