package dev.acemagex.qualia.api;

import java.util.Locale;
import java.util.Optional;

/** Where a value falls in its quale's bands, as a quale file's {@code bands} writes them: drawn red, yellow or green. */
public enum Band {
    BAD,
    MIDDLE,
    GOOD;

    /** The name data writes: {@code bad}, {@code middle}, {@code good}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The band data names, or empty. */
    public static Optional<Band> byId(final String id) {
        for (final Band b : values()) {
            if (b.id().equals(id)) return Optional.of(b);
        }
        return Optional.empty();
    }
}
