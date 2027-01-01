package dev.acemagex.wicket.door;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.door.Pace.Part;
import org.junit.jupiter.api.Test;

class PaceTest {

    private static final double TICK = 0.05;
    private static final int ALL = 1089;

    private double most, least, furthest;

    /** A world that takes these seconds, with its land coming evenly. Notes how far the number moved in each whole second, as a part of what would be even. */
    private double run(final Pace pace, final boolean isNew, final double... parts) {
        double whole = 0, at = 0, second = 0;
        for (final double p : parts) whole += p;
        most = 0;
        least = 9;
        furthest = 0;
        int n = 0;
        pace.begin();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == 0) continue;
            pace.reaches(Part.values()[i], isNew);
            for (double t = TICK; t < parts[i] + TICK / 2; t += TICK) {
                final double next = pace.step(TICK, i == 3 ? (int) (ALL * Math.min(1, t / Math.max(0.1, parts[i] - 0.5))) : 0, ALL);
                assertTrue(next > at, "it stood still at " + at);
                at = next;
                furthest = Math.max(furthest, Math.abs(at - ++n * TICK / whole));
                if (n % 20 == 0) {
                    most = Math.max(most, (at - second) * whole);
                    least = Math.min(least, (at - second) * whole);
                    second = at;
                }
            }
        }
        pace.arrived(ALL);
        return at;
    }

    @Test
    void aNewWorldMovesEvenly() {
        // the author's, on 2027-01-01
        final double end = run(new Pace(), true, 0, 7.6, 1, 34.8);
        assertTrue(end > 0.93, "only at " + end + " when it was there");
        assertTrue(least > 0.5 && most < 2, least + " to " + most);
        assertTrue(furthest < 0.1, "off by " + furthest);
    }

    @Test
    void soDoesOneThatWasPlayedBefore() {
        final double end = run(new Pace(), false, 3, 3, 0.3, 3);
        assertTrue(end > 0.9, "only at " + end + " when it was there");
        assertTrue(least > 0.5 && most < 2, least + " to " + most);
    }

    @Test
    void whatComesAtOnceIsNoJumpEither() {
        // a small game: all the land is there after a moment, and then the half second in which nothing more comes
        final Pace pace = new Pace();
        for (int round = 0; round < 4; round++) {
            pace.begin();
            double at = 0;
            int n = 0;
            for (final double[] p : new double[][] {{0, 0.3}, {1, 1}, {2, 0.1}, {3, 0.9}}) {
                pace.reaches(Part.values()[(int) p[0]], false);
                for (double t = TICK; t < p[1] + TICK / 2; t += TICK) {
                    final double next = pace.step(TICK, p[0] < 3 ? 0 : (int) (ALL * Math.min(1, t / 0.4)), ALL);
                    assertTrue(next > at && next - at < 0.25, "from " + at + " to " + next);
                    at = next;
                }
            }
            pace.arrived(ALL);
            assertTrue(at > 0.9, "only at " + at + " when it was there, in round " + round);
        }
    }

    @Test
    void oneThatTakesMuchLongerStillMoves() {
        run(new Pace(), false, 9, 6, 1, 12);
        assertTrue(least > 0.05, "almost still: " + least);
        assertTrue(most < 4, "almost a jump: " + most);
    }

    @Test
    void itLearns() {
        final Pace pace = new Pace();
        run(pace, false, 9, 6, 1, 12);
        final double first = furthest;
        for (int i = 0; i < 3; i++) run(pace, false, 9, 6, 1, 12);
        assertTrue(furthest < first / 2, "off by " + first + " and then by " + furthest);
    }

    @Test
    void aViewThatIsNeverFilledIsKnownTheNextTime() {
        final Pace pace = new Pace();
        double at = 0;
        for (int round = 0; round < 2; round++) {
            pace.begin();
            pace.reaches(Part.LAND, true);
            for (double t = TICK; t < 20; t += TICK) at = pace.step(TICK, (int) (ALL * 0.8 * Math.min(1, t / 19.5)), ALL);
            pace.arrived((int) (ALL * 0.8));
        }
        assertTrue(at > 0.95, "only at " + at);
    }

    @Test
    void aHitchIsNoJump() {
        final Pace pace = new Pace();
        pace.begin();
        double at = 0;
        for (int i = 0; i < 20; i++) at = pace.step(TICK, 0, ALL);
        assertTrue(pace.step(2.4, 0, ALL) - at < 0.05);
        assertEquals(pace.step(0, 0, ALL), pace.step(-1, 0, ALL));
    }

    @Test
    void theNextBeginsAnew() {
        final Pace pace = new Pace();
        run(pace, true, 0, 7.6, 1, 34.8);
        pace.begin();
        assertTrue(pace.step(TICK, 0, ALL) < 0.02);
    }
}
