package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.MediumEngine;
import dev.acemagex.heddle.api.MediumReading;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Effluvia's answer to Heddle's medium interface: other mods emit and read gas through it without naming Effluvia. Gas
 * goes in as whole layers, and what is short of one stays with the emitter. It keeps the values Qualia gave the stack, and no
 * other data.
 */
public final class GasMedium implements MediumEngine {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("effluvia", "gas");

    private final GasService service;

    private GasMedium(final GasService service) {
        this.service = service;
    }

    /**
     * Registers it only where a cloud block of Effluvia's exists. Heddle asks a Java engine instead of any script engine, so
     * beside a pack script that still runs its own clouds this one would refuse every gas.
     */
    public static void register(final RegisterHeddleEvent e) {
        if (BuiltInRegistries.BLOCK.stream().anyMatch(b -> b instanceof CloudBlock)) {
            e.mediumEngine(ID, new GasMedium(GasService.INSTANCE));
        }
    }

    @Override
    public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final IFluidHandler.FluidAction action) {
        // The fluids first: asking for them takes up a new data load, and that may number the gases anew.
        final int gas = service.fluids().indexOf(stack.getFluid());
        final int layers = stack.getAmount() / GasLevel.LAYER_MB;
        if (gas < 0 || layers == 0) {
            return Emission.NONE;
        }
        final GasLevel in = service.of(level);
        final int taken = action.simulate()
                ? Math.min(layers, in.roomAround(cell.getX(), cell.getY(), cell.getZ(), gas))
                : layers - in.add(cell.getX(), cell.getY(), cell.getZ(), gas, layers,
                        Gradings.current().fromStack(stack), level.getGameTime());
        return Emission.stored(taken * GasLevel.LAYER_MB);
    }

    @Override
    public MediumReading read(final ServerLevel level, final BlockPos cell) {
        final List<Fluid> fluids = service.fluids();
        final int code = service.of(level).cellAt(cell.getX(), cell.getY(), cell.getZ());
        if (code < 0) {
            return MediumReading.EMPTY;
        }
        final int mb = CellAccess.layersOf(code) * GasLevel.LAYER_MB;
        final FluidStack gas = new FluidStack(fluids.get(CellAccess.gasOf(code)), mb);
        Gradings.current().intoTank(service.of(level).gradeAt(cell.getX(), cell.getY(), cell.getZ()), gas);
        return new MediumReading(List.of(gas), false);
    }

    @Override
    public boolean simulating(final ServerLevel level, final BlockPos cell) {
        return !service.fluids().isEmpty() && ReadyBlocks.ticks(level, ChunkPos.asLong(cell));
    }
}
