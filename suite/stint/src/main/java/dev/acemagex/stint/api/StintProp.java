package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.PropLine;
import java.util.Objects;

/**
 * A prop in a record and the step that owns it (Stint 0.2.0). The line is Heddle's own {@link PropLine}: its stored
 * form is what the record keeps, so every client draws the same prop from the same record. Read by accessor, never by
 * a record pattern.
 *
 * @param step the ID of the step that set it
 * @param line the prop: its key (unique within the step; in 0.2.0 at most 24 characters), model, anchor, pose and move
 */
public record StintProp(String step, PropLine line) {

    /** The key Stint adds to a step's shown data, holding the props the step owns; a step type never writes a key beginning {@code stint:}. */
    public static final String SHOWN_KEY = "stint:props";

    public StintProp {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(line, "line");
    }
}
