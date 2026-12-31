package dev.acemagex.heddle.client;

import java.util.Arrays;

/**
 * Which rows of a weave are to be built anew (0.35.0): all rows lie in one buffer but the last one changed, which has a small one
 * of its own. So a change in the row being worked touches that row alone, and one in another row moves on to it. Plain,
 * tested without a game. Internal.
 */
final class WeaveRows {

    /** What a new set of places asks for. */
    enum Build {
        NOTHING,
        /** The row by itself. */
        ROW,
        /** The row by itself, and all the others. */
        ALL
    }

    private byte[] built;
    private int columns;
    private int own = -1;

    /** The row with a buffer of its own; -1 for none, as long as nothing has changed. */
    int own() {
        return own;
    }

    /** Forgets what was built: the next places are built whole. */
    void forget() {
        built = null;
        own = -1;
    }

    /** Takes the places to be shown from now on. */
    Build show(final byte[] places, final int inARow) {
        if (built == null || built.length != places.length || columns != inARow) {
            built = places.clone();
            columns = inARow;
            own = -1;
            return Build.ALL;
        }
        final int first = Arrays.mismatch(built, places);
        if (first < 0) return Build.NOTHING;
        int last = places.length - 1;
        while (built[last] == places[last]) last--;
        built = places.clone();
        if (first / columns == own && last / columns == own) return Build.ROW;
        own = last / columns;
        return Build.ALL;
    }
}
