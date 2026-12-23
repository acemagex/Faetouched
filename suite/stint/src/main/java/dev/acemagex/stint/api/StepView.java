package dev.acemagex.stint.api;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;

/** One step of a record, read only. Only Stint implements it. */
public interface StepView {

    String id();

    ResourceLocation type();

    boolean optional();

    /** A time-gated step's length in ticks; empty for an open step. */
    OptionalLong length();

    StepState state();

    OptionalDouble score();

    /** A time-gated step's deadline, in the world's game time, once it has opened. */
    OptionalLong deadline();

    /** Why it resolved; empty while pending. */
    Optional<StepReason> reason();

    /** The one stroke of a {@code stint:trace} that has a {@code "stroke"}; empty for every other step (Stint 0.16.0). */
    default Optional<StrokeView> stroke() {
        return Optional.empty();
    }
}
