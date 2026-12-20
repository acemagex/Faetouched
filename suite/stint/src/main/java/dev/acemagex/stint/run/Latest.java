package dev.acemagex.stint.run;

import java.util.Optional;

/**
 * The views a live session sends, kept to a rate (Stint 0.9.0): only the latest counts, it waits until the gap since the
 * last one sent has passed, and the last one is always sent, unless the stint ends first. Pure: the clock is handed in.
 */
final class Latest<V> {

    private V latest;
    private boolean waiting;
    private boolean sent;
    private long sentAt;

    /** The ticks between two sends at most {@code perSecond} a second, rounded up: never more sends than asked. */
    static int gap(final int perSecond) {
        return Math.ceilDiv(20, Math.max(1, perSecond));
    }

    void put(final V view) {
        latest = view;
        waiting = true;
    }

    /** The view to send at {@code now}, once; empty when none waits or the gap has not passed. */
    Optional<V> due(final long now, final int gap) {
        if (!waiting || sent && now - sentAt < gap) return Optional.empty();
        waiting = false;
        sent = true;
        sentAt = now;
        return Optional.of(latest);
    }

    /** The latest view put, sent or waiting, for a player who starts watching. */
    Optional<V> latest() {
        return Optional.ofNullable(latest);
    }
}
