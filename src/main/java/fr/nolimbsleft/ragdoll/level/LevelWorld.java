package fr.nolimbsleft.ragdoll.level;

import fr.nolimbsleft.ragdoll.RagdollWorld;
import fr.nolimbsleft.ragdoll.Solid;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** The blocks and fluids of a {@link Level}, on either side, as a ragdoll knows them. The one class of the ragdolls that knows the game. */
public record LevelWorld(Level level) implements RagdollWorld {

    @Override
    public boolean collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<Solid> into) {
        int x0 = Mth.floor(minX);
        int x1 = Mth.floor(maxX);
        int z0 = Mth.floor(minZ);
        int z1 = Mth.floor(maxZ);
        for (int x = x0 >> 4; x <= x1 >> 4; x++) {
            for (int z = z0 >> 4; z <= z1 >> 4; z++) if (!level.getChunkSource().hasChunk(x, z)) return false;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // From one lower: a fence or a wall reaches above its own block.
        for (int y = Mth.floor(minY) - 1; y <= Mth.floor(maxY); y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) continue;
                    VoxelShape shape = state.getCollisionShape(level, pos);
                    if (shape.isEmpty()) continue;
                    double friction = friction(state);
                    if (shape == Shapes.block()) {
                        add(x, y, z, x + 1.0, y + 1.0, z + 1.0, friction, minX, minY, minZ, maxX, maxY, maxZ, into);
                        continue;
                    }
                    for (AABB box : shape.toAabbs()) {
                        add(x + box.minX, y + box.minY, z + box.minZ, x + box.maxX, y + box.maxY, z + box.maxZ, friction, minX, minY, minZ, maxX, maxY, maxZ, into);
                    }
                }
            }
        }
        return true;
    }

    private static void add(double x0, double y0, double z0, double x1, double y1, double z1, double friction,
                            double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<Solid> into) {
        if (x1 < minX || x0 > maxX || y1 < minY || y0 > maxY || z1 < minZ || z0 > maxZ) return;
        into.add(new Solid(x0, y0, z0, x1, y1, z1, friction));
    }

    /** The game says how much of its speed something keeps on a block (0.6, ice 0.98): the more, the less it holds. Limp bodies slide well: they unfold. */
    private static double friction(BlockState state) {
        return Mth.clamp((1.0 - state.getBlock().getFriction()) * 0.9, 0.03, 0.6);
    }

    @Override
    public double fluidTop(double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        FluidState fluid = level.getFluidState(pos);
        if (fluid.isEmpty()) return Double.NaN;
        double top = pos.getY() + fluid.getHeight(level, pos);
        // Filled to the brim, there may be more above.
        for (int up = 1; up <= 2 && !level.getFluidState(pos.above(up)).isEmpty(); up++) {
            top = pos.getY() + up + level.getFluidState(pos.above(up)).getHeight(level, pos.above(up));
        }
        return y < top ? top : Double.NaN;
    }
}
