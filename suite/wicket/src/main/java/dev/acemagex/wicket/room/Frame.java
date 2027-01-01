package dev.acemagex.wicket.room;

import dev.acemagex.wicket.doorway.Doorway;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * The castle's door, block by block: the stones round its opening, the wall behind it, and the air that belongs into it. Whoever
 * builds on the castle can change all but this.
 *
 * @param blocks what belongs where
 */
public record Frame(Map<BlockPos, BlockState> blocks) {

    private static final BoundingBox PLACE = place(Doorway.CASTLE.box());

    /** One more block to each side of the opening, over it, under it and behind it. Before it is the hall. */
    private static BoundingBox place(final AABB opening) {
        final AABB in = opening.deflate(1e-3);
        final BlockPos least = BlockPos.containing(in.getMinPosition()), most = BlockPos.containing(in.getMaxPosition());
        return new BoundingBox(least.getX() - 1, least.getY() - 1, least.getZ() - 1, most.getX() + 1, most.getY() + 1, most.getZ());
    }

    static Frame of(final BlockGetter land) {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        BlockPos.betweenClosedStream(PLACE).forEach(p -> blocks.put(p.immutable(), land.getBlockState(p)));
        return new Frame(Map.copyOf(blocks));
    }

    public boolean has(final BlockPos p) {
        return blocks.containsKey(p);
    }

    /** Whether nothing may stand there. */
    public boolean isOpen(final BlockPos p) {
        final BlockState b = blocks.get(p);
        return b != null && b.isAir();
    }

    /**
     * Puts back what has changed, whoever did it. No neighbour hears of it, and nothing drops. What isn't loaded is as it was when
     * it went.
     *
     * @return how many blocks were wrong
     */
    public int mend(final ServerLevel l) {
        int n = 0;
        for (final Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            if (!l.isLoaded(e.getKey()) || l.getBlockState(e.getKey()) == e.getValue()) continue;
            l.setBlock(e.getKey(), e.getValue(), Leaf.QUIETLY | Block.UPDATE_SUPPRESS_DROPS);
            n++;
        }
        return n;
    }
}
