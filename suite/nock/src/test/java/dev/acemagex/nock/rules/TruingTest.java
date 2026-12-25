package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.Truing.Off;
import dev.acemagex.nock.rules.Truing.Part;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TruingTest {

    private static Truing head(final double up, final double side) {
        return new Truing(List.of(new Off(up, side), Off.NONE, Off.NONE), 0);
    }

    @Test
    void aTapAtTheTopOfTheSwingBringsAPartAPixelNearer() {
        // up on an arrow not turned, and a quarter turn later a part that stood to the side the other way
        assertEquals(2, head(3, 0).tapped(Part.HEAD, 0).off(Part.HEAD).size(), 1e-9);
        final Off quarter = new Off(0, -3);
        assertEquals(3, quarter.height(Math.PI / 2), 1e-9);
        assertEquals(2, head(0, -3).tapped(Part.HEAD, Math.PI / 2).off(Part.HEAD).size(), 1e-9);
    }

    @Test
    void aTapAtTheBottomPushesItFurtherOut() {
        assertEquals(3, head(2, 0).tapped(Part.HEAD, Math.PI).off(Part.HEAD).size(), 1e-9);
        assertEquals(4, head(4, 0).tapped(Part.HEAD, Math.PI).off(Part.HEAD).size(), 1e-9, "and no further than it can go");
    }

    /** The server counts a tap at the turn the player saw: as long ago as their messages take, at the world's own pace, and no longer than is allowed. */
    @Test
    void aTapCountsAsItWasSeen() {
        assertEquals(1000, Truing.seen(1000, 0, 20, true));
        assertEquals(996, Truing.seen(1000, 200, 20, true));
        assertEquals(992, Truing.seen(1000, 200, 40, true));
        assertEquals(990, Truing.seen(1000, 60_000, 20, true), "no more than ten ticks");
        assertEquals(1000, Truing.seen(1000, -200, 20, true), "and never ahead");
        assertEquals(1000, Truing.seen(1000, 200, 20, false), "a world that stands still is seen as it is");
    }

    @Test
    void theHeightSaysWhenToTap() {
        final Off off = new Off(1.2, -2.1);
        double best = 0;
        double bestHeight = -9;
        double nearest = 9;
        double nearestAt = 0;
        for (int t = 0; t < 3200; t++) {
            final double a = Truing.angle(t / 100, t % 100 / 100.0);
            if (off.height(a) > bestHeight) {
                bestHeight = off.height(a);
                best = a;
            }
            final double left = new Truing(List.of(off, Off.NONE, Off.NONE), 0).tapped(Part.HEAD, a).off(Part.HEAD).size();
            if (left < nearest) {
                nearest = left;
                nearestAt = a;
            }
        }
        assertEquals(best, nearestAt, 0.01);
        assertEquals(off.size(), bestHeight, 0.001);
    }

    @Test
    void theLastPixelSettlesWithThreeTicksToSpareEachWay() {
        for (int late = -3; late <= 3; late++) assertTrue(head(1, 0).tapped(Part.HEAD, Truing.angle(late, 0)).isTrue(), late + " ticks");
        assertFalse(head(1, 0).tapped(Part.HEAD, Truing.angle(5, 0)).isTrue());
        assertFalse(head(1, 0).tapped(Part.HEAD, Truing.angle(-5, 0)).isTrue());
    }

    @Test
    void onlyTheTappedPartMoves() {
        final Truing t = new Truing(List.of(new Off(2, 0), new Off(0, 2), new Off(-1, 0)), 3);
        final Truing after = t.tapped(Part.WOOD, 1);
        assertEquals(t.off(Part.HEAD), after.off(Part.HEAD));
        assertEquals(t.off(Part.FEATHERS), after.off(Part.FEATHERS));
        assertEquals(4, after.taps());
    }

    @Test
    void aTruePartAndASetArrowAreLeftAlone() {
        final Truing t = head(2, 0);
        assertSame(t, t.tapped(Part.WOOD, 0), "a tap on a part that is true costs nothing");
        final Truing set = new Truing(List.of(new Off(2, 0), Off.NONE, Off.NONE), Truing.GIVE);
        assertTrue(set.over() && !set.isTrue());
        assertSame(set, set.tapped(Part.HEAD, 0));
    }

    @Test
    void everySheafStartsWithAllThreePartsOff() {
        final Random chance = new Random(7);
        for (int k = 0; k < 500; k++) {
            final Truing t = Truing.glued(chance);
            for (final Part part : Part.values()) assertTrue(t.off(part).size() > 0.99 && t.off(part).size() < 3.01, t.toString());
            assertFalse(t.over());
        }
    }

    @Test
    void whateverIsOffIsDrawnAtLeastAPixelOffTheSameWay() {
        for (double size = 0.61; size < 4; size += 0.05) {
            for (double way = 0; way < 6.2; way += 0.3) {
                final Off off = new Off(size * Math.cos(way), size * Math.sin(way));
                final Off drawn = new Truing(List.of(off, Off.NONE, Off.NONE), 0).drawn(Part.HEAD);
                assertEquals(Math.max(1, size), drawn.size(), 1e-9);
                assertEquals(0, drawn.up() * off.side() - drawn.side() * off.up(), 1e-9);
            }
        }
        assertEquals(Off.NONE, head(1, 0).drawn(Part.WOOD));
    }

    @Test
    void theScoreFallsWithWhatIsLeft() {
        assertEquals(1, new Truing(List.of(Off.NONE, Off.NONE, Off.NONE), 5).score(), 1e-9);
        assertEquals(1 - 2 / 9.0, head(2, 0).score(), 1e-9);
        assertEquals(0, new Truing(List.of(new Off(4, 0), new Off(4, 0), new Off(4, 0)), 5).score(), 1e-9);
    }

    @Test
    void nothingImpossibleIsTaken() {
        assertThrows(IllegalArgumentException.class, () -> new Off(4, 3));
        assertThrows(IllegalArgumentException.class, () -> new Off(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new Truing(List.of(Off.NONE, Off.NONE), 0));
        assertThrows(IllegalArgumentException.class, () -> new Truing(List.of(Off.NONE, Off.NONE, Off.NONE), Truing.GIVE + 1));
    }

    /** Two makers on two hundred sheaves: one taps near the top of the swing, a tick or two off as a hand is, the other whenever. */
    @Test
    void aWatchfulMakerEndsTrueAndACarelessOneDoesNot() {
        int watchful = 0;
        int careless = 0;
        final Random chance = new Random(55);
        for (int k = 0; k < 200; k++) {
            final Truing glued = Truing.glued(chance);
            if (made(glued, chance, true).isTrue()) watchful++;
            if (made(glued, chance, false).isTrue()) careless++;
        }
        assertTrue(watchful >= 190, "watchful: " + watchful + " of 200");
        assertTrue(careless <= 20, "careless: " + careless + " of 200");
    }

    private static Truing made(final Truing glued, final Random chance, final boolean watchful) {
        Truing t = glued;
        while (!t.over()) {
            Part part = Part.HEAD;
            for (final Part p : Part.values()) if (!t.off(p).isTrue()) part = p;
            double angle = chance.nextDouble() * 2 * Math.PI;
            if (watchful) {
                final Off off = t.off(part);
                angle = Math.atan2(-off.side(), off.up()) + chance.nextGaussian() * 1.5 / Truing.TURN * 2 * Math.PI;
            }
            t = t.tapped(part, angle);
        }
        return t;
    }
}
