package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/** A page's times are told in a unit that says them well, and never two different ones alike. */
class LastingTest {

    private static final long MINUTE = 1_200;
    private static final long HOUR = 72_000;

    private static void told(final String unit, final long least, final long most, final boolean days, final long from, final long to) {
        assertEquals(new Lasting(unit, OptionalLong.of(least), OptionalLong.of(most)), Lasting.of(days, OptionalLong.of(from), OptionalLong.of(to)));
    }

    @Test
    void theLargestUnitThatFits() {
        told("hours", 2, 4, false, 2 * HOUR, 4 * HOUR);
        told("minutes", 1, 2, false, MINUTE, 2 * MINUTE);
        told("seconds", 10, 30, false, 200, 600);
        told("days", 1, 3, true, Reading.DAY, 3 * Reading.DAY);
        told("sun_hours", 6, 12, true, Reading.DAY / 4, Reading.DAY / 2);
    }

    @Test
    void anEndThatWouldBeOffByMoreThanATenthTakesASmallerUnit() {
        told("minutes", 80, 180, false, 80 * MINUTE, 3 * HOUR);
        // 21 hours are told as 21 hours, though half a minute is missing
        told("hours", 21, 30, false, 21 * HOUR - 600, 30 * HOUR);
        told("sun_hours", 30, 48, true, Reading.DAY * 5 / 4, 2 * Reading.DAY);
    }

    @Test
    void twoEndsThatWouldReadAlikeTakeASmallerUnit() {
        told("minutes", 600, 624, false, 10 * HOUR, 10 * HOUR + 24 * MINUTE);
        told("hours", 10, 10, false, 10 * HOUR, 10 * HOUR);
    }

    @Test
    void anEndThatIsOpenStaysOpen() {
        assertEquals(new Lasting("minutes", OptionalLong.empty(), OptionalLong.of(5)), Lasting.of(false, OptionalLong.empty(), OptionalLong.of(5 * MINUTE)));
        assertEquals(new Lasting("hours", OptionalLong.of(5), OptionalLong.empty()), Lasting.of(false, OptionalLong.of(5 * HOUR), OptionalLong.empty()));
    }

    @Test
    void aMomentIsNotNothing() {
        told("seconds", 1, 1, false, 1, 9);
        told("seconds", 0, 1, false, 0, 1);
        told("sun_hours", 1, 2, true, 1, 2_000);
    }

    @Test
    void noTimeIsToldFarFromWhatItIs() {
        for (long ticks = 200; ticks < 40 * HOUR; ticks += 1 + ticks / 7) {
            final Lasting told = Lasting.of(false, OptionalLong.of(ticks), OptionalLong.empty());
            final long unit = switch (told.unit()) {
                case "hours" -> HOUR;
                case "minutes" -> MINUTE;
                default -> 20;
            };
            final long is = told.least().orElseThrow() * unit;
            assertTrue(Math.abs(is - ticks) * 10 <= ticks, ticks + " ticks are told as " + told);
        }
    }
}
