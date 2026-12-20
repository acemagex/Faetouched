package dev.acemagex.heddle.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * A medium at a cell, with a reply: how a suite mod emits gas (or any fluid a gas engine takes) without naming the
 * engine, from {@link HeddleApi#medium()}. The stack carries its data components, so whatever qualities it has go with
 * it; Heddle never reads them.
 *
 * <ul>
 * <li>With no engine: {@code emit} accepts and vents all of it; {@code read} is {@link MediumReading#EMPTY};
 * {@code simulating} is {@code false}.</li>
 * <li>It never throws for an engine's fault: a failing engine gives {@link Emission#NONE} (the emitter keeps
 * everything), {@link MediumReading#EMPTY} and {@code false}, with one log line.</li>
 * <li>It is called on the server thread only: a call from another thread throws {@link IllegalStateException}
 * before any engine is asked.</li>
 * </ul>
 *
 * <p>Implemented by Heddle only: a mod calls it and never implements it (it may gain methods in any release).
 */
public interface Medium {

    /**
     * Offers a stack to the medium at a cell. An empty stack gets {@link Emission#NONE} without asking the engine.
     * The emitter removes {@code accepted} from its own store; the rest stays with it.
     */
    Emission emit(ServerLevel level, BlockPos cell, FluidStack stack, IFluidHandler.FluidAction action);

    /** What is at the cell, and whether its data was stored or is only the default. */
    MediumReading read(ServerLevel level, BlockPos cell);

    /** Whether anything simulates the medium here now: a coupled process runs live when true, settles on load when false. */
    boolean simulating(ServerLevel level, BlockPos cell);

    /** The ID of the engine that answers now, if any. */
    Optional<ResourceLocation> engine();
}
