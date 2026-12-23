package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.rules.Piece.Blow;
import org.junit.jupiter.api.Test;

/** What is done to a piece, and what can take its metal. */
class PieceTest {

    private static final Metal IRON = Forge.IRON;
    private static final Shaping SHAPING = Forge.SHAPING;
    private static final int BURN = SHAPING.burn().most();
    private static final int CRACK = SHAPING.crack().most();

    private static Piece at(final double degrees, final int burnt, final int cracks) {
        return new Piece(degrees, 0, burnt, 1, false, 3, cracks);
    }

    private static Piece.Struck struck(final Piece piece) {
        return piece.struck(IRON, SHAPING, false);
    }

    @Test
    void aBlowOnGoodColourShapesAndCools() {
        final Piece.Struck s = struck(at(950, 0, 0));
        assertEquals(Blow.SHAPED, s.blow());
        assertEquals(4, s.piece().blows());
        assertEquals(950 - SHAPING.chill(), s.piece().degrees());
        assertEquals(1, s.piece().heats(), "still the same heat");
    }

    @Test
    void theFirstGoodBlowFromTheFireBeginsAHeat() {
        final Piece out = at(1050, 0, 0).fromFire();
        assertEquals(1, out.heats(), "not by taking it out alone");
        assertEquals(2, struck(out).piece().heats());
        // struck too cold it never was a heat
        assertEquals(1, struck(at(500, 0, 0).fromFire()).piece().heats());
    }

    @Test
    void aColdBlowCracksAndTheLastCrackBreaksIt() {
        Piece p = at(500, 0, 0);
        for (int i = 1; i < CRACK; i++) {
            final Piece.Struck s = struck(p);
            assertEquals(Blow.CRACKED, s.blow(), "crack " + i);
            assertFalse(s.blow().lost());
            assertEquals(3, s.piece().blows(), "a cold blow shapes nothing");
            p = s.piece();
        }
        assertTrue(SHAPING.crack().warn() < CRACK && p.cracks() >= SHAPING.crack().warn(), "the danger was shown before the last");
        assertEquals(Blow.BROKEN, struck(p).blow());
    }

    @Test
    void theLastGoodBlowFinishesIt() {
        final Piece nearly = new Piece(1000, 0, 0, 2, false, SHAPING.blows() - 1, 1);
        assertEquals(Blow.FINISHED, struck(nearly).blow());
    }

    @Test
    void metalIsLostOnlyByAnActNeverByTimePassing() {
        final Piece white = at(1300, BURN - 1, CRACK - 1);
        final Piece left = white.settled(IRON.cooling(1300), IRON, SHAPING, 100_000);
        assertEquals(BURN, left.burnt(), "it stops at the limit");
        assertFalse(left.doomed(IRON, SHAPING), "and once it is cool again nothing threatens it");
        assertEquals(Blow.SHAPED, struck(at(950, BURN, 0)).blow(), "cooled to yellow it can be worked on");
        assertEquals(Blow.CRUMBLED, at(1200, BURN, 0).struck(IRON, SHAPING, true).blow(), "struck while it burns, its smith told in time, it is gone");
    }

    private static final int TIME = BURN - SHAPING.burn().warn();

    @Test
    void aPieceIsTakenOnlyAtItsLimitWhileItBurns() {
        final Warning w = new Warning();
        assertFalse(w.takes(at(1200, SHAPING.burn().warn(), 0), IRON, SHAPING, 0), "that is the first word");
        assertFalse(w.takes(at(1200, BURN - 1, 0), IRON, SHAPING, 5000), "one tick before the limit");
        assertFalse(w.takes(at(950, BURN, 0), IRON, SHAPING, 5000), "cooled to yellow");
        assertTrue(w.takes(at(1200, BURN, 0), IRON, SHAPING, 5000));
    }

    @Test
    void aSmithHasTheWholeTimeFromTheFirstWord() {
        final Warning w = new Warning();
        final Piece doomed = at(1200, BURN, 0);
        assertFalse(w.takes(doomed, IRON, SHAPING, 1000), "nobody had been told");
        assertFalse(w.takes(doomed, IRON, SHAPING, 1000 + TIME - 1), "a key held down goes on pulling");
        assertTrue(w.takes(doomed, IRON, SHAPING, 1000 + TIME));
        w.clear();
        assertFalse(w.takes(doomed, IRON, SHAPING, 1000 + TIME), "another piece, another warning");
    }

    @Test
    void aBlowSaysWhetherTheMetalWasTooColdOrTooHot() {
        final Metal glass = new Metal(20, 600, 0, java.util.List.of(new Metal.Band("cold", 0, 0, 0, false, false), new Metal.Band("good", 500, 0, 0, true, false),
                new Metal.Band("runny", 900, 0, 0, false, false)));
        assertFalse(glass.tooHot(100));
        assertFalse(glass.tooHot(600));
        assertTrue(glass.tooHot(1000));
        for (double d = 0; d < 1400; d += 10) assertFalse(IRON.tooHot(d), "iron works right up to burning: " + d);
    }

    @Test
    void theDangerIsShownBeforeEitherLimit() {
        assertTrue(SHAPING.burn().warn() < SHAPING.burn().most());
        assertTrue(SHAPING.crack().warn() < SHAPING.crack().most());
    }

    @Test
    void aBlowNeverCoolsAPieceBelowTheAirNorWarmsIt() {
        assertEquals(IRON.air(), struck(at(IRON.air() + 1, 0, 0)).piece().degrees());
        assertEquals(-40, struck(at(-40, 0, 0)).piece().degrees());
    }

    @Test
    void forgingFallsWithEveryFault() {
        final double best = SHAPING.score(new Piece(20, 0, 0, SHAPING.forging().heats(), false, 18, 0));
        assertEquals(1, best);
        assertTrue(SHAPING.score(new Piece(20, 0, 0, SHAPING.forging().heats() + 1, false, 18, 0)) < best, "a heat too many");
        assertTrue(SHAPING.score(new Piece(20, 0, 0, 2, false, 18, 1)) < best, "a crack");
        assertTrue(SHAPING.score(new Piece(20, 0, BURN / 2, 2, false, 18, 0)) < best, "burning");
        assertEquals(0, SHAPING.score(new Piece(20, 0, BURN, 40, false, 18, 3)), "never below nothing");
    }

    @Test
    void coloursRunIntoEachOtherAtAnEdgeOnly() {
        final double edge = IRON.bands().get(3).from();
        final int under = IRON.bands().get(2).colour();
        final int over = IRON.bands().get(3).colour();
        assertEquals(under, IRON.colour(edge - IRON.blend() - 1));
        assertEquals(over, IRON.colour(edge + IRON.blend() + 1));
        final int mid = IRON.colour(edge);
        assertTrue(mid != under && mid != over, "half way on the edge: " + Integer.toHexString(mid));
        for (double d = 0; d < 1400; d += 1) {
            assertTrue(Math.abs(IRON.glow(d + 1) - IRON.glow(d)) < 0.05, "the glow jumps at " + d);
        }
    }
}
