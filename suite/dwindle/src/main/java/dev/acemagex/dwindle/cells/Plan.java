package dev.acemagex.dwindle.cells;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Tiny blocks as they are laid out, before they are put into the world. */
final class Plan {

    private final Set<Direction> ends;
    private final Map<Integer, BlockState> all = new HashMap<>();

    /**
     * @param ends the sides beyond which there is nothing; beyond the others a line of fence goes on
     */
    Plan(final Set<Direction> ends) {
        this.ends = ends;
    }

    /** What lies beyond the edge is left out. */
    void put(final int x, final int y, final int z, final BlockState state) {
        put(Spot.whole(x, y, z), state);
    }

    void put(final int x, final int y, final int z, final Block block) {
        put(x, y, z, block.defaultBlockState());
    }

    /** A small piece, by halves of tiny blocks. */
    void small(final int x, final int y, final int z, final BlockState state) {
        put(Spot.small(x, y, z), state);
    }

    private void put(final int spot, final BlockState state) {
        if (spot != Spot.NONE) all.put(spot, state);
    }

    void fill(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1, final Block block) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) put(x, y, z, block);
    }

    BlockState get(final int x, final int y, final int z) {
        return all.getOrDefault(Spot.whole(x, y, z), Blocks.AIR.defaultBlockState());
    }

    /** Joins fences and panes to what stands beside them, and is done. */
    TinyCells done() {
        for (int y = 0; y < TinyCells.SIDE; y++) {
            for (int z = 0; z < TinyCells.SIDE; z++) {
                for (int x = 0; x < TinyCells.SIDE; x++) {
                    BlockState s = get(x, y, z);
                    if (!(s.getBlock() instanceof FenceBlock || s.getBlock() instanceof IronBarsBlock)) continue;
                    for (final Direction d : Direction.Plane.HORIZONTAL) {
                        final boolean beyond = Spot.whole(x + d.getStepX(), y, z + d.getStepZ()) == Spot.NONE;
                        final BlockState next = beyond && !ends.contains(d) ? get(x - d.getStepX(), y, z - d.getStepZ()) : get(x + d.getStepX(), y, z + d.getStepZ());
                        final boolean joins = next.getBlock().getClass() == s.getBlock().getClass() || next.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, d.getOpposite())
                                || s.getBlock() instanceof FenceBlock && next.getBlock() instanceof FenceGateBlock && next.getValue(FenceGateBlock.FACING).getAxis() != d.getAxis();
                        s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), joins);
                    }
                    put(x, y, z, s);
                }
            }
        }
        return TinyCells.of(all);
    }
}
