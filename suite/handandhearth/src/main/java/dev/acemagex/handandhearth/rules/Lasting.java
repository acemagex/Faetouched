package dev.acemagex.handandhearth.rules;

import java.util.List;
import java.util.OptionalLong;

/**
 * How long something takes, as a page tells it: from so many to so many of one unit. Either end may be open.
 *
 * @param unit the last part of the text's key
 */
public record Lasting(String unit, OptionalLong least, OptionalLong most) {

    private record Unit(String name, long ticks) {

        private long nearest(final long time) {
            return (time + ticks / 2) / ticks;
        }

        /** Whether a time told in this is off by a tenth at most. */
        private boolean tells(final OptionalLong time) {
            return time.isEmpty() || nearest(time.getAsLong()) > 0 && Math.abs(nearest(time.getAsLong()) * ticks - time.getAsLong()) * 10 <= time.getAsLong();
        }

        /** One at least of what is no time at all. */
        private OptionalLong in(final OptionalLong time) {
            return time.isEmpty() || time.getAsLong() == 0 ? time : OptionalLong.of(Math.max(1, nearest(time.getAsLong())));
        }
    }

    private static final List<Unit> GAME = List.of(new Unit("hours", 72_000), new Unit("minutes", 1_200), new Unit("seconds", 20));
    /** A night's sleep skips an hour of the sun's, so it is no hour of the player's. */
    private static final List<Unit> DAYS = List.of(new Unit("days", Reading.DAY), new Unit("sun_hours", Reading.DAY / 24));

    /**
     * In the largest unit that tells both ends well, and apart.
     *
     * @param days whether the ticks are counted by the clock of days
     */
    public static Lasting of(final boolean days, final OptionalLong least, final OptionalLong most) {
        final List<Unit> units = days ? DAYS : GAME;
        final Unit unit = units.stream().filter(u -> u.tells(least) && u.tells(most) && (least.equals(most) || !u.in(least).equals(u.in(most)))).findFirst().orElse(units.getLast());
        return new Lasting(unit.name(), unit.in(least), unit.in(most));
    }
}
