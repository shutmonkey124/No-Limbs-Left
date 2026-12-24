package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.grab.GrabScene;
import fr.nolimbsleft.client.grab.HeldFrame;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.grab.SplitStrands;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.grab.GrabTuning;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbTuning;
import fr.nolimbsleft.ragdoll.Blow;
import fr.nolimbsleft.ragdoll.level.LevelWorld;
import fr.nolimbsleft.ragdoll.level.Pushers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The two halves of a body split in half (client only), from the moment they are free of each other
 * ({@link SplitRenderer}): each falls on its own from where it was drawn ({@link HalfRagdoll}), lies on whatever is there, is
 * shoved by the players who walk into it, and sinks into the ground at the end. Drawn in the world, after the
 * entities ({@code ClientEvents}). The body itself
 * is not drawn any more ({@link #hides}, {@code mixin.client.HiddenBodyMixin}): it dies a moment later, and
 * its corpse would show whole. A client that did not see the split does not have them.
 */
public final class SplitRemains {

    /** What a half wears: armour, clothes. */
    private record Worn(HalfMesh mesh, RenderType type, int color) {}

    private static final class Half {
        final float side;
        final HalfRagdoll ragdoll;
        final HalfRagdoll.Measures measures;
        final HalfMesh mesh;
        final List<Worn> worn = new ArrayList<>();
        /** Where it is, as last drawn. */
        HalfRagdoll.Frames frames;
        /** Drawn as it lies, still: nothing to work out again until it moves. */
        boolean settled;
        boolean landed;
        long thudAt;

        Half(float side, HalfRagdoll ragdoll, HalfRagdoll.Measures measures, HalfMesh mesh) {
            this.side = side;
            this.ragdoll = ragdoll;
            this.measures = measures;
            this.mesh = mesh;
            this.frames = ragdoll.frames(0.0F);
        }
    }

    /** A body in halves; {@code straight}: how it was torn, not bent. */
    private static final class Body {
        final LivingEntity entity;
        final BodyKind kind;
        final ResourceLocation texture;
        final SplitPose straight;
        final HeldFrame frame;
        final List<Half> halves = new ArrayList<>();
        final long born;
        /** For how long nobody has been splitting it, alive still. */
        int forgotten;

        Body(LivingEntity entity, SplitRenderer.Body body, SplitPose torn, HeldFrame frame, long born) {
            this.entity = entity;
            this.kind = body.kind();
            this.texture = body.texture();
            this.straight = torn.straight();
            this.frame = new HeldFrame(frame.feet(), frame.bodyYaw(), frame.scale(), 0.0F, new float[2], 0.0F, new float[2]);
            this.born = born;
        }

        @Nullable
        Half half(float side) {
            for (Half half : halves) if (half.side == side) return half;
            return null;
        }

        /** The strands between the halves, and what is left of them, hang from wherever these are. */
        final SplitStrandMesh.Halves places = new SplitStrandMesh.Halves() {
            @Override
            public Vector3f place(float side, float x, float y, float z, Vector3f dest) {
                straight.place(side, x, y, z, dest);
                return frames(side).at(y).place(y, dest.x, dest.y, dest.z, dest);
            }

            @Override
            public Vector3f turned(float side, float at, float x, float y, float z, Vector3f dest) {
                return frames(side).at(at).turned(at, x, y, z, dest);
            }

            private HalfRagdoll.Frames frames(float side) {
                Half half = half(side);
                return half == null ? halves.get(0).frames : half.frames;
            }
        };

        /** Where the point {@code at} of the straight body is, as {@code half} has it (world). */
        Vec3 toWorld(Half half, Vector3f at) {
            return frame.toWorld(half.frames.at(at.y).place(at.y, at.x, at.y, at.z, new Vector3f()));
        }
    }

    /** How long before the halves came free their speed is taken from (ticks). */
    private static final float SPEED_OVER = 0.25F;
    /** This far below where it was split, a half has fallen out of the world (blocks). */
    private static final double LOST_BELOW = 400.0;
    /** A body nobody splits any more, that has not died after so long (ticks), was let go in the middle: it is whole again. */
    private static final int FORGOTTEN_TICKS = 60;
    /** Players this far from a half's middle may touch it (blocks, for a player's). */
    private static final double REACH = 2.0;

    private static final List<Body> BODIES = new ArrayList<>();
    /** The bodies not drawn: the entity itself, not its id (a player respawned is a new entity with the same id). */
    private static final Set<Entity> HIDDEN = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final RandomSource RANDOM = RandomSource.create();
    private static long ticks;

    private SplitRemains() {}

    /** Whether {@code entity}, split in half and in halves, is not to be drawn any more. */
    public static boolean hides(Entity entity) {
        return !HIDDEN.isEmpty() && HIDDEN.contains(entity);
    }

    // --- From the split's scene ---

    /**
     * The halves of {@code entity}, about to be drawn as {@code body}, are free of each other: from where they were drawn as this
     * tick began, and as fast, they fall on their own. False if they cannot (not held any more).
     */
    static boolean letGo(LivingEntity entity, SplitRenderer.Body body) {
        ClientLevel level = Minecraft.getInstance().level;
        GrabScene now = GrabClient.asHeld(entity, 0.0F);
        GrabScene before = GrabClient.asHeld(entity, -SPEED_OVER);
        if (level == null || now == null || before == null || now.split() == null || before.split() == null) return false;
        if (body.head().isEmpty() || body.torso().isEmpty()) return false;
        Body remains = new Body(entity, body, now.split(), now.heldFrame(), ticks);
        for (float side : new float[] {1.0F, -1.0F}) {
            HalfRagdoll.Measures measures = measures(body, now.split(), side);
            HalfRagdoll ragdoll = new HalfRagdoll(measures, stance(body, now, measures), stance(body, before, measures), SPEED_OVER);
            HalfMesh mesh = new HalfMesh(SplitMesh.half(body, now.split(), side), body.limbs(), side, measures.joints());
            Half half = new Half(side, ragdoll, measures, mesh);
            remains.halves.add(half);
            move(level, half);
        }
        BODIES.add(remains);
        HIDDEN.add(entity);
        return true;
    }

    /** What {@code entity}, whose halves have just been let go, wears over it: cut as it is, kept with them. */
    static void keepLayer(Entity entity, SplitRenderer.Layer layer, SplitPose split, RenderType type, int color) {
        for (Body body : BODIES) {
            if (body.entity != entity) continue;
            for (Half half : body.halves) {
                half.worn.add(new Worn(new HalfMesh(SplitMesh.halfLayer(layer, split, half.side), layer.limbs(), half.side, half.measures.joints()), type, color));
            }
        }
    }

    private static HalfRagdoll.Measures measures(SplitRenderer.Body body, SplitPose split, float side) {
        float[] head = extent(body.head().get(0));
        float[] torso = extent(body.torso().get(0));
        float[][] limbs = new float[2][];
        float[] joints = new float[2];
        for (SplitRenderer.LimbPart part : body.limbs()) {
            Limb limb = part.limb();
            int i = limb.isArm() ? HalfRagdoll.ARM : HalfRagdoll.LEG;
            // The limb's own part comes before its outer layer's.
            if (limb.isRight() == side > 0.0F || limbs[i] != null) continue;
            limbs[i] = extent(part.part());
            joints[i] = BodyShape.jointY(limb, limbs[i][1], limbs[i][4]);
        }
        float neck = split.neck();
        return new HalfRagdoll.Measures(side, (head[3] - head[0]) / 2.0F, head[5] - head[2], (torso[3] - torso[0]) / 2.0F, torso[5] - torso[2],
                neck + head[1], neck, BodyShape.waistY(neck, split.crotch()), split.crotch(), limbs, joints);
    }

    /** The main box of {@code part}, in its own space. */
    private static float[] extent(ModelPart part) {
        return SplitMesh.limb(part).get(0).extent();
    }

    /** How the half of {@code measures} is in {@code scene}. */
    private static HalfRagdoll.Stance stance(SplitRenderer.Body body, GrabScene scene, HalfRagdoll.Measures measures) {
        HeldFrame frame = scene.heldFrame();
        SplitPose split = scene.split();
        SplitPose straight = split.straight();
        float side = measures.side();
        HalfRagdoll.Space space = new HalfRagdoll.Space(new Vector3d(frame.feet().x, frame.feet().y, frame.feet().z),
                new Quaterniond().rotationY(Math.toRadians(180.0 - frame.bodyYaw())), Limb.PIXEL * frame.scale());
        float middle = HalfRagdoll.middle(measures);
        HalfRagdoll.Line line = (y, place, turn) -> {
            // Where the straight half's middle line goes: the crack has already moved that half off it a little.
            Vector3f opened = straight.place(side, middle, y, 0.0F, new Vector3f());
            Vector3f off = SplitPose.turned(split.turn(side, y), opened.x - middle, opened.y - y, 0.0F, opened);
            split.place(side, middle, y, 0.0F, place).sub(off);
            turn.rotationZ(split.turn(side, y));
        };
        HalfRagdoll.Hang[] limbs = new HalfRagdoll.Hang[2];
        for (SplitRenderer.LimbPart part : body.limbs()) {
            Limb limb = part.limb();
            int i = limb.isArm() ? HalfRagdoll.ARM : HalfRagdoll.LEG;
            if (limb.isRight() == side > 0.0F || limbs[i] != null) continue;
            Vector3f rest = rest(part.part());
            Vector3fc rotation = scene.rotation(limb);
            if (rotation == null) rotation = new Vector3f();
            limbs[i] = new HalfRagdoll.Hang(split.placeLimb(limb, rest.x, rest.y, rest.z, rotation.x(), new Vector3f()),
                    new Quaternionf().rotationZYX(rotation.z() + split.limbTurn(limb, rest.y), rotation.y(), rotation.x()));
        }
        return new HalfRagdoll.Stance(space, line, limbs);
    }

    private static Vector3f rest(ModelPart part) {
        //? if >=26.1 {
        /*return new Vector3f(part.getInitialPose().x(), part.getInitialPose().y(), part.getInitialPose().z());
        *///?} else {
        return new Vector3f(part.getInitialPose().x, part.getInitialPose().y, part.getInitialPose().z);
        //?}
    }

    // --- Their life ---

    /** The end of a client tick: the halves move, sink and go in the end; a body gone from the world is forgotten. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        ticks++;
        for (Iterator<Body> it = BODIES.iterator(); it.hasNext(); ) {
            Body body = it.next();
            body.forgotten = body.entity.isAlive() && !body.entity.isRemoved() && !GrabClient.isBeingSplit(body.entity) ? body.forgotten + 1 : 0;
            if (body.forgotten > FORGOTTEN_TICKS) HIDDEN.remove(body.entity);
            if (ticks - body.born > GoreTuning.SPLIT_REMAINS_TICKS || body.forgotten > FORGOTTEN_TICKS) {
                it.remove();
                continue;
            }
            for (Half half : body.halves) {
                move(level, half);
                sounds(level, body, half);
                pool(mc, level, body, half);
            }
            body.halves.removeIf(half -> half.ragdoll.center(1.0).y < body.frame.feet().y - LOST_BELOW);
            if (body.halves.isEmpty()) it.remove();
        }
        HIDDEN.removeIf(Entity::isRemoved);
    }

    private static void move(ClientLevel level, Half half) {
        Vector3d center = half.ragdoll.center(1.0);
        AABB around = new AABB(center.x, center.y, center.z, center.x, center.y, center.z).inflate(REACH * half.ragdoll.size());
        half.ragdoll.topple();
        half.ragdoll.ragdoll.tick(new LevelWorld(level), Pushers.in(level, around));
        half.ragdoll.ticked();
        if (!half.ragdoll.isStill()) half.settled = false;
    }

    /** A half ({@code side}, 1: the left one) a line meets, and where. */
    public record Aimed(LivingEntity body, float side, Blow.Aim aim) {}

    /** The first half the line of {@code reach} from {@code from} along {@code way} meets, or null. */
    @Nullable
    public static Aimed aim(Vec3 from, Vec3 way, double reach) {
        Aimed nearest = null;
        for (Body body : BODIES) {
            if (isSinking(body)) continue;
            for (Half half : body.halves) {
                Blow.Aim aim = half.ragdoll.ragdoll.aim(from.x, from.y, from.z, way.x, way.y, way.z, nearest == null ? reach : nearest.aim().distance(), LimbTuning.BLOW_MARGIN);
                if (aim != null) nearest = new Aimed(body.entity, half.side, aim);
            }
        }
        return nearest;
    }

    /** The half {@code side} of {@code owner} nearest to {@code at}, if there is one, takes {@code blow}; returns whose it was. */
    @Nullable
    public static LivingEntity strike(UUID owner, float side, Vec3 at, Blow blow) {
        Half nearest = null;
        Body whose = null;
        double distance = Double.MAX_VALUE;
        for (Body body : BODIES) {
            Half half = body.entity.getUUID().equals(owner) && !isSinking(body) ? body.half(side) : null;
            if (half == null) continue;
            double away = half.ragdoll.center(1.0).distanceSquared(at.x, at.y, at.z);
            if (away >= distance) continue;
            nearest = half;
            whose = body;
            distance = away;
        }
        if (nearest == null) return null;
        nearest.ragdoll.ragdoll.strike(blow);
        nearest.settled = false;
        return whose.entity;
    }

    private static boolean isSinking(Body body) {
        return ticks - body.born > GoreTuning.SPLIT_REMAINS_TICKS - GoreTuning.SPLIT_SINK_TICKS;
    }

    /** It lands, then thuds each time it falls again. */
    private static void sounds(ClientLevel level, Body body, Half half) {
        if (!half.landed) {
            if (!half.ragdoll.isDown()) return;
            half.landed = true;
            half.thudAt = ticks;
            half.frames = half.ragdoll.frames(1.0F);
            SplitLanding.play(level, half.side, body.kind, half.mesh.posed.gore, body.straight.top(), at -> body.toWorld(half, at));
            return;
        }
        if (half.ragdoll.ragdoll.impact() < HalfTuning.THUD_SPEED || ticks - half.thudAt < HalfTuning.THUD_EVERY) return;
        half.thudAt = ticks;
        Vector3d where = half.ragdoll.center(1.0);
        level.playLocalSound(where.x, where.y, where.z, SoundEvents.MUD_FALL, SoundSource.PLAYERS, 0.8F, 0.6F, false);
    }

    /** Blood running out of the cut, spreading on the ground around it, further and further. */
    private static void pool(Minecraft mc, ClientLevel level, Body body, Half half) {
        long age = ticks - body.born;
        List<TornMesh.Quad> relief = half.mesh.posed.relief;
        if (!half.mesh.posed.gore || relief.isEmpty() || !half.landed || mc.player == null || !ClientConfig.gore()) return;
        if (age > GoreTuning.SPLIT_POOL_TICKS || (age + (half.side > 0.0F ? 3 : 0)) % GoreTuning.SPLIT_POOL_EVERY != 0) return;
        float[] from = relief.get(RANDOM.nextInt(relief.size())).corners()[0];
        double reach = GoreTuning.SPLIT_POOL_REACH * Mth.sqrt((float) age / GoreTuning.SPLIT_POOL_TICKS);
        double angle = RANDOM.nextDouble() * Mth.TWO_PI;
        Vec3 at = body.frame.toWorld(new Vector3f(from[0], from[1], from[2])).add(Math.cos(angle) * reach, 0.1, Math.sin(angle) * reach);
        Blood.pool(level, mc.player, at, Mth.lerp(RANDOM.nextFloat(), GoreTuning.SPLIT_POOL_MIN, GoreTuning.SPLIT_POOL_MAX));
    }

    // --- Drawing ---

    /** Draws into {@code target}, {@code view} placing world - {@code camera} coordinates, at {@code partialTick}. */
    public static void draw(DrawTarget target, PoseStack view, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || BODIES.isEmpty()) return;
        for (Body body : BODIES) {
            pose(body, partialTick);
            HeldFrame frame = body.frame;
            float age = ticks - body.born + partialTick;
            float sink = Math.max(0.0F, age - (GoreTuning.SPLIT_REMAINS_TICKS - GoreTuning.SPLIT_SINK_TICKS)) / GoreTuning.SPLIT_SINK_TICKS;
            view.pushPose();
            Vec3 at = frame.feet().subtract(camera);
            view.translate(at.x, at.y - sink * GoreTuning.SPLIT_SINK_DEPTH * frame.scale(), at.z);
            // As the living entity renderer places a model: turned by the body's yaw, flipped, at the player's scale.
            Poses.rotateDegrees(view, Axis.YP, 180.0F - frame.bodyYaw());
            float scale = 0.9375F * frame.scale();
            view.scale(-scale, -scale, scale);
            view.translate(0.0F, -1.501F, 0.0F);
            for (Half half : body.halves) {
                Vector3d center = half.ragdoll.center(partialTick);
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(center.x, center.y, center.z));
                SplitRenderer.draw(half.mesh.posed, body.texture, light, OverlayTexture.NO_OVERLAY, view, target);
                for (Worn worn : half.worn) {
                    target.draw(view, worn.type(), (pose, buffer) ->
                            GoreQuads.emit(worn.mesh().posed.skin, pose, buffer, light, OverlayTexture.NO_OVERLAY, worn.color()));
                }
            }
            view.popPose();
        }
    }

    /** Puts the meshes of {@code body}'s halves where these are, unless they lie as last drawn. */
    private static void pose(Body body, float partialTick) {
        float time = body.straight.time() + ticks - body.born + partialTick;
        for (Half half : body.halves) if (!half.settled) half.frames = half.ragdoll.frames(partialTick);
        // Strands still whole go with the first half, their ends each with its own.
        boolean joined = body.halves.size() == 2 && time <= SplitStrands.LAST_SNAP;
        for (int i = 0; i < body.halves.size(); i++) {
            Half half = body.halves.get(i);
            if (half.settled) continue;
            half.mesh.pose(half.frames);
            for (Worn worn : half.worn) worn.mesh().pose(half.frames);
            if (half.mesh.posed.gore) strands(body, half, time, joined, i == 0);
            half.settled = half.ragdoll.isStill() && time > GrabTuning.SPLIT_LAID_TICK;
        }
    }

    private static void strands(Body body, Half half, float time, boolean joined, boolean first) {
        List<TornMesh.Quad> strands = new ArrayList<>();
        if (joined && !first) return;
        SplitStrandMesh.add(body.straight, body.places, time, joined ? new float[] {1.0F, -1.0F} : new float[] {half.side}, strands);
        for (TornMesh.Quad strand : strands) half.mesh.posed.cut.add(SplitMesh.facing(strand));
    }

    // --- For the automatic test ---

    /** How many halves of split bodies there are. */
    public static int count() {
        int count = 0;
        for (Body body : BODIES) count += body.halves.size();
        return count;
    }

    /** Whether all of them lie still. */
    public static boolean areStill() {
        for (Body body : BODIES) for (Half half : body.halves) if (!half.ragdoll.isStill()) return false;
        return true;
    }

    /** How high the lowest half's middle is above where its body stood (blocks, down: negative). */
    public static double lowest() {
        double lowest = Double.MAX_VALUE;
        for (Body body : BODIES) for (Half half : body.halves) lowest = Math.min(lowest, half.ragdoll.center(1.0).y - body.frame.feet().y);
        return lowest;
    }

    /** Where the middle of each half is. */
    public static List<Vec3> places() {
        List<Vec3> places = new ArrayList<>();
        for (Body body : BODIES) {
            for (Half half : body.halves) {
                Vector3d center = half.ragdoll.center(1.0);
                places.add(new Vec3(center.x, center.y, center.z));
            }
        }
        return places;
    }

    /** Leaving the world. */
    public static void clear() {
        BODIES.clear();
        HIDDEN.clear();
    }
}
