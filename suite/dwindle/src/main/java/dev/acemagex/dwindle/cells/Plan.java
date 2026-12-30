package dev.acemagex.dwindle.cells;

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

    private final int side;
    private final Set<Direction> ends;
    private final BlockState[] all;

    /**
     * @param ends the sides beyond which there is nothing; beyond the others a line of fence goes on
     */
    Plan(final int side, final Set<Direction> ends) {
        this.side = side;
        this.ends = ends;
        all = new BlockState[side * side * side];
    }

    int side() {
        return side;
    }

    /** What lies beyond the edge is left out. */
    void put(final int x, final int y, final int z, final BlockState state) {
        if (within(x) && within(y) && within(z)) all[(y * side + z) * side + x] = state;
    }

    void put(final int x, final int y, final int z, final Block block) {
        put(x, y, z, block.defaultBlockState());
    }

    void fill(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1, final Block block) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) put(x, y, z, block);
    }

    BlockState get(final int x, final int y, final int z) {
        final BlockState s = within(x) && within(y) && within(z) ? all[(y * side + z) * side + x] : null;
        return s == null ? Blocks.AIR.defaultBlockState() : s;
    }

    private boolean within(final int n) {
        return n >= 0 && n < side;
    }

    /** Joins fences and panes to what stands beside them, and is done. */
    TinyCells done() {
        for (int y = 0; y < side; y++) {
            for (int z = 0; z < side; z++) {
                for (int x = 0; x < side; x++) {
                    BlockState s = get(x, y, z);
                    if (!(s.getBlock() instanceof FenceBlock || s.getBlock() instanceof IronBarsBlock)) continue;
                    for (final Direction d : Direction.Plane.HORIZONTAL) {
                        final boolean beyond = !within(x + d.getStepX()) || !within(z + d.getStepZ());
                        final BlockState next = beyond && !ends.contains(d) ? get(x - d.getStepX(), y, z - d.getStepZ()) : get(x + d.getStepX(), y, z + d.getStepZ());
                        final boolean joins = next.getBlock().getClass() == s.getBlock().getClass() || next.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, d.getOpposite())
                                || s.getBlock() instanceof FenceBlock && next.getBlock() instanceof FenceGateBlock && next.getValue(FenceGateBlock.FACING).getAxis() != d.getAxis();
                        s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), joins);
                    }
                    put(x, y, z, s);
                }
            }
        }
        return TinyCells.of(side, all);
    }
}
