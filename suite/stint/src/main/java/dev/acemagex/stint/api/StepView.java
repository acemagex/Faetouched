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

    /**
     * The ticks from a step's opening to its deadline; empty for one with no deadline. The press of a trace's one stroke sets a new
     * deadline (0.16.0), so there it holds the wait before the press too: {@link #stroke()} tells when that was.
     */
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

    /**
     * What of a {@code stint:trace}'s paths is traced, as it was when the record was handed out, for a mod that keeps it on a piece of
     * its own (Stint 0.30.0); {@link Traced#NONE} before the step has begun, and empty for every other step.
     */
    default Optional<Traced> traced() {
        return Optional.empty();
    }

    /** What its step type tells of its state ({@link StepType#numbers}, Stint 0.23.0), as it was when the record was handed out; before it has begun, its type's first state's. */
    default java.util.Map<String, Double> numbers() {
        return java.util.Map.of();
    }
}
