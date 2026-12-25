package dev.acemagex.handandhearth.rules;

import java.util.OptionalLong;

/**
 * How a station uses a number its surroundings give.
 *
 * @param only when it counts at all; outside of that it is 0
 * @param away what it counts as with nobody there; as it was last seen where nothing is said
 */
public record Reading(Only only, OptionalLong away) {

    /** The ticks of a day, and of its light part: from sunrise to nightfall, as Heddle's time_of_day has them. */
    public static final long DAY = 24_000;
    public static final long LIGHT = 13_000;

    /** By day and by night are known ahead, on the clock that counts days. */
    public enum Only {
        ALWAYS, DAY, NIGHT;

        boolean counts(final long clock) {
            return this == ALWAYS || (this == DAY) == (Math.floorMod(clock, Reading.DAY) < LIGHT);
        }

        /** The ticks until that changes. */
        long turn(final long clock) {
            final long hour = Math.floorMod(clock, Reading.DAY);
            return this == ALWAYS ? Amount.NEVER : hour < LIGHT ? LIGHT - hour : Reading.DAY - hour;
        }
    }

    long base(final long seen, final boolean alone) {
        return alone ? away.orElse(seen) : seen;
    }
}
