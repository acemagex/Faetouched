package dev.acemagex.anneal.station;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.api.StrokeView;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** When a smith is in the middle of a line that takes one stroke: the attack key ends no visit then, and {@link Visit#guard} asks the same. */
class VisitTest {

    /** A step of a visit; {@code stroke} is empty for one that takes any number of them, or none. */
    private record Step(Optional<StrokeView> stroke) implements StepView {
        @Override public String id() { return "step"; }
        @Override public ResourceLocation type() { return ResourceLocation.fromNamespaceAndPath("stint", "trace"); }
        @Override public boolean optional() { return true; }
        @Override public OptionalLong length() { return OptionalLong.empty(); }
        @Override public StepState state() { return StepState.PENDING; }
        @Override public OptionalLong deadline() { return OptionalLong.empty(); }
        @Override public Optional<StepReason> reason() { return Optional.empty(); }
        @Override public OptionalDouble score() { return OptionalDouble.empty(); }
    }

    private static final StepView PLAIN = new Step(Optional.empty());

    private static StepView stroke(final OptionalLong began, final Optional<StrokeEnd> end) {
        return new Step(Optional.of(new StrokeView(began, end)));
    }

    @Test
    void onlyAStrokeBegunAndNotOverIsBeingDrawn() {
        assertTrue(Visit.drawing(List.of(PLAIN, stroke(OptionalLong.of(7), Optional.empty()))), "begun");
        assertFalse(Visit.drawing(List.of()), "no steps");
        assertFalse(Visit.drawing(List.of(PLAIN)), "a step with no stroke of its own");
        assertFalse(Visit.drawing(List.of(stroke(OptionalLong.empty(), Optional.empty()), PLAIN)), "waiting for the press");
        for (final StrokeEnd end : StrokeEnd.values()) assertFalse(Visit.drawing(List.of(stroke(OptionalLong.of(7), Optional.of(end)))), end + ": over");
    }
}
