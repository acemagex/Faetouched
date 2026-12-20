package dev.acemagex.qualia.api;

import java.util.Objects;

/**
 * One of a quale's bands: the stored values from {@code from} to {@code to}, both included, drawn in {@code band}'s
 * colour.
 */
public record BandRange(int from, int to, Band band) {

    public BandRange {
        Objects.requireNonNull(band, "band");
        if (from > to) throw new IllegalArgumentException("a band runs from a lower value to a higher one, not " + from + " to " + to);
    }

    /** Whether a stored value lies in this range. */
    public boolean contains(final int stored) {
        return stored >= from && stored <= to;
    }

    /** Whether two ranges share a value. */
    public boolean overlaps(final BandRange other) {
        return from <= other.to && other.from <= to;
    }
}
