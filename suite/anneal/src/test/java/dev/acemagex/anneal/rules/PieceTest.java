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

    @Test
    void aBlowOnGoodColourShapesAndCools() {
        final Piece.Struck s = at(950, 0, 0).struck(IRON, SHAPING);
        assertEquals(Blow.SHAPED, s.blow());
        assertEquals(4, s.piece().blows());
        assertEquals(950 - SHAPING.chill(), s.piece().degrees());
        assertEquals(1, s.piece().heats(), "still the same heat");
    }

    @Test
    void theFirstGoodBlowFromTheFireBeginsAHeat() {
        final Piece out = at(1050, 0, 0).fromFire();
        assertEquals(1, out.heats(), "not by taking it out alone");
        assertEquals(2, out.struck(IRON, SHAPING).piece().heats());
        // struck too cold it never was a heat
        assertEquals(1, at(500, 0, 0).fromFire().struck(IRON, SHAPING).piece().heats());
    }

    @Test
    void aColdBlowCracksAndTheLastCrackBreaksIt() {
        Piece p = at(500, 0, 0);
        for (int i = 1; i < CRACK; i++) {
            final Piece.Struck s = p.struck(IRON, SHAPING);
            assertEquals(Blow.CRACKED, s.blow(), "crack " + i);
            assertFalse(s.blow().lost());
            assertEquals(3, s.piece().blows(), "a cold blow shapes nothing");
            p = s.piece();
        }
        assertTrue(SHAPING.crack().warn() < CRACK && p.cracks() >= SHAPING.crack().warn(), "the danger was shown before the last");
        assertEquals(Blow.BROKEN, p.struck(IRON, SHAPING).blow());
    }

    @Test
    void theLastGoodBlowFinishesIt() {
        final Piece nearly = new Piece(1000, 0, 0, 2, false, SHAPING.blows() - 1, 1);
        assertEquals(Blow.FINISHED, nearly.struck(IRON, SHAPING).blow());
    }

    @Test
    void metalIsLostOnlyByAnActNeverByTimePassing() {
        final Piece white = at(1300, BURN - 1, CRACK - 1);
        final Piece left = white.settled(IRON.cooling(1300), IRON, SHAPING, 100_000);
        assertEquals(BURN, left.burnt(), "it stops at the limit");
        assertFalse(left.doomed(IRON, SHAPING), "and once it is cool again nothing threatens it");
        assertEquals(Blow.SHAPED, at(950, BURN, 0).struck(IRON, SHAPING).blow(), "cooled to yellow it can be worked on");
        assertEquals(Blow.CRUMBLED, at(1200, BURN, 0).struck(IRON, SHAPING).blow(), "struck while it burns it is gone");
        assertEquals(Blow.SHAPED, at(1200, BURN - 1, 0).struck(IRON, SHAPING).blow(), "one tick before the limit it is not");
    }

    @Test
    void theDangerIsShownBeforeEitherLimit() {
        assertTrue(SHAPING.burn().warn() < SHAPING.burn().most());
        assertTrue(SHAPING.crack().warn() < SHAPING.crack().most());
    }

    @Test
    void aBlowNeverCoolsAPieceBelowTheAirNorWarmsIt() {
        assertEquals(IRON.air(), at(IRON.air() + 1, 0, 0).struck(IRON, SHAPING).piece().degrees());
        assertEquals(-40, at(-40, 0, 0).struck(IRON, SHAPING).piece().degrees());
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
