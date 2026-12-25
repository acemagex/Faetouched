package dev.acemagex.stint.api;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * The one stroke of a {@code stint:trace} with a {@code "stroke"} (Stint 0.16.0).
 *
 * @param began when the server heard the button go down, in the world's game time; empty until it does
 * @param end   how it ended; empty until it has
 */
public record StrokeView(OptionalLong began, Optional<StrokeEnd> end) {

    public StrokeView {
        Objects.requireNonNull(began, "began");
        Objects.requireNonNull(end, "end");
    }
}
