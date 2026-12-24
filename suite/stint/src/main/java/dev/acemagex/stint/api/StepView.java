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

    /** What its step type tells of its state ({@link StepType#numbers}, Stint 0.17.0), as it was when the record was handed out; before it has begun, its type's first state's. */
    default java.util.Map<String, Double> numbers() {
        return java.util.Map.of();
    }
}
