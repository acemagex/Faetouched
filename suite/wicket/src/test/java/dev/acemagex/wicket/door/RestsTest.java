package dev.acemagex.wicket.door;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RestsTest {

    private static final long MS = 1_000_000;

    @Test
    void theFirstPieceNeedsNoRest() {
        for (final long now : new long[] {0, 5, -5, Long.MIN_VALUE + 1, Long.MAX_VALUE}) assertTrue(new Rests().isOver(now), "the clock may begin anywhere: " + now);
    }

    @Test
    void aHeavyPieceIsFollowedByALongRest() {
        final Rests r = new Rests();
        r.after(100 * MS, 140 * MS);
        assertFalse(r.isOver(140 * MS));
        assertFalse(r.isOver(140 * MS + 40 * MS * Rests.LONGER - 1));
        assertTrue(r.isOver(140 * MS + 40 * MS * Rests.LONGER));
    }

    @Test
    void theClockMayRunOverItsEnd() {
        final Rests r = new Rests();
        final long from = Long.MAX_VALUE - MS;
        r.after(from, from + 2 * MS);
        assertFalse(r.isOver(from + 2 * MS + 2 * MS * Rests.LONGER - 1));
        assertTrue(r.isOver(from + 2 * MS + 2 * MS * Rests.LONGER));
    }

    @Test
    void aPortionTakesSeveralSmallPieces() {
        assertTrue(Rests.hasRoom(0, Rests.PORTION - 1));
        assertFalse(Rests.hasRoom(0, Rests.PORTION));
    }

    /** At 60 pictures a second, with pieces of every size: no more than its share is ever taken from them. */
    @Test
    void theWorkTakesNoMoreThanItsShare() {
        final Rests r = new Rests();
        final long[] pieces = {1, 1, 2, 5, 70, 1, 3, 12, 4, 30, 2, 2, 6};
        long now = 0, worked = 0;
        int done = 0;
        while (done < pieces.length) {
            final long from = now;
            if (r.isOver(now)) {
                do now += pieces[done++] * MS; while (done < pieces.length && Rests.hasRoom(from, now));
                r.after(from, now);
                worked += now - from;
            }
            now = Math.max(now, from + 16 * MS);
        }
        while (!r.isOver(now)) now += 16 * MS;
        assertTrue(worked * (Rests.LONGER + 1) <= now, worked / MS + " of " + now / MS + " ms");
    }
}
