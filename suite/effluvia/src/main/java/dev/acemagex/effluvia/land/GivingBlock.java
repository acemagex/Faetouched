package dev.acemagex.effluvia.land;

import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.gear.Gear;
import dev.acemagex.effluvia.world.GasService;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that gives off gas at the game's random ticks, and in time turns into another. Which gas, how much and into what is
 * said by its file in {@code effluvia/emission/}; without one it does nothing. Random ticks come only near a player, so what
 * nobody is near keeps as it is.
 */
public final class GivingBlock extends Block {

    private static final List<Direction> RISING = List.of(Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN);
    private static final List<Direction> SINKING = List.of(Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP);

    public GivingBlock(final BlockBehaviour.Properties properties) {
        super(properties.randomTicks());
    }

    @Override
    protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
        // The gear before the level: that takes up a new data load.
        final Gear.Giving giving = GasService.INSTANCE.gear().giving().get(this);
        if (giving == null) {
            return;
        }
        if (random.nextDouble() < giving.chance()) {
            give(level, pos, giving);
        }
        if (giving.turnsInto() != null && random.nextDouble() < giving.turnChance()) {
            level.setBlockAndUpdate(pos, giving.turnsInto().withPropertiesOf(state));
        }
    }

    /**
     * Puts the gas into the cells against the block, the one it moves towards first. A cell is asked before gas is put at it: gas
     * put at a wall would come out behind it. What finds no room is lost.
     */
    private static void give(final ServerLevel level, final BlockPos pos, final Gear.Giving giving) {
        final GasLevel gas = GasService.INSTANCE.of(level);
        int left = giving.layers();
        for (final Direction side : giving.rising() ? RISING : SINKING) {
            final int x = pos.getX() + side.getStepX();
            final int y = pos.getY() + side.getStepY();
            final int z = pos.getZ() + side.getStepZ();
            final int cell = gas.cellAt(x, y, z);
            if (left > 0 && (cell == CellAccess.AIR || cell >= 0 && CellAccess.gasOf(cell) == giving.gas())) {
                left = gas.add(x, y, z, giving.gas(), left, level.getGameTime());
            }
        }
    }
}
