package dev.acemagex.trellis.client;

/** Which of the game's clicks begin a press: while the button stays down the game clicks again every few ticks. */
final class Repeats {

    /** The game repeats a click no sooner than this many ticks after the last: one that comes sooner is a new press. */
    static final int EVERY = 4;

    private boolean down;
    private int sinceClick;

    /** The game says "clicked": true as a press begins, false for its repeats. */
    boolean anew() {
        final boolean out = !down || sinceClick < EVERY;
        down = true;
        sinceClick = 0;
        return out;
    }

    /** At the end of each tick. */
    void tick(final boolean stillDown) {
        sinceClick++;
        if (!stillDown) down = false;
    }
}
