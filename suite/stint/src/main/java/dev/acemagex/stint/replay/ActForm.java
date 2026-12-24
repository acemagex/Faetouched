package dev.acemagex.stint.replay;

import com.mojang.serialization.DataResult;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;

/** How the acts of one step type are kept in a recording: every place in them written as {@link Frame} says, and read back at another piece. Internal. */
interface ActForm<A> {

    /** What to keep of an act; empty when a step with these settings, or this act, cannot be kept. */
    Optional<CompoundTag> save(Object settings, Object act, Frame here, Strokes strokes);

    /** The act again, at the piece that stands there. */
    DataResult<A> load(CompoundTag kept, Frame there, Strokes strokes);

    /** How much of an act its step refused, once it has heard it: the same act must come out the same. */
    int refused(Object act);
}
