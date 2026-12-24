package dev.acemagex.instinct.way;

import java.util.function.BooleanSupplier;

/**
 * One who was thrown, watched from tick to tick until a wall stops them or they come to rest. A player's own game moves them, and
 * learns of the throw only once word of it is there: until then they are where they were let go, and count as on the ground they
 * last stood on. In between, a tick may bring no word of them, and the next one that of two.
 */
public final class Flight {
    /** Ticks for which one is watched at the most. */
    public static final int LASTS = 40;
    /** Ticks in which they are still being set down. */
    private static final int SET_DOWN = 2;
    /** Blocks a tick they must have gone, and the share of it that is left, for a stop to be a blow. */
    private static final double FAST = 0.5;
    private static final double LEFT = 0.3;
    /** The same against the tick before the last: a wall may cut a step short, and leave nothing only of the next. */
    private static final double LEFT_OF_TWO = 0.2;

    /** How it goes with them. */
    public enum Now {
        FLIES, RESTS, STRUCK
    }

    private int age;
    private double went;
    private double before;
    private boolean flew;

    /** How many ticks it has been watched for. */
    public int age() {
        return age;
    }

    /** A tick: how far they went in it, level; whether they count as on the ground; and whether a wall is before them, asked only of one who stops. */
    public Now tick(final double gone, final boolean grounded, final BooleanSupplier walled) {
        if (++age > LASTS) return Now.RESTS;
        final double last = went;
        final double lastButOne = before;
        if (gone > 0.01) {
            before = went;
            went = gone;
        }
        if (age <= SET_DOWN) return Now.FLIES;
        if ((last > FAST && gone < last * LEFT || lastButOne > FAST && gone < lastButOne * LEFT_OF_TWO) && walled.getAsBoolean()) return Now.STRUCK;
        flew |= gone >= FAST;
        return flew && grounded && gone < FAST && last < FAST ? Now.RESTS : Now.FLIES;
    }
}
