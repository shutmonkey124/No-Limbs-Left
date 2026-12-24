package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.Vertices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws {@link Blood}, after the world's entities ({@code ClientEvents}), in world - camera coordinates
 * placed by the view's pose (the camera's rotation in 1.20.1, nothing since): the blood on blocks ({@link BloodStains}) as pictures lying on their
 * faces, fading at the end, and the drops and bits of flesh as small boxes, a drop drawn out along its flight.
 * Nothing with gore off.
 */
public final class BloodRenderer {

    /** How far a splatter stands off its face: a little, and a little more far away, against depth fighting. */
    private static final double LIFT = 0.003;
    private static final double LIFT_PER_BLOCK = 0.00015;
    private static final double LIFT_STEP = 0.0004;

    private BloodRenderer() {}

    /** Draws into {@code target}, {@code view} placing world - {@code camera} coordinates, at {@code partialTick}. */
    public static void draw(DrawTarget target, PoseStack view, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !ClientConfig.gore()) return;
        for (BloodLook blood : BloodLook.values()) {
            target.draw(view, RenderType.entityTranslucent(blood.stains()), (pose, buffer) -> {
                pools(blood, pose, buffer, level, camera, partialTick);
                splatters(blood, pose, buffer, level, camera, partialTick);
                runs(blood, pose, buffer, level, camera, partialTick);
            });
            target.draw(view, RenderType.entityCutoutNoCull(blood.gore()), (pose, buffer) -> drops(blood, pose, buffer, level, camera, partialTick));
        }
    }

    /** Pools, cut along the blocks they lie over: only where those are as high. */
    private static void pools(BloodLook blood, PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float partialTick) {
        Vector3f normal = Direction.UP.step();
        int index = 0;
        for (BloodStains.Pool pool : BloodStains.pools()) {
            index++;
            if (pool.blood != blood) continue;
            double distance = pool.center.distanceTo(camera);
            float size = pool.size(partialTick);
            if (distance > GoreTuning.DRAW_DISTANCE || size <= 0.0F) continue;
            int color = BloodStains.color(pool.fed(), partialTick);
            if (color >>> 24 == 0) continue;
            double y = pool.center.y + LIFT + LIFT_PER_BLOCK * distance + index % 4 * LIFT_STEP;
            double left = pool.center.x - size / 2.0F;
            double back = pool.center.z - size / 2.0F;
            for (int dx = -BloodStains.Pool.AROUND; dx <= BloodStains.Pool.AROUND; dx++) {
                for (int dz = -BloodStains.Pool.AROUND; dz <= BloodStains.Pool.AROUND; dz++) {
                    BlockPos block = pool.on.offset(dx, 0, dz);
                    double x0 = Math.max(left, block.getX());
                    double x1 = Math.min(left + size, block.getX() + 1.0);
                    double z0 = Math.max(back, block.getZ());
                    double z1 = Math.min(back + size, block.getZ() + 1.0);
                    if (x1 <= x0 || z1 <= z0 || !pool.isHeld(dx, dz)) continue;
                    int light = LevelRenderer.getLightColor(level, block.above());
                    double[][] corners = {{x0, z0}, {x0, z1}, {x1, z1}, {x1, z0}};
                    for (double[] corner : corners) {
                        float s = (float) ((corner[0] - left) / size);
                        float t = (float) ((corner[1] - back) / size);
                        for (int quarter = 0; quarter < pool.quarters; quarter++) {
                            float turned = 1.0F - t;
                            t = s;
                            s = turned;
                        }
                        vertex(pose, buffer, new Vec3(corner[0], y, corner[1]).subtract(camera), 0.0F, 0.0F, 0.0F, color, BloodPicture.POOL.u(pool.variant, s),
                                BloodPicture.POOL.v(t), light, normal);
                    }
                }
            }
        }
    }

    private static void splatters(BloodLook blood, PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float partialTick) {
        int index = 0;
        for (BloodStains.Splatter splatter : BloodStains.splatters()) {
            index++;
            if (splatter.blood() != blood) continue;
            double distance = splatter.center().distanceTo(camera);
            if (distance > GoreTuning.DRAW_DISTANCE) continue;
            int color = BloodStains.color(splatter.born(), partialTick);
            if (color >>> 24 == 0) continue;
            Direction face = splatter.face();
            // Two directions along the face, turned by the splatter's angle.
            Vec3 across = BloodStains.across(face);
            Vec3 up = BloodStains.up(face, across);
            float cos = Mth.cos(splatter.angle());
            float sin = Mth.sin(splatter.angle());
            Vector3f a = across.scale(cos).add(up.scale(sin)).scale(splatter.length() / 2.0F).toVector3f();
            Vector3f b = across.scale(sin).subtract(up.scale(cos)).scale(splatter.width() / 2.0F).toVector3f();
            BloodPicture picture = splatter.picture();
            int variant = splatter.variant();
            stain(pose, buffer, level, camera, splatter.center(), face, a, b, distance, index % 8, color, picture.u(variant, 0.0F), picture.u(variant, 1.0F),
                    picture.v(0.0F), picture.v(1.0F));
        }
    }

    /** Drips down the walls, let down with their heavy end. */
    private static void runs(BloodLook blood, PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float partialTick) {
        int index = 0;
        for (BloodStains.Run run : BloodStains.runs()) {
            index++;
            if (run.blood() != blood) continue;
            double distance = run.top().distanceTo(camera);
            if (distance > GoreTuning.DRAW_DISTANCE) continue;
            int color = BloodStains.color(run.born(), partialTick);
            if (color >>> 24 == 0) continue;
            float reach = run.reach(Blood.now() - run.born() + partialTick);
            if (reach <= 1.0E-3F) continue;
            // The picture's texels are as big along it as across, as long as it lasts.
            float whole = run.width() * 4.0F;
            Vector3f a = BloodStains.across(run.face()).scale(run.width() / 2.0F).toVector3f();
            stain(pose, buffer, level, camera, run.top().add(0.0, -reach / 2.0F, 0.0), run.face(), a, new Vector3f(0.0F, -reach / 2.0F, 0.0F), distance,
                    8 + index % 4, color, BloodPicture.WALL_RUN.u(run.variant(), 0.0F), BloodPicture.WALL_RUN.u(run.variant(), 1.0F),
                    BloodPicture.WALL_RUN.v(1.0F - Math.min(1.0F, reach / whole)), BloodPicture.WALL_RUN.v(1.0F));
        }
    }

    /** A picture lying on {@code face}: {@code a} half its width, to its right, {@code b} half its height, downwards in it; {@code layer}: which lie over which. */
    private static void stain(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, Vec3 at, Direction face, Vector3f a, Vector3f b,
                              double distance, int layer, int color, float u0, float u1, float v0, float v1) {
        Vector3f normal = face.step();
        double lift = LIFT + LIFT_PER_BLOCK * distance + (4 + layer) * LIFT_STEP;
        Vec3 center = at.add(normal.x * lift, normal.y * lift, normal.z * lift).subtract(camera);
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.add(normal.x * 0.5, normal.y * 0.5, normal.z * 0.5)));
        vertex(pose, buffer, center, -a.x - b.x, -a.y - b.y, -a.z - b.z, color, u0, v0, light, normal);
        vertex(pose, buffer, center, -a.x + b.x, -a.y + b.y, -a.z + b.z, color, u0, v1, light, normal);
        vertex(pose, buffer, center, a.x + b.x, a.y + b.y, a.z + b.z, color, u1, v1, light, normal);
        vertex(pose, buffer, center, a.x - b.x, a.y - b.y, a.z - b.z, color, u1, v0, light, normal);
    }

    private static void drops(BloodLook blood, PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float partialTick) {
        for (Blood.Drop drop : Blood.drops()) {
            if (drop.blood != blood) continue;
            Vec3 at = new Vec3(Mth.lerp(partialTick, drop.xo, drop.x), Mth.lerp(partialTick, drop.yo, drop.y), Mth.lerp(partialTick, drop.zo, drop.z));
            double distance = at.distanceTo(camera);
            if (distance > GoreTuning.DRAW_DISTANCE) continue;
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at));
            Vec3 center = at.subtract(camera);
            if (drop.bit) bit(pose, buffer, drop, center, light, partialTick);
            else drop(pose, buffer, drop, center, light, distance < GoreTuning.DROP_TAIL_DISTANCE);
        }
    }

    /** A drop, drawn out along its flight, the faster the longer and the thinner, with a tail behind it. */
    private static void drop(PoseStack.Pose pose, VertexConsumer buffer, Blood.Drop drop, Vec3 center, int light, boolean tail) {
        float speed = (float) drop.speed();
        float stretch = Math.min(GoreTuning.DROP_STRETCH_MAX, speed * GoreTuning.DROP_STRETCH);
        Vector3f along = speed < 1.0E-4F ? new Vector3f(0.0F, -1.0F, 0.0F) : new Vector3f((float) drop.vx, (float) drop.vy, (float) drop.vz).div(speed);
        Vector3f side = sideOf(along);
        Vector3f other = new Vector3f(along).cross(side);
        float half = drop.size / 2.0F;
        float thin = half / (float) Math.sqrt(1.0F + stretch * 0.5F);
        float length = half * (1.0F + 0.35F * stretch);
        box(pose, buffer, center, along, side, other, length, thin, thin, GoreMaterial.BLOOD, drop.look, light);
        if (!tail || stretch < 0.3F) return;
        tail(pose, buffer, center, along, side, other, length, half * (1.0F + 2.0F * stretch), thin, drop.look, light);
    }

    /** From the back of a drop, narrowing to a point {@code reach} behind. */
    private static void tail(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vector3f along, Vector3f side, Vector3f other, float length,
                             float reach, float thin, int pick, int light) {
        float u = (GoreMaterial.BLOOD.u() + Math.floorMod(pick, GoreMaterial.BLOOD.width() - 2)) / GoreMaterial.TEXTURE_SIZE;
        float v = (GoreMaterial.BLOOD.v() + Math.floorMod(pick >> 5, GoreMaterial.BLOOD.height() - 2)) / GoreMaterial.TEXTURE_SIZE;
        float texel = 1.0F / GoreMaterial.TEXTURE_SIZE;
        Vec3 back = center.subtract(along.x * length, along.y * length, along.z * length);
        Vector3f tip = new Vector3f(along).mul(-reach);
        Vector3f[] axes = {side, other};
        for (int axis = 0; axis < 2; axis++) {
            Vector3f across = new Vector3f(axes[1 - axis]).mul(thin);
            for (int sign = -1; sign <= 1; sign += 2) {
                Vector3f normal = new Vector3f(axes[axis]).mul(sign);
                Vector3f edge = new Vector3f(normal).mul(thin);
                if (new Vector3f(tip).cross(across).dot(normal) < 0.0F) across.negate();
                vertex(pose, buffer, back, edge.x - across.x, edge.y - across.y, edge.z - across.z, -1, u, v, light, normal);
                vertex(pose, buffer, back, tip.x, tip.y, tip.z, -1, u, v + texel, light, normal);
                vertex(pose, buffer, back, tip.x, tip.y, tip.z, -1, u + texel, v + texel, light, normal);
                vertex(pose, buffer, back, edge.x + across.x, edge.y + across.y, edge.z + across.z, -1, u + texel, v, light, normal);
            }
        }
    }

    /** A bit of flesh or fat: two uneven lumps, turned its own way; it goes by shrinking (cutout has no transparency). */
    private static void bit(PoseStack.Pose pose, VertexConsumer buffer, Blood.Drop drop, Vec3 center, int light, float partialTick) {
        float half = drop.size / 2.0F * drop.alpha(partialTick);
        if (half <= 0.0F) return;
        int look = drop.look;
        float angle = (look & 63) / 63.0F * Mth.TWO_PI;
        Vector3f along = new Vector3f(Mth.cos(angle), 0.0F, Mth.sin(angle));
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f other = new Vector3f(along).cross(up);
        GoreMaterial material = switch (look % 4) {
            case 0 -> GoreMaterial.FAT;
            case 1 -> GoreMaterial.CLOT;
            default -> GoreMaterial.MUSCLE;
        };
        float long1 = half * (0.9F + (look >> 6 & 7) / 10.0F);
        float flat = half * (0.55F + (look >> 9 & 7) / 20.0F);
        // It lies on its own flat side.
        Vec3 low = center.add(0.0, flat - drop.size / 2.0F, 0.0);
        box(pose, buffer, low, along, up, other, long1, flat, half * 0.8F, material, look >> 4, light);
        box(pose, buffer, low.add(along.x * long1 * 0.6, flat * 0.7, along.z * long1 * 0.6), other, up, along, half * 0.7F, flat * 0.6F, half * 0.5F,
                look % 4 == 0 ? GoreMaterial.MUSCLE : material, look >> 8, light);
    }

    /** Some direction across {@code along}. */
    private static Vector3f sideOf(Vector3f along) {
        Vector3f side = Math.abs(along.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        return side.cross(along).normalize();
    }

    /** A box round {@code center}, half {@code la}, {@code lb}, {@code lc} long along its three axes, every face showing the same patch of texture. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vector3f a, Vector3f b, Vector3f c, float la, float lb, float lc,
                            GoreMaterial material, int pick, int light) {
        float u = (material.u() + Math.floorMod(pick, material.width() - 2)) / GoreMaterial.TEXTURE_SIZE;
        float v = (material.v() + Math.floorMod(pick >> 5, material.height() - 2)) / GoreMaterial.TEXTURE_SIZE;
        float texel = 2.0F / GoreMaterial.TEXTURE_SIZE;
        Vector3f[] axes = {a, b, c};
        // Each face's corners turn the same way seen from outside, whichever way round the axes are: 26.x lights by it.
        float hand = new Vector3f(a).cross(b).dot(c) < 0.0F ? 1.0F : -1.0F;
        float[] lengths = {la, lb, lc};
        for (int axis = 0; axis < 3; axis++) {
            Vector3f q = new Vector3f(axes[(axis + 2) % 3]).mul(lengths[(axis + 2) % 3]);
            for (int sign = -1; sign <= 1; sign += 2) {
                Vector3f normal = new Vector3f(axes[axis]).mul(sign);
                Vector3f p = new Vector3f(axes[(axis + 1) % 3]).mul(lengths[(axis + 1) % 3] * hand * sign);
                Vec3 middle = center.add(normal.x * lengths[axis], normal.y * lengths[axis], normal.z * lengths[axis]);
                vertex(pose, buffer, middle, -p.x - q.x, -p.y - q.y, -p.z - q.z, -1, u, v, light, normal);
                vertex(pose, buffer, middle, -p.x + q.x, -p.y + q.y, -p.z + q.z, -1, u, v + texel, light, normal);
                vertex(pose, buffer, middle, p.x + q.x, p.y + q.y, p.z + q.z, -1, u + texel, v + texel, light, normal);
                vertex(pose, buffer, middle, p.x - q.x, p.y - q.y, p.z - q.z, -1, u + texel, v, light, normal);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float dx, float dy, float dz, int color, float u,
                               float v, int light, Vector3f normal) {
        Matrix4f matrix = pose.pose();
        Vector3f position = matrix.transformPosition((float) (center.x + dx), (float) (center.y + dy), (float) (center.z + dz), new Vector3f());
        Vector3f n = Vertices.normal(pose, normal, new Vector3f());
        Vertices.put(buffer, position.x, position.y, position.z, color, u, v, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
