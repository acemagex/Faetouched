package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.cloud.Wakes;
import dev.acemagex.effluvia.engine.CellAccess;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/** The cells of one level, held as cloud blocks. Server thread only. */
public final class WorldCells implements CellAccess {

    /** A cloud that appears or goes: tell the neighbours and the clients. */
    private static final int APPEARS = Block.UPDATE_ALL;
    /** Only the layers change: tell the clients, leave the neighbours alone. */
    private static final int LAYERS_ONLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ServerLevel level;
    private final List<CloudBlock> clouds;
    private final Predicate<BlockState> permeable;
    private final IntFunction<BlockState> settled;
    private final Reference2IntOpenHashMap<Block> indexOf = new Reference2IntOpenHashMap<>();
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

    /**
     * @param clouds    each gas's cloud block, in the order of the gases' indexes
     * @param permeable the blocks gas passes through
     * @param settled   the block a gas that settles becomes, by the gas's index
     */
    public WorldCells(final ServerLevel level, final List<CloudBlock> clouds, final Predicate<BlockState> permeable,
                      final IntFunction<BlockState> settled) {
        this.level = level;
        this.clouds = List.copyOf(clouds);
        this.permeable = permeable;
        this.settled = settled;
        indexOf.defaultReturnValue(-1);
        for (int i = 0; i < this.clouds.size(); i++) {
            indexOf.put(this.clouds.get(i), i);
        }
    }

    @Override
    public int read(final int x, final int y, final int z) {
        at.set(x, y, z);
        if (level.isOutsideBuildHeight(at) || !level.shouldTickBlocksAt(at)) {
            return BLOCKED;
        }
        final BlockState state = level.getBlockState(at);
        if (state.isAir()) {
            return AIR;
        }
        final int gas = indexOf.getInt(state.getBlock());
        if (gas >= 0) {
            return CellAccess.gas(gas, state.getValue(CloudBlock.LAYERS));
        }
        return permeable.test(state) ? PERMEABLE : BLOCKED;
    }

    @Override
    public boolean write(final int x, final int y, final int z, final int cell, final int had) {
        final BlockState state = cell == AIR ? Blocks.AIR.defaultBlockState()
                : clouds.get(CellAccess.gasOf(cell)).defaultBlockState().setValue(CloudBlock.LAYERS, CellAccess.layersOf(cell));
        final boolean sameGas = cell >= 0 && had >= 0 && CellAccess.gasOf(cell) == CellAccess.gasOf(had);
        final BlockPos pos = new BlockPos(x, y, z);
        return Wakes.quietly(() -> level.setBlock(pos, state, sameGas ? LAYERS_ONLY : APPEARS));
    }

    @Override
    public boolean settle(final int x, final int y, final int z, final int gas) {
        final BlockPos pos = new BlockPos(x, y, z);
        if (!Wakes.quietly(() -> level.setBlock(pos, settled.apply(gas), APPEARS))) {
            return false;
        }
        level.gameEvent(null, GameEvent.FLUID_PLACE, pos);
        return true;
    }
}
