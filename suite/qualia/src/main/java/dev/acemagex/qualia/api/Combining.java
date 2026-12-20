package dev.acemagex.qualia.api;

import java.util.Objects;

/**
 * A quale's combine, as its file writes it: the rule's name ({@code weighted}, {@code lowest}, {@code highest},
 * {@code union}, {@code shared}, or a name a mod's shape accepts) and its minimum share, a whole percent from 1 to 50,
 * or 0 for none. A side whose amount is under the share of the total does not count (each rule says how).
 *
 * <p>A record, so a later setting is a new field rather than a new signature on every shape.
 */
public record Combining(String rule, int minShare) {

    /** The largest share: above half, "a side under the share" could be every side. */
    public static final int MAX_SHARE = 50;

    public Combining {
        Objects.requireNonNull(rule, "rule");
        if (minShare != 0 && (minShare < 1 || minShare > MAX_SHARE)) throw new IllegalArgumentException("a minimum share is a whole percent from 1 to " + MAX_SHARE + ", or 0 for none, not " + minShare);
    }

    /** A rule with no minimum share. */
    public static Combining of(final String rule) {
        return new Combining(rule, 0);
    }

    public boolean hasShare() {
        return minShare > 0;
    }
}
