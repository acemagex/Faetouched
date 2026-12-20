package dev.acemagex.stint.api;

import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A live mechanic's context: a step context over its settings and checkpoint, with live changes. Only Stint implements
 * it. Valid only during the call it is given to.
 */
public interface LiveContext<M, C, L> extends StepContext<M, C> {

    /** The checkpoint held in memory: the same instance on every call while the zone stays loaded (Stint 0.9.0). */
    @Override
    C state();

    /** Replaces the instance held in memory. Unlike a step's own state, nothing is encoded here: Stint writes it at its own moments, or on {@link #checkpoint()} (Stint 0.9.0). */
    @Override
    void state(C next);

    /**
     * Sends a view to every player watching the zone, holder or not. A view is the whole picture, never a difference:
     * only the latest counts, and at most the step's {@code changes_per_second} go out (the last one always does, unless the stint ends first). Read
     * when it is handed in; one past 4 KiB is not sent (logged), and one sent as the stint ends is dropped.
     */
    void send(L change);

    /** Writes the checkpoint into the record now (otherwise at Stint's own moments). A value its codec refuses is logged, and the last good checkpoint kept. */
    void checkpoint();

    /**
     * Sets a block of the held zone and expects it (Stint 0.9.0: with no neighbour or shape updates, so a mechanic's own
     * change never makes a plant beside it pop and the plot count as disturbed). Outside the watched box, after the stint
     * ended, or with any part of the zone not loaded it is refused and logged, and nothing is expected.
     */
    @Override
    void place(BlockPos pos, BlockState state);

    // ---- Stint 0.9.0 ---------------------------------------------------------------------------------------------

    /** The session's length from now, in ticks (at least 1), replacing the one the data gave: in {@link LiveMechanic#begun} only, once; elsewhere refused and logged. */
    void setLength(long ticks);

    /** The begin arguments, in {@link LiveMechanic#begun} only (empty elsewhere, when none were given, or of another type). */
    <T> Optional<T> args(Class<T> type);

    /** How many may hold this session at once (the mechanic's {@code party(settings)}). */
    Party party();

    /** True while the whole zone is loaded and watched. */
    boolean loaded();

    /** The game time this session last ticked since its zone loaded, or empty; inside a tick, the one before it. */
    OptionalLong lastTick();
}
