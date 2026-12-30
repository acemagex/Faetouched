package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.OptionalDouble;

/**
 * One beat's result, kept by the server ({@link TimedInputHandler#results}): a hit the server accepted, a press the
 * client judged outside the window, or no press at all. {@code offsetTicks}: how far from the beat the press fell
 * (negative: early); empty when not played. The cases of {@link Kind} are frozen.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/timed-input.md).
 */
public record BeatResult(long beat, Kind kind, OptionalDouble offsetTicks) {

    public enum Kind { HIT, MISTIMED, NOT_PLAYED }

    public BeatResult {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(offsetTicks, "offsetTicks");
    }
}
