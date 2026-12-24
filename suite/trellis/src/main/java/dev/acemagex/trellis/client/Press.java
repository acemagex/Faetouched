package dev.acemagex.trellis.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The right button on a garden's tile: let go soon it was a tap, still down after {@link #LONG} ticks it is a hold, and
 * each press is one of the two, once. The game says "clicked" as the button goes down and again every few ticks while it
 * stays down.
 *
 * @param <T> what is pressed: the tile's place, or in a test anything
 */
final class Press<T> {

    static final int LONG = 6;
    /** The game repeats a click no sooner than this many ticks after the last: one that comes sooner is a new press. */
    private static final int REPEATS = 4;

    /** What a press turned out to be. */
    record Done<T>(T at, boolean held) {
    }

    private T at;
    /** Ticks since it went down. */
    private int age;
    private int sinceClick;
    /** It was told as a hold already, or is not the garden's: nothing more comes of it. */
    private boolean spent;

    /** The button went down on a tile, or the game says so again. Two quick clicks may come within one tick: the first is then done. */
    Optional<Done<T>> clicked(final T on) {
        final boolean anew = at == null || sinceClick < REPEATS;
        sinceClick = 0;
        if (!anew) return Optional.empty();
        final Optional<Done<T>> before = at == null || spent ? Optional.empty() : Optional.of(new Done<>(at, false));
        at = on;
        age = 0;
        spent = false;
        return before;
    }

    boolean down() {
        return at != null;
    }

    /** At the end of each tick. */
    List<Done<T>> tick(final boolean stillDown) {
        final List<Done<T>> out = new ArrayList<>(1);
        if (at == null) return out;
        sinceClick++;
        age++;
        if (!stillDown) {
            if (!spent) out.add(new Done<>(at, false));
            at = null;
        } else if (!spent && age >= LONG) {
            spent = true;
            out.add(new Done<>(at, true));
        }
        return out;
    }

    /** A screen opened, the tool was put away: nothing comes of it. */
    void forget() {
        at = null;
    }
}
