package dev.acemagex.helve.api;

/**
 * How long a press must be held before it counts as held.
 *
 * @param ticks   0 for a press that is only a press
 * @param repeats whether it counts again every {@code ticks} while the button stays down
 */
public record Hold(int ticks, boolean repeats) {

    public static final Hold NONE = new Hold(0, false);

    public Hold {
        if (ticks < 0) throw new IllegalArgumentException("a hold lasts 0 ticks or more, not " + ticks);
        if (repeats && ticks == 0) throw new IllegalArgumentException("a hold that repeats lasts at least a tick");
    }

    public static Hold of(final int ticks) {
        return new Hold(ticks, false);
    }

    public static Hold every(final int ticks) {
        return new Hold(ticks, true);
    }
}
