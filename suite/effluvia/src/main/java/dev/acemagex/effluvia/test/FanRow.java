package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.LiveRows.AT;
import static dev.acemagex.effluvia.test.LiveRows.box;
import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.api.EffluviaApi;
import dev.acemagex.effluvia.api.GasCell;
import dev.acemagex.effluvia.test.LiveRows.Scene;
import dev.acemagex.heddle.api.HeddleApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** What another mod's fan, nozzle or vent calls, in a closed shaft of four cells in which gas would rise. */
final class FanRow {

    private static final String GAS = "effluvia_test:rising";
    private static final String OTHER = "effluvia_test:sinking";
    private static final BlockPos TOP = AT.above(3);
    /** Out of reach of every cell of the shaft. */
    private static final BlockPos COLLECTOR = AT.east(4);

    private FanRow() {
    }

    static Scene fan() {
        return new Scene("fan", "a cell says what it is, gas is moved into exactly one or into a collector, and stays while it is held")
                .then(0, level -> {
                    box(level, TOP);
                    asked(level);
                    EffluviaApi.add(level, AT, GAS, 5);
                    require(EffluviaApi.roomAt(level, AT, GAS) == 3 && EffluviaApi.roomAt(level, AT, OTHER) == 0, "beside 5 layers there is room for "
                            + EffluviaApi.roomAt(level, AT, GAS) + " of the same gas and " + EffluviaApi.roomAt(level, AT, OTHER) + " of another");
                    require(EffluviaApi.move(level, AT, AT.west(), 5) == 0, "gas was moved into glass");
                    require(EffluviaApi.move(level, AT, AT.above(2), 3) == 3, "3 of 5 layers were not moved");
                    cell(level, AT, GasCell.of(GAS, 2));
                    cell(level, AT.above(2), GasCell.of(GAS, 3));
                    EffluviaApi.hold(level, AT, 40);
                })
                .then(30, level -> {
                    cell(level, AT, GasCell.of(GAS, 2));
                    cell(level, TOP, GasCell.of(GAS, 3));
                })
                .then(50, level -> {
                    cell(level, TOP, GasCell.of(GAS, 5));
                    require(EffluviaApi.move(level, TOP, AT, 8) == 5, "5 layers were not moved back");
                    EffluviaApi.hold(level, AT, 100000);
                })
                .then(30, level -> {
                    cell(level, AT, GasCell.of(GAS, 5));
                    EffluviaApi.release(level, AT);
                })
                .then(40, level -> {
                    cell(level, TOP, GasCell.of(GAS, 5));
                    require(EffluviaApi.take(level, TOP, 5) == 5, "the shaft was not emptied");
                    collected(level);
                });
    }

    private static void asked(final ServerLevel level) {
        final BlockPos side = AT.west();
        cell(level, AT, GasCell.OPEN);
        cell(level, side, GasCell.BLOCKED);
        level.setBlock(side, Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_ALL);
        cell(level, side, GasCell.THROUGH);
        level.setBlock(side, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        cell(level, AT.offset(100000, 0, 0), GasCell.BLOCKED);
        require(EffluviaApi.rises(GAS) && !EffluviaApi.rises(OTHER), "the gases go the wrong way");
        require(GAS.equals(EffluviaApi.gasOf("minecraft:water")), "water stands for " + EffluviaApi.gasOf("minecraft:water"));
        for (final String none : new String[] {"minecraft:flowing_water", "effluvia_test:none", "Not an id"}) {
            require(EffluviaApi.gasOf(none) == null, none + " stands for " + EffluviaApi.gasOf(none));
        }
    }

    /** Gas of a value goes from cell to cell and into a collector that stands elsewhere, by its filter. */
    private static void collected(final ServerLevel level) {
        HeddleApi.medium().emit(level, AT, TestValues.gas(Fluids.WATER, 375, 80), IFluidHandler.FluidAction.EXECUTE);
        require(EffluviaApi.move(level, AT, AT.above(), 3) == 3, "3 layers with a value were not moved");
        final FluidStack moved = HeddleApi.medium().read(level, AT.above()).contents().getFirst();
        require(TestValues.shows(moved, 80), "moved gas of 80 percent reads as " + moved);
        level.setBlock(COLLECTOR, TestClouds.COLLECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        final IItemHandler filter = level.getCapability(Capabilities.ItemHandler.BLOCK, COLLECTOR, Direction.UP);
        filter.insertItem(0, GearRows.imprinted(Fluids.LAVA), false);
        require(EffluviaApi.move(level, AT.above(), COLLECTOR, 2) == 0, "a filter for another gas let it in");
        filter.extractItem(0, 1, false);
        filter.insertItem(0, GearRows.imprinted(Fluids.WATER), false);
        require(EffluviaApi.move(level, AT.above(), COLLECTOR, 2) == 2, "2 layers did not go into the collector");
        final FluidStack held = GearRows.held(level, COLLECTOR);
        require(held.getAmount() == 250 && TestValues.shows(held, 80), "the collector holds " + held);
        cell(level, AT.above(), GasCell.of(GAS, 1));
        level.setBlock(COLLECTOR, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        GearRows.discardDrops(level);
    }

    private static void cell(final ServerLevel level, final BlockPos pos, final GasCell expected) {
        final GasCell is = EffluviaApi.cellAt(level, pos);
        require(is.equals(expected), "at " + pos.subtract(AT).toShortString() + " from the bottom there is " + is + ", not " + expected);
    }
}
