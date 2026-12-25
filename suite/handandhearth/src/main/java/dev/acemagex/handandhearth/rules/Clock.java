package dev.acemagex.handandhearth.rules;

/** What a station counts its time by. The core asks no more of the world's time than this; the game side answers from Heddle's clocks. */
public interface Clock {

    /** Which clock it is: a reading of one means nothing on another. */
    String name();

    /** What it says now. */
    long now();

    /** How many ticks of it passed since it said {@code then}: none if it was set back. */
    long since(long then);
}
