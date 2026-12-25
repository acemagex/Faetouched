package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.rules.Fire.Blaze;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The heat rule: a temperature is worked out from the time passed, so how often anyone looks can change nothing. */
class CourseTest {

    private static final Metal IRON = Forge.IRON;
    private static final Shaping SHAPING = Forge.SHAPING;

    private static void same(final Piece long1, final Piece many, final String what) {
        assertTrue(Double.isFinite(long1.degrees()), what + ": " + long1.degrees() + " degrees");
        assertEquals(long1.degrees(), many.degrees(), 1e-6, what + ": degrees");
        assertEquals(long1.burnt(), many.burnt(), what + ": ticks burnt");
    }

    @Test
    void oneLongGapIsManyShortOnesInAir() {
        final Random random = new Random(1);
        for (int run = 0; run < 200; run++) {
            final Piece start = Piece.blank(20 + random.nextDouble() * 1400, 500);
            final long end = 500 + 1 + random.nextInt(5000);
            Piece many = start;
            while (many.at() < end) {
                many = many.settled(IRON.cooling(many.degrees()), IRON, SHAPING, Math.min(end, many.at() + 1 + random.nextInt(40)));
            }
            same(start.settled(IRON.cooling(start.degrees()), IRON, SHAPING, end), many, "run " + run + " from " + start.degrees() + " over " + (end - 500));
        }
    }

    @Test
    void oneLongGapIsManyShortOnesInAFireThatWasPulled() {
        final Random random = new Random(2);
        for (int run = 0; run < 200; run++) {
            // the soak and the fade swapped or alike too: the formula takes another form where they are the same
            final double soak = 20 + random.nextInt(200);
            final Fire fire = new Fire(900 + random.nextInt(400), soak, 60, 300, run % 3 == 0 ? soak : 20 + random.nextInt(200), 12, Forge.HEARTH.beside(), 1);
            final Blaze blaze = new Blaze(random.nextDouble() * 300, 500);
            final Piece start = Piece.blank(20 + random.nextDouble() * 1300, 500 + random.nextInt(50));
            final long end = start.at() + 1 + random.nextInt(3000);
            Piece many = start;
            while (many.at() < end) {
                many = many.settled(fire.heating(IRON, many, blaze), IRON, SHAPING, Math.min(end, many.at() + 1 + random.nextInt(30)));
            }
            same(start.settled(fire.heating(IRON, start, blaze), IRON, SHAPING, end), many, "run " + run + " with " + fire);
        }
    }

    @Test
    void aFadeAsLongAsTheSoakIsTheLimitOfOneAlmostAsLong() {
        for (double t = 0; t < 2000; t += 13) {
            assertEquals(new Course.Heating(20, 980, 100, 300, 100.001).at(t), new Course.Heating(20, 980, 100, 300, 100).at(t), 0.01, "after " + t);
        }
        assertEquals(new Course.Heating(20, 980, 100, 3000, 100.001).turn(), new Course.Heating(20, 980, 100, 3000, 100).turn(), 0.01);
    }

    @Test
    void ticksBurntAreThoseCountedOneByOne() {
        final Random random = new Random(3);
        for (int run = 0; run < 300; run++) {
            final Course course = run % 2 == 0 ? new Course.Cooling(1000 + random.nextInt(600), 20, 50 + random.nextInt(600))
                    : new Course.Heating(20 + random.nextInt(1500), 980, 100, random.nextInt(600), run % 5 == 0 ? 100 : 120);
            final int ticks = random.nextInt(900);
            long counted = 0;
            for (int t = 1; t <= ticks; t++) if (course.at(t) > 1150) counted++;
            assertEquals(counted, Course.above(course, 1150, ticks), course + " over " + ticks);
        }
    }

    @Test
    void aYearAwayIsWorkedOutAtOnceAndColdIsTheAir() {
        final Piece hot = Piece.blank(1200, 0);
        final Piece year = hot.settled(IRON.cooling(1200), IRON, SHAPING, 630_720_000L);
        assertEquals(IRON.air(), year.degrees(), 1e-9);
        assertTrue(year.burnt() > 0 && year.burnt() < SHAPING.burn().most(), "it burnt only while it was white: " + year.burnt());
    }

    @Test
    void aPieceReadBeforeItWasStoredIsAsItWasStored() {
        final Piece p = Piece.blank(1100, 5000);
        assertEquals(1100, p.degrees(IRON.cooling(1100), 10), "a world whose clock is behind");
        assertEquals(0, p.burnt(IRON.cooling(1200), IRON, SHAPING, 10));
    }

    @Test
    void anUnattendedHearthNeverBurnsAPieceHoweverHotItsFire() {
        for (final double steady : new double[] {980, 1149, 1500, 9000}) {
            final Fire fire = new Fire(steady, 100, 60, 300, 120, 12, new Fire.Beside(steady, 100), 1);
            final Piece p = Piece.blank(20, 0);
            final Piece later = p.settled(fire.heating(IRON, p, Blaze.NONE), IRON, SHAPING, 1_000_000);
            assertEquals(0, later.burnt(), "a fire of " + steady);
            assertTrue(IRON.band(later.degrees()).works(), "it gets hot enough to work: " + later.degrees());
            assertEquals(0, p.settled(fire.tempering(IRON, p), IRON, SHAPING, 1_000_000).burnt(), "beside a fire of " + steady);
        }
    }

    @Test
    void twoSidesReadTheSame() {
        // a client is sent the files and the stored reading, never the temperature: from those and the clock both work out the same bits
        final Piece stored = new Piece(1093.7251, 777, 12, 1, false, 5, 0, Piece.UNTOLD, Quenched.NEVER);
        final Course server = IRON.cooling(stored.degrees());
        final Course client = Shipped.sent(Forge.DEFS).metals().values().iterator().next().cooling(stored.degrees());
        for (long t = 777; t < 2000; t += 7) {
            assertEquals(Double.doubleToLongBits(stored.degrees(server, t)), Double.doubleToLongBits(stored.degrees(client, t)));
        }
    }
}
