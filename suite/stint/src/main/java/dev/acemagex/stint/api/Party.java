package dev.acemagex.stint.api;

/** How many players may hold a live session at once. Build with {@link #upTo}. */
public record Party(int max) {

    public static final Party ONE = new Party(1);

    public Party {
        if (max < 1 || max > 64) throw new IllegalArgumentException("a party is 1 to 64 players, not " + max);
    }

    public static Party upTo(final int n) {
        return new Party(n);
    }
}
