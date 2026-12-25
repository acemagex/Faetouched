package dev.acemagex.handandhearth.rules;

/**
 * How a player is told when something comes about: a word, and the number that goes with it where there is one. It goes by
 * guess, since what is around a station may change, so it is never said to the second.
 *
 * @param word the last part of the text's key
 */
public record About(String word, long number) {

    private static final long SECOND = 20;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;

    /** By the game's clock: seconds by tens, then minutes, then hours. */
    public static About in(final long ticks) {
        if (ticks < 10 * SECOND) return new About("soon", 0);
        if (ticks < 55 * SECOND) return new About("seconds", nearest(ticks, 10 * SECOND) * 10);
        if (ticks < 90 * MINUTE) return new About("minutes", nearest(ticks, MINUTE));
        return new About("hours", nearest(ticks, HOUR));
    }

    /** By the clock of days, where a night's sleep is over at once: the time of day when it comes about, or in how many days. */
    public static About by(final long now, final long ticks) {
        if (ticks < MINUTE) return in(ticks);
        if (ticks >= Reading.DAY * 3 / 4) return new About("days", nearest(ticks, Reading.DAY));
        final long hour = Math.floorMod(now + ticks, Reading.DAY);
        // sunrise is 0, noon 6000, nightfall 13000
        if (hour < 1_000 || hour >= 23_000) return new About("dawn", 0);
        if (hour < 5_000) return new About("morning", 0);
        if (hour < 7_000) return new About("noon", 0);
        if (hour < 11_500) return new About("afternoon", 0);
        return new About(hour < Reading.LIGHT ? "dusk" : "night", 0);
    }

    private static long nearest(final long ticks, final long unit) {
        return Math.max(1, (ticks + unit / 2) / unit);
    }
}
