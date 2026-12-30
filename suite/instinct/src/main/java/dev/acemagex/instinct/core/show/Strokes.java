package dev.acemagex.instinct.core.show;

/**
 * A key as the hand moves it: each press counts once, also two within a tick, and holding it down begins with a press that was
 * seen. So one that the game still takes for held, since nobody told it of the release, does nothing.
 */
public final class Strokes {
    /** A key held down waits so many ticks, then goes a tick in a tick, and after so many faster. */
    private static final int WAITS = 7;
    private static final int FAST = 40;
    private static final int FASTER = 5;

    private int presses;
    /** For how many ticks it has been down since the last press, or 0. */
    private int held;

    /** It went down; the keyboard's own repeating is none. */
    public void press() {
        presses++;
    }

    /** Presses since this was last asked, however long they are held. */
    public int presses() {
        final int n = presses;
        presses = 0;
        return n;
    }

    /** How many ticks it takes one along, asked once in each tick. */
    public int along(final boolean down) {
        final int n = presses();
        if (!down) held = 0;
        else if (n > 0) held = 1;
        else if (held > 0) held++;
        return n > 0 ? n : held <= WAITS ? 0 : held <= FAST ? 1 : FASTER;
    }

    /** What was pressed or is held counts no more: it takes a new press. */
    public void clear() {
        presses = held = 0;
    }
}
