package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.grab.HeldFrame;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.limb.BodyFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBodies;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The heads torn off that this client sees, each with the spine it pulled out ({@link Spine}), by its
 * owner's UUID. A head torn off by a grabber is held in their hand ({@link GrabScene#heldHead}) while
 * the spine comes out of the body, vertebra by vertebra, cracking; the head the server then throws (a
 * {@link SeveredLimb}) starts from where the hand held it and goes its own way over a few ticks, the
 * spine hanging from it all along. A head torn off by the limb command is thrown at once, its spine
 * whipping out of the body after it. With gore on, the spine drips. A player who respawned can lose a new
 * head while the last one still lies about: the last one keeps its spine, and is never taken for the new one. Ticked at the end of each client
 * tick ({@code ClientEvents}), after the grabs; drawn by {@link HeadRenderer} from {@link #drawn}.
 */
public final class Decapitations {

    /** Where the spine leaves the head (its own pixels): the socket at the back of its neck. */
    static final Vector3fc SPINE_ROOT = new Vector3f(0.0F, Limb.HEAD.tearY() - GoreTuning.NECK_SOCKET, LimbTuning.SPINE_DEPTH);
    private static final Vector3fc BACK = new Vector3f(0.0F, 0.0F, 1.0F);
    /** Down the neck, out of the head (the head's own space, y down). */
    private static final Vector3fc NECK = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final RandomSource RANDOM = RandomSource.create();

    /** One head, held or thrown. */
    private static final class Severed {
        /** Tells this head from the others, earlier ones of the same owner included. */
        final int id = ++headsTorn;
        final UUID owner;
        /** What the body it came off is made of: flesh bleeds from the spine's end, bone does not. */
        final BodyKind kind;
        /** The body it came off, where its spine lies at first when it is thrown off at once (null when held). */
        @Nullable
        final BodyFrame body;
        final boolean held;
        @Nullable
        Spine spine;
        int entityId = -1;
        @Nullable
        HeadPlacement lastHeld;
        /** From the thrown head to where the hand held it when it showed up, and since when (ticks of {@link #ticks}). */
        Vec3 handoffOffset = Vec3.ZERO;
        Quaternionf handoffTurn = new Quaternionf();
        float handoffStart = Float.NaN;
        int age;
        int popped;
        /** Head entities of the same owner from before this tear (earlier heads still lying about): never this one's. */
        final Set<Integer> earlier = new HashSet<>();
        /** What it wears. */
        List<HeadGear.Layer> gear = List.of();

        Severed(UUID owner, BodyKind kind, @Nullable BodyFrame body, boolean held) {
            this.owner = owner;
            this.kind = kind;
            this.body = body;
            this.held = held;
        }
    }

    /**
     * One head as a frame draws it ({@code id}: which head torn off on this client, the latest the highest):
     * its placement, its spine's nodes and each vertebra's turn (world), and for the automatic test, where
     * the grabber's hand grips it and is aimed (null once thrown); and while it is in the hand, its tear and
     * the hole its spine comes out of (world), and whether some of it is still {@code inBody}; and what the head wears.
     */
    public record DrawnHead(UUID owner, int id, BodyKind kind, float time, HeadPlacement placement, Vec3[] nodes, Quaternionf[] turns,
                            @Nullable Vec3 grip, @Nullable Vec3 handTarget, @Nullable HeadTear tear, @Nullable Vec3 hole, boolean inBody,
                            List<HeadGear.Layer> gear) {}

    private static final Map<UUID, Severed> HEADS = new HashMap<>();
    /** Earlier heads of owners who lost a new one since (respawned in between), followed as long as their entity lasts. */
    private static final List<Severed> EARLIER = new ArrayList<>();
    private static long ticks;
    private static int headsTorn;
    private static boolean recording;
    private static final List<DrawnHead> RECORDED = new ArrayList<>();

    private Decapitations() {}

    /**
     * The server tore {@code lost} off {@code player} (or a mob): if the head is among them, it is followed
     * from now on (a creeper's or a spider's without a spine), but not one off what does not live (an armour stand's: its head is a severed limb like any).
     */
    public static void onTorn(UUID player, Set<Limb> lost) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !lost.contains(Limb.HEAD)) return;
        LivingEntity owner = LimbPresence.body(level, player);
        BodyKind kind = owner == null ? BodyKind.FLESH : TearEffects.kindOf(owner);
        if (!kind.isAlive()) return;
        boolean held = owner != null && GrabClient.isTearingHead(owner);
        BodyFrame body = owner == null || held ? null : new BodyFrame(owner.position(), owner.yBodyRot, LimbBodies.frameScale(owner));
        if (body != null && LimbBodies.build(owner) == fr.nolimbsleft.limb.LimbBuild.WARDEN) {
            body = new BodyFrame(owner.position().add(0, -LimbBodies.torsoTop(owner) * Limb.PIXEL * LimbBodies.frameScale(owner), 0),
                    owner.yBodyRot, LimbBodies.frameScale(owner));
        }
        Severed head = new Severed(player, kind, body, held);
        if (held) head.gear = HeadGear.take(player);
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb().isHead() && severed.owner().equals(player)) head.earlier.add(severed.getId());
        }
        Severed previous = HEADS.put(player, head);
        if (previous != null && previous.entityId >= 0) EARLIER.add(previous);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            clear();
            return;
        }
        ticks++;
        for (Entity entity : level.entitiesForRendering()) {
            //? if <1.20.2 {
            /*if (entity instanceof SeveredLimb piece) fr.nolimbsleft.client.mob.mc1.WardenParts.ensureLook(piece);
            *///?}
            // A head thrown before this client saw it torn off (joining, or coming closer): followed too.
            if (entity instanceof SeveredLimb severed && severed.limb().isHead() && severed.bodyKind().isAlive() && !HEADS.containsKey(severed.owner())) {
                HEADS.put(severed.owner(), new Severed(severed.owner(), severed.bodyKind(), null, false));
            }
        }
        for (Iterator<Severed> it = HEADS.values().iterator(); it.hasNext(); ) {
            Severed head = it.next();
            head.age++;
            if (!tick(level, head)) it.remove();
        }
        for (Iterator<Severed> it = EARLIER.iterator(); it.hasNext(); ) {
            Severed head = it.next();
            head.age++;
            if (!tick(level, head)) it.remove();
        }
    }

    /** One head's tick; false once it is gone. */
    private static boolean tick(ClientLevel level, Severed head) {
        SeveredLimb thrown = thrown(level, head);
        if (thrown == null && head.entityId >= 0) return false;
        LivingEntity owner = LimbPresence.body(level, head.owner);
        if (thrown != null && head.entityId < 0) {
            head.entityId = thrown.getId();
            // Both where the next frame starts from (partial tick 0): the hand's head, and the thrown one.
            GrabScene scene = head.held && owner != null ? GrabClient.asHeld(owner, 0.0F) : null;
            HeadPlacement lastInHand = scene != null && scene.heldHead() != null ? scene.heldHead() : head.lastHeld;
            if (lastInHand != null) {
                HeadPlacement own = HeadPlacement.of(thrown, 0.0F);
                head.handoffOffset = own.offsetTo(lastInHand);
                head.handoffTurn = own.turnTo(lastInHand);
                head.handoffStart = ticks - 1;
            }
        }
        HeadPlacement placement = null;
        HeadPlacement before = null;
        Spine.Channel channel = null;
        boolean inHand = false;
        if (thrown != null) {
            placement = placement(head, thrown, 1.0F);
            before = placement(head, thrown, 0.0F);
        } else if (head.held && owner != null) {
            GrabScene scene = GrabClient.asHeld(owner, 1.0F);
            inHand = scene != null && scene.heldHead() != null;
            if (inHand) {
                head.lastHeld = scene.heldHead();
                channel = channel(scene.heldFrame(), owner);
                GrabScene earlier = GrabClient.asHeld(owner, 0.0F);
                before = earlier != null ? earlier.heldHead() : null;
            }
            placement = head.lastHeld;
        }
        if (placement == null) return head.age < SpineTuning.LOST_TICKS;
        Vec3 skull = placement.toWorld(SPINE_ROOT);
        Vec3 neck = neck(placement);
        if (!head.kind.hasSpine()) return thrown != null || inHand || head.age < SpineTuning.LOST_TICKS;
        if (head.spine == null) {
            Vec3 previousSkull = before != null ? before.toWorld(SPINE_ROOT) : skull;
            head.spine = new Spine(level, skull, previousSkull, neck, placement.scale(), channel, laid(head));
        } else {
            head.spine.tick(level, skull, neck, channel);
        }
        sounds(level, head, owner);
        if (ClientConfig.gore() && head.kind.bleeds() && head.age < SpineTuning.DRIP_TICKS && RANDOM.nextFloat() < SpineTuning.DRIP_CHANCE) {
            Blood.drip(head.spine.end(), new Vec3((RANDOM.nextDouble() - 0.5) * 0.02, -0.02, (RANDOM.nextDouble() - 0.5) * 0.02));
        }
        return thrown != null || inHand || head.age < SpineTuning.LOST_TICKS;
    }

    /** The way the neck points out of a head placed as {@code placement} (world, unit). */
    private static Vec3 neck(HeadPlacement placement) {
        Vector3f down = placement.direction(NECK).normalize();
        return new Vec3(down.x, down.y, down.z);
    }

    /** Each vertebra coming out of the body cracks. */
    private static void sounds(ClientLevel level, Severed head, @Nullable LivingEntity owner) {
        int out = head.spine.vertebraeOut();
        if (!head.held || out <= head.popped || owner == null) {
            head.popped = Math.max(head.popped, out);
            return;
        }
        head.popped = out;
        Vec3 at = owner.position().add(0.0, owner.getBbHeight() * 0.85, 0.0);
        float pitch = 1.3F + RANDOM.nextFloat() * 0.4F;
        if (ClientConfig.gore() || !head.kind.bleeds()) {
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, SpineTuning.POP_VOLUME, pitch, false);
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, SpineTuning.POP_VOLUME * 0.6F, 0.6F, false);
        } else {
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.WOOL_HIT, SoundSource.PLAYERS, SpineTuning.POP_VOLUME, pitch, false);
        }
    }

    @Nullable
    private static SeveredLimb thrown(ClientLevel level, Severed head) {
        if (head.entityId >= 0) return level.getEntity(head.entityId) instanceof SeveredLimb severed ? severed : null;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof SeveredLimb severed && severed.limb().isHead() && severed.owner().equals(head.owner)
                    && !head.earlier.contains(severed.getId())) {
                return severed;
            }
        }
        return null;
    }

    /** A thrown head: where its entity is, coming from where the hand held it. */
    private static HeadPlacement placement(Severed head, SeveredLimb thrown, float partialTick) {
        HeadPlacement own = HeadPlacement.of(thrown, partialTick);
        if (Float.isNaN(head.handoffStart)) return own;
        float t = (ticks - 1 + partialTick - head.handoffStart) / SpineTuning.HANDOFF_TICKS;
        float x = Mth.clamp(t, 0.0F, 1.0F);
        float weight = 1.0F - x * x * (3.0F - 2.0F * x);
        return weight <= 0 ? own : own.shifted(head.handoffOffset, head.handoffTurn, weight);
    }

    /** The spine's way through a held body: from the hole at the top of its neck down the back of the torso. */
    private static Spine.Channel channel(HeldFrame frame, LivingEntity owner) {
        float neck = NeckPlaces.of(owner).y();
        return depth -> frame.toWorld(new Vector3f(0.0F, neck - GoreTuning.NECK_HOLE_FLOOR + depth, LimbTuning.SPINE_DEPTH));
    }

    /** Where a spine thrown out at once lies at first: still along the body it came out of (null: hanging down). */
    @Nullable
    private static Vec3[] laid(Severed head) {
        if (head.body == null || head.held) return null;
        Vec3[] nodes = new Vec3[Spine.NODES - 1];
        for (int i = 1; i < Spine.NODES; i++) {
            nodes[i - 1] = head.body.toWorld(new Vector3f(0.0F, -GoreTuning.NECK_HOLE_FLOOR + i * LimbTuning.SPINE_PITCH, LimbTuning.SPINE_DEPTH));
        }
        return nodes;
    }

    /** The heads and spines a frame draws, at {@code partialTick}. */
    public static List<DrawnHead> drawn(float partialTick) {
        List<DrawnHead> drawn = new ArrayList<>();
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return drawn;
        float time = ticks - 1 + partialTick;
        List<Severed> heads = new ArrayList<>(EARLIER);
        heads.addAll(HEADS.values());
        for (Severed head : heads) {
            SeveredLimb thrown = head.entityId >= 0 && level.getEntity(head.entityId) instanceof SeveredLimb severed ? severed : null;
            // Its entity gone from this client (sunk away, out of sight, or the dead viewer left the world): forgotten at the tick's end.
            if (head.entityId >= 0 && thrown == null) continue;
            HeadPlacement placement;
            Spine.Channel channel = null;
            Vec3 grip = null;
            Vec3 handTarget = null;
            HeadTear tear = null;
            Vec3 hole = null;
            float sink = 0.0F;
            if (thrown != null) {
                placement = placement(head, thrown, partialTick);
                sink = thrown.sink(partialTick);
            } else {
                LivingEntity owner = LimbPresence.body(level, head.owner);
                GrabScene scene = owner == null ? null : GrabClient.asHeld(owner, partialTick);
                if (scene != null && scene.heldHead() != null) {
                    placement = scene.heldHead();
                    if (head.kind.hasSpine()) {
                        channel = channel(scene.heldFrame(), owner);
                        hole = channel.at(0.0F);
                    }
                    tear = scene.headTear();
                    grip = scene.headGrip();
                    handTarget = scene.tearingHandTarget();
                } else {
                    placement = head.lastHeld;
                }
            }
            if (placement == null) continue;
            if (!head.kind.hasSpine()) {
                drawn.add(new DrawnHead(head.owner, head.id, head.kind, time, placement, new Vec3[0], new Quaternionf[0], grip, handTarget, tear, null, false, head.gear));
                continue;
            }
            if (head.spine == null) {
                // Torn off since the last tick: this frame already shows it in the hand.
                if (channel == null) continue;
                Vec3 skull = placement.toWorld(SPINE_ROOT);
                head.spine = new Spine(level, skull, skull, neck(placement), placement.scale(), channel, null);
            }
            Vec3[] nodes = head.spine.drawn(partialTick, placement.toWorld(SPINE_ROOT), channel);
            // A thrown head sinking away at the end of its time takes its spine down with it.
            if (sink > 0) for (int i = 0; i < nodes.length; i++) nodes[i] = nodes[i].subtract(0.0, sink, 0.0);
            DrawnHead frame = new DrawnHead(head.owner, head.id, head.kind, time, placement, nodes, Spine.turns(nodes, placement.direction(BACK)), grip, handTarget, tear, hole, channel != null && !head.spine.isOut(), head.gear);
            drawn.add(frame);
            if (recording) RECORDED.add(frame);
        }
        return drawn;
    }

    /** Whether the head of {@code owner} is followed here (held or thrown), for the automatic test. */
    public static boolean isFollowed(UUID owner) {
        Severed head = HEADS.get(owner);
        return head != null && (head.spine != null || !head.kind.hasSpine());
    }

    /** How many of the spine's vertebrae of {@code owner}'s head are out of the body (-1: none followed), for the automatic test. */
    public static int vertebraeOut(UUID owner) {
        Severed head = HEADS.get(owner);
        return head == null || head.spine == null ? -1 : head.spine.vertebraeOut();
    }

    /** How far the spine of {@code owner}'s head moved in the last tick (blocks, -1: none followed), for the automatic test. */
    public static double spineMotion(UUID owner) {
        Severed head = HEADS.get(owner);
        return head == null || head.spine == null ? -1.0 : head.spine.motion();
    }

    /** For the automatic test: keeps every drawn head from now on, until {@link #drainFrames}. */
    public static void recordFrames(boolean on) {
        recording = on;
        RECORDED.clear();
    }

    public static List<DrawnHead> drainFrames() {
        List<DrawnHead> frames = new ArrayList<>(RECORDED);
        RECORDED.clear();
        return frames;
    }

    /** Leaving the world. */
    public static void clear() {
        HEADS.clear();
        EARLIER.clear();
        RECORDED.clear();
        HeadGear.clear();
    }
}
