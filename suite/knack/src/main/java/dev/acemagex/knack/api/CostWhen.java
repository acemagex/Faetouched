package dev.acemagex.knack.api;

import java.util.Locale;
import java.util.Optional;

/** When a knack's cost is taken: written in data as {@code "activation"}, {@code "block"}. Not
 *  frozen. Since 0.1.0; {@code "strike"} went with the timed strike in 0.4.0. */
public enum CostWhen {
    ACTIVATION, BLOCK;

    /** The word a file writes. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The constant a file's word names. */
    public static Optional<CostWhen> byId(final String id) {
        for (final CostWhen w : values()) if (w.id().equals(id)) return Optional.of(w);
        return Optional.empty();
    }
}
