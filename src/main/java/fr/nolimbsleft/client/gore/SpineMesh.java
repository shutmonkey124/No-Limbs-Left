package fr.nolimbsleft.client.gore;

import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.LimbTuning;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One vertebra of the spine a torn-off head pulls out, as quads ready to draw, in its own space: model
 * pixels, its middle at the origin, y along the spine towards the pelvis, z to the back. The body of the
 * vertebra, its spinous process pointing back, a transverse process either side (the stub of a rib on some), and below it the disc
 * that joins it to the next; the vertebrae grow wider down the spine. The first carries shreds of the
 * neck, some others lumps of flesh; the last ends in torn meat and the spinal cord hanging out. Each is
 * drawn turned as its link of the chain ({@link Spine}) by {@link HeadRenderer}. Built once per
 * vertebra, variant and gore setting, then cached.
 *
 * <p>Without gore, the same shapes in the colours of the player's chin (their skin), darker: no bone, no
 * red ({@link TornMesh.Layer#SKIN}); a skeleton's, dry bone; with gore, the gore texture ({@link TornMesh.Layer#GORE}).
 */
public final class SpineMesh {

    private record Key(int index, int seed, boolean gore, boolean dry, SkinMap chin) {}

    private static final Map<Key, List<TornMesh.Quad>> CACHE = new HashMap<>();
    private static final int MAX_CACHED = 256;
    private static final float PLAIN_SHADE = 0.62F;
    /** How thick a vertebra's end plates are (model pixels). */
    private static final float PLATE = 0.18F;
    /** The vertebrae that had ribs, how many keep a stub of one on each side, and how many a strip of muscle. */
    private static final int FIRST_RIB = 3;
    private static final int LAST_RIB = 9;
    private static final float RIB_STUBS = 0.4F;
    private static final float MUSCLE_STRIPS = 0.35F;

    private SpineMesh() {}

    /**
     * @param index the vertebra, from 0 under the skull to {@link LimbTuning#SPINE_VERTEBRAE} - 1
     * @param seed  the variant, the same on every client (from the player's UUID)
     * @param shape the body: without gore, the vertebrae are in its chin's texels, darker
     */
    public static List<TornMesh.Quad> of(int index, int seed, boolean gore, BodyShape shape) {
        if (CACHE.size() > MAX_CACHED) CACHE.clear();
        return CACHE.computeIfAbsent(new Key(index, seed, gore, shape.kind() == BodyKind.BONE, shape.head()), key -> new Builder(key).build());
    }

    /** Whether {@link #of} takes its texels from the gore texture: with gore, and for a skeleton's dry bones, or else from its body's. */
    static boolean isInGoreTexture(boolean gore, BodyShape shape) {
        return gore || shape.kind() == BodyKind.BONE;
    }

    private static final class Builder {

        private final int index;
        private final boolean gore;
        private final boolean dry;
        private final boolean last;
        private final RandomSource random;
        private final float size;
        private final SkinMap chin;
        private final List<TornMesh.Quad> quads = new ArrayList<>();

        Builder(Key key) {
            index = key.index();
            gore = key.gore();
            dry = key.dry();
            last = index == LimbTuning.SPINE_VERTEBRAE - 1;
            random = RandomSource.create(key.seed() * 131L + index);
            size = 0.85F + 0.3F * index / (LimbTuning.SPINE_VERTEBRAE - 1);
            chin = key.chin();
        }

        List<TornMesh.Quad> build() {
            float half = LimbTuning.SPINE_PITCH / 2.0F;
            float body = 0.36F;
            // The body, waisted between its two end plates.
            for (float end : new float[] {-1.0F, 1.0F}) {
                box(-0.8F * size, 0.8F * size, end < 0 ? -body : body - PLATE, end < 0 ? PLATE - body : body, -0.75F * size, 0.45F * size,
                        GoreMaterial.VERTEBRA, GoreMaterial.BONE, 1.0F);
            }
            box(-0.64F * size, 0.64F * size, PLATE / 2 - body, body - PLATE / 2, -0.6F * size, 0.42F * size, GoreMaterial.VERTEBRA, GoreMaterial.VERTEBRA, 0.78F);
            // The arch and its spinous process behind, slanting down to a thinner tip.
            float arch = 0.45F * size;
            box(-0.3F, 0.3F, -0.15F, body + 0.08F, arch, arch + 0.6F * size, GoreMaterial.BONE, GoreMaterial.BONE, 0.95F);
            box(-0.2F, 0.2F, 0.08F, body + 0.3F, arch + 0.5F * size, arch + 1.1F * size, GoreMaterial.BONE, GoreMaterial.BONE, 0.9F);
            for (float side : new float[] {-1.0F, 1.0F}) {
                float inner = 0.78F * size;
                float outer = inner + 0.62F * size;
                across(side, inner, inner + 0.36F * size, -0.2F, 0.2F, 0.0F, 0.55F * size, 0.92F);
                across(side, inner + 0.3F * size, outer, -0.12F, 0.16F, 0.12F * size, 0.62F * size, 0.88F);
                // In the chest, the stub of a rib that broke off, now and then.
                if (index >= FIRST_RIB && index <= LAST_RIB && random.nextFloat() < RIB_STUBS) {
                    across(side, outer - 0.1F, outer + 0.3F + 0.6F * random.nextFloat(), -0.08F, 0.24F, 0.2F * size, 0.5F * size, 1.0F);
                }
            }
            if (!last) {
                // The disc, filling the gap to the next vertebra (a little into it, so that a bend shows no gap).
                box(-0.7F * size, 0.7F * size, body, LimbTuning.SPINE_PITCH - body, -0.68F * size, 0.38F * size, GoreMaterial.DISC, GoreMaterial.DISC, 1.0F);
                // The cord, seen between two arches.
                box(-0.16F, 0.16F, 0.0F, LimbTuning.SPINE_PITCH - body, 0.4F * size, 0.4F * size + 0.3F, GoreMaterial.SINEW, GoreMaterial.SINEW, 0.75F);
            }
            if (!gore) return quads;
            if (index == 0) {
                // Shreds of the neck, still on the first vertebra.
                lump(-half, 0.9F);
                lump(-half + 0.2F, 0.7F);
            } else if (random.nextFloat() < 0.4F) {
                lump(random.nextFloat() * body * 2.0F - body, 0.45F + 0.35F * random.nextFloat());
            }
            // The muscles that ran along it, torn away in strips.
            for (float side : new float[] {-1.0F, 1.0F}) {
                if (last || random.nextFloat() > MUSCLE_STRIPS) continue;
                float at = side * (0.5F + 0.3F * random.nextFloat()) * size;
                box(at - 0.17F, at + 0.17F, -body, body + 0.25F + 0.45F * random.nextFloat(), 0.5F * size, 0.5F * size + 0.32F, GoreMaterial.MUSCLE,
                        GoreMaterial.MUSCLE_END, 0.95F);
            }
            if (last) tornEnd(body);
            return quads;
        }

        /** A lump of flesh stuck on a side of the vertebra at {@code y} along it. */
        private void lump(float y, float side) {
            float angle = random.nextFloat() * (float) Math.PI * 2.0F;
            float reach = 0.8F * size;
            float cx = (float) Math.cos(angle) * reach;
            float cz = (float) Math.sin(angle) * reach * 0.8F - 0.15F;
            GoreMaterial material = random.nextFloat() < 0.6F ? GoreMaterial.MUSCLE : random.nextBoolean() ? GoreMaterial.FAT : GoreMaterial.CLOT;
            box(cx - side / 2, cx + side / 2, y - side / 2, y + side / 2, cz - side / 2, cz + side / 2, material, material, 0.95F);
        }

        /** Below the last vertebra: torn meat, strands of sinew, and the spinal cord hanging out. */
        private void tornEnd(float body) {
            box(-0.65F * size, 0.65F * size, body, body + 0.55F, -0.6F * size, 0.35F * size, GoreMaterial.MUSCLE, GoreMaterial.MUSCLE_END, 0.9F);
            box(-0.2F, 0.2F, body, body + 1.6F, 0.45F, 0.85F, GoreMaterial.SINEW, GoreMaterial.CLOT, 0.85F);
            for (int s = 0; s < 2; s++) {
                float x = (random.nextFloat() - 0.5F) * size;
                float z = (random.nextFloat() - 0.6F) * size;
                box(x, x + 0.25F, body, body + 0.9F + random.nextFloat() * 0.9F, z, z + 0.25F, GoreMaterial.SINEW, GoreMaterial.CLOT, 0.75F);
            }
        }

        /** A piece of bone sticking out sideways, {@code from} to {@code to} off the middle on {@code side}. */
        private void across(float side, float from, float to, float ya, float yb, float za, float zb, float shade) {
            box(side < 0 ? -to : from, side < 0 ? -from : to, ya, yb, za, zb, GoreMaterial.BONE, GoreMaterial.BONE, shade);
        }

        /** A box, its sides of one material, its two ends (along the spine) of another. */
        private void box(float xa, float xb, float ya, float yb, float za, float zb, GoreMaterial sides, GoreMaterial ends, float shade) {
            for (Direction direction : Direction.values()) {
                float[][] corners = GoreFaces.corners(direction, xa, xb, ya, yb, za, zb);
                float tint = shade * (direction.getAxis() == Direction.Axis.Y ? 1.0F : 0.92F);
                if (gore) {
                    GoreFaces.goreUv(corners, direction, direction.getAxis() == Direction.Axis.Y ? ends : sides, random);
                    tint *= 0.9F + 0.1F * random.nextFloat();
                } else if (dry) {
                    GoreFaces.goreUv(corners, direction, sides == GoreMaterial.DISC || sides == GoreMaterial.SINEW ? GoreMaterial.MARROW_DRY : GoreMaterial.BONE_DRY, random);
                } else {
                    GoreFaces.skinUv(corners, chin, Direction.UP, Float.NaN);
                    tint *= PLAIN_SHADE;
                }
                quads.add(new TornMesh.Quad(corners, new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ()), GoreFaces.grey(tint)));
            }
        }
    }
}
