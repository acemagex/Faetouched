package dev.acemagex.anneal.rules;

/**
 * The fuel of a hearth's fire, as it stood at a moment: worked out, never stepped, so one long gap uses what many short ones do.
 * Pure; no game.
 *
 * @param left  the ticks still in the fuel that is burning
 * @param more  how many whole ones lie ready
 * @param worth how long one of those burns, in ticks
 * @param at    the moment this was so
 */
public record Embers(long left, int more, int worth, long at) {

    /** For how long it burns on, in ticks. */
    public long lasts() {
        return left + (long) more * worth;
    }

    /** The moment it goes out, if it burns on from here. */
    public long out() {
        return at + lasts();
    }

    /** At a later moment, having burnt all the time: a new one catches as soon as the last is gone. */
    public Embers burnt(final long now) {
        final long gone = Math.min(Math.max(0, now - at), lasts());
        final int caught = gone <= left ? 0 : (int) Math.ceilDiv(gone - left, (long) worth);
        return new Embers(left + (long) caught * worth - gone, more - caught, worth, now);
    }

    /** At a later moment, with nothing in the fire: it burns low, and uses nothing. */
    public Embers idle(final long now) {
        return new Embers(left, more, worth, now);
    }
}
