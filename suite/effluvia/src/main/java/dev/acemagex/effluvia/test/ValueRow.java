package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.LiveRows.AT;
import static dev.acemagex.effluvia.test.LiveRows.box;
import static dev.acemagex.effluvia.test.LiveRows.layers;
import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.test.LiveRows.Scene;
import dev.acemagex.heddle.api.HeddleApi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A value goes into gas, mixes, comes out into a tank and mixes there. */
final class ValueRow {

    private ValueRow() {
    }

    /**
     * Three layers at 90 and a plain one are 67.5, which shows as 67. In the tank, a layer at 51 brings that to 64.2; had the
     * tank forgotten the half, to 63.8.
     */
    static Scene values() {
        final BlockPos at = AT.east();
        return new Scene("values", "gas put in through Heddle brings its value, mixes, and takes it into a tank, which mixes and is saved with what it cannot show")
                .then(1, level -> {
                    box(level, AT);
                    put(level, 250, 40);
                    require(TestValues.shows(read(level), 40), "gas of 40 percent reads as " + read(level));
                    level.setBlock(AT, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(AT, TestClouds.RISING.get().defaultBlockState(), Block.UPDATE_ALL);
                    require(TestValues.shows(read(level), 0), "a cloud placed where other gas was taken away reads as " + read(level));
                    put(level, 375, 90);
                    require(TestValues.shows(read(level), 67), "3 layers of 90 percent and a plain one read as " + read(level));
                    level.setBlock(at, TestClouds.COLLECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
                })
                .then(60, level -> {
                    require(layers(level, AT, TestClouds.RISING.get()) == 0, "the collector left gas behind");
                    require(tank(level, at).getFluidInTank(0).getAmount() == 500, "the tank holds " + tank(level, at).getFluidInTank(0));
                    require(TestValues.shows(tank(level, at).getFluidInTank(0), 67), "the tank shows " + tank(level, at).getFluidInTank(0));
                    final CompoundTag tag = level.getBlockEntity(at).saveWithFullMetadata(level.registryAccess());
                    level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), tag, level.registryAccess()));
                    final FluidStack more = TestValues.gas(Fluids.WATER, 125, 51);
                    require(tank(level, at).fill(more, IFluidHandler.FluidAction.SIMULATE) == 125, "the tank refuses gas of another value");
                    require(tank(level, at).fill(more, IFluidHandler.FluidAction.EXECUTE) == 125, "the tank refuses gas of another value it said it would take");
                    require(tank(level, at).getFluidInTank(0).getAmount() == 625, "the tank holds " + tank(level, at).getFluidInTank(0));
                    require(TestValues.shows(tank(level, at).getFluidInTank(0), 64), "mixed, the tank shows " + tank(level, at).getFluidInTank(0));
                });
    }

    private static void put(final ServerLevel level, final int mb, final int percent) {
        final int stored = HeddleApi.medium().emit(level, AT, TestValues.gas(Fluids.WATER, mb, percent), IFluidHandler.FluidAction.EXECUTE).accepted();
        require(stored == mb, "of " + mb + " mB " + stored + " went in");
    }

    private static FluidStack read(final ServerLevel level) {
        return HeddleApi.medium().read(level, AT).contents().getFirst();
    }

    private static IFluidHandler tank(final ServerLevel level, final BlockPos at) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
    }
}
