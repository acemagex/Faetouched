package dev.acemagex.heddle.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * What answers the medium interface: the gas engine. One engine answers at a time: a Java engine registered in
 * {@link RegisterHeddleEvent#mediumEngine} (Effluvia, after its port), else a script engine (the pack's KubeJS gas
 * engine, until then), else none.
 *
 * <p>Heddle calls these only on the server thread. It hands {@link #emit} a copy of the emitter's stack, never empty.
 * Whatever an engine throws or replies out of bounds is caught by Heddle and logged: the caller gets
 * {@link Emission#NONE}, {@link MediumReading#EMPTY} or {@code false}.
 *
 * <p>Implemented by mods: it may only gain {@code default} methods.
 */
public interface MediumEngine {

    /**
     * Takes up to the stack's amount at the cell. With {@link IFluidHandler.FluidAction#SIMULATE} it changes
     * nothing and says what it would take.
     *
     * @return how much was taken, at most the stack's amount, and how much of that was lost
     */
    Emission emit(ServerLevel level, BlockPos cell, FluidStack stack, IFluidHandler.FluidAction action);

    /** What is at the cell, and whether its data was stored. */
    MediumReading read(ServerLevel level, BlockPos cell);

    /**
     * Whether the medium at this cell is being stepped now, so a process coupled to it should run live rather than
     * settle when loaded.
     */
    boolean simulating(ServerLevel level, BlockPos cell);
}
