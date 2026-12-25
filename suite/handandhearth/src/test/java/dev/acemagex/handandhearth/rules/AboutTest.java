package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** What a player is told of the time until something changes. */
class AboutTest {

    private static final long MINUTE = 1200;

    private static void in(final long ticks, final String word, final long number) {
        assertEquals(new About(word, number), About.in(ticks), "in " + ticks + " ticks");
    }

    @Test
    void theNearerTheFiner() {
        in(0, "soon", 0);
        in(199, "soon", 0);
        in(200, "seconds", 10);
        in(299, "seconds", 10);
        in(300, "seconds", 20);
        in(1099, "seconds", 50);
        in(1100, "minutes", 1);
        in(4 * MINUTE + 599, "minutes", 4);
        in(4 * MINUTE + 600, "minutes", 5);
        in(90 * MINUTE - 1, "minutes", 90);
        in(90 * MINUTE, "hours", 2);
        in(60 * MINUTE * 100, "hours", 100);
    }

    /** Whoever sleeps through a night does not wait it out: a number of minutes would be wrong. */
    @Test
    void byTheDayItIsATimeOfDay() {
        final long noon = 6000;
        assertEquals(new About("soon", 0), About.by(noon, 100));
        assertEquals(new About("seconds", 40), About.by(noon, 800));
        assertEquals(new About("afternoon", 0), About.by(noon, 3000));
        assertEquals(new About("dusk", 0), About.by(noon, 6000));
        assertEquals(new About("night", 0), About.by(noon, 12_000));
        assertEquals(new About("dawn", 0), About.by(18_000, 5500));
        assertEquals(new About("dawn", 0), About.by(18_000, 6500));
        assertEquals(new About("morning", 0), About.by(18_000, 9000));
        assertEquals(new About("noon", 0), About.by(18_000, 12_000));
        // the same on the hundredth day
        assertEquals(new About("noon", 0), About.by(100 * Reading.DAY + 18_000, 12_000));
    }

    @Test
    void aLongTimeIsCountedInDays() {
        assertEquals(new About("days", 1), About.by(0, 18_000));
        assertEquals(new About("days", 1), About.by(0, 35_999));
        assertEquals(new About("days", 2), About.by(0, 36_000));
        assertEquals(new About("days", 1000), About.by(0, Engine.LONGEST));
    }
}
