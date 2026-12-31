package dev.acemagex.wicket.doorway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** The stones about {@link Doorway#CASTLE}, set by the castle's server. A placeholder: the castle is the author's to design. */
public final class Frame {

    private Frame() {
    }

    /** After the room's walls stand. */
    public static void build(final ServerLevel l) {
        final int floor = (int) Doorway.CASTLE.sill().y;
        final int top = floor + (int) Doorway.CASTLE.high();
        fill(l, -2, floor - 1, -2, 3, top + 1, -2, Blocks.STONE_BRICKS.defaultBlockState());
        fill(l, -2, floor, -1, 2, top, -1, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        fill(l, -1, floor, -1, 1, top - 1, -1, Blocks.AIR.defaultBlockState());
        fill(l, -1, floor - 1, -1, 1, floor - 1, -1, Blocks.DEEPSLATE_TILES.defaultBlockState());
        fill(l, -1, floor, -2, 1, top - 1, -2, Blocks.BLACK_CONCRETE.defaultBlockState());
        // the two upper corners make an arch of it
        final BlockState corner = Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
        l.setBlock(new BlockPos(-1, top - 1, -1), corner.setValue(StairBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
        l.setBlock(new BlockPos(1, top - 1, -1), corner.setValue(StairBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
    }

    private static void fill(final ServerLevel l, final int x, final int y, final int z, final int u, final int v, final int w, final BlockState b) {
        for (final BlockPos p : BlockPos.betweenClosed(x, y, z, u, v, w)) l.setBlock(p, b, Block.UPDATE_CLIENTS);
    }
}
