package dev.acemagex.heddle.client;

/**
 * The tap that ends a calibration round (0.11.0, suite/heddle/docs/timing-readout.md). The round hears a tap in
 * {@code InputEvent.MouseButton.Pre} or {@code InputEvent.Key} and may end on it; the game posts the same press's
 * {@code InteractionKeyMappingTriggered} later, in the client tick, when no round is left to cancel it, so the tap would
 * mine, hit, or reach the picker. This mark remembers the ending tap's time and swallows every attack trigger within
 * {@link #WINDOW_NANOS} of it (the click's own, and the held key's repeats in those ticks); after the window the key
 * acts as always. Pure, so it is tested without the game. Client thread. Internal.
 */
final class LastTap {

    /** How long after the ending tap its triggers are still taken as that tap's: a few client ticks and a frame's slack. */
    static final long WINDOW_NANOS = 500_000_000L;

    private long at;
    private boolean armed;

    /** The round ended on a tap at {@code nanos}. */
    void mark(final long nanos) {
        at = nanos;
        armed = true;
    }

    /** True for an attack trigger within the window of the marked tap; past the window the mark is forgotten. */
    boolean swallow(final long nanos) {
        if (!armed) return false;
        final long since = nanos - at;
        if (since >= 0 && since <= WINDOW_NANOS) return true;
        armed = false;
        return false;
    }

    /** Forgets the mark (a new round starts). */
    void clear() {
        armed = false;
    }
}
