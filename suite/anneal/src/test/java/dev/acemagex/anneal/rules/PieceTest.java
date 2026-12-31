package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.rules.Piece.Blow;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** What is done to a piece, and what can take its metal. */
class PieceTest {

    private static final Metal IRON = Forge.IRON;
    private static final Shaping SHAPING = Forge.SHAPING;
    private static final int BURN = SHAPING.burn().most();
    private static final int CRACK = SHAPING.crack().most();
    private static final Shaping WITHOUT_QUENCH = Forge.WITHOUT_QUENCH;

    private static Piece at(final double degrees, final int burnt, final int cracks) {
        return new Piece(degrees, 0, burnt, 1, false, 3, cracks, Piece.UNTOLD, Quenched.NEVER);
    }

    private static Piece.Struck struck(final Piece piece) {
        return piece.struck(IRON, SHAPING);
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
    void theHeatOfTheFurnaceIsNotCounted() {
        final Piece out = Piece.smelted(1050, 0);
        assertEquals(0, struck(out).piece().heats(), "struck straight from the bloomery");
        assertEquals(1, struck(struck(out).piece().fromFire()).piece().heats(), "the first one from the hearth");
        assertTrue(out.untouched(), "gone cold unworked, it is a blank again");
        assertFalse(out.fromFire().struck(IRON, SHAPING, false, false).piece().untouched(), "a plate struck astray keeps its dents and its heat");
    }

    /** The next work begins with the metal as it is: its heat, its cracks and its burning stay, and its blows and heats are counted anew. */
    @Test
    void whatIsHammeredIntoTheNextBlankGoesOnAsItIs() {
        final Piece clean = new Piece(1010, 500, 30, 2, true, SHAPING.blows(), 2, 480, new Quenched(0.1, 1, 200)).goingOn(SHAPING);
        assertEquals(new Piece(1010, 500, 30, 0, false, 0, 2, Piece.UNTOLD, Quenched.NEVER), clean);
        assertEquals(0, struck(clean).piece().heats(), "the heat it came with is a gift");
        assertFalse(clean.untouched(), "gone cold it keeps its cracks");
        assertTrue(new Piece(1010, 500, 0, 1, false, SHAPING.blows(), 0, Piece.UNTOLD, Quenched.NEVER).goingOn(SHAPING).untouched(), "sound, it is a blank again once cold");
    }

    /** The word that it is at its limit was about the old work's. Where the next one's is further off, its smith is told anew before a blow can take it; where it is not, the word stands. */
    @Test
    void whoIsToldOfOneLimitIsToldAgainOfTheNext() {
        final int most = SHAPING.burn().most();
        final Shaping longer = new Shaping(3, 20, new Shaping.Limit(2 * most, most), SHAPING.crack(), SHAPING.forging(), Optional.empty());
        final Shaping shorter = new Shaping(3, 20, new Shaping.Limit(most / 2, most / 4), SHAPING.crack(), SHAPING.forging(), Optional.empty());
        final Piece spent = new Piece(1200, 5000, most, 1, false, 5, 0, 100, Quenched.NEVER);
        assertTrue(spent.taken(IRON, SHAPING));
        final Piece on = new Piece(1200, 9000, 2 * most, 0, false, 0, 0, spent.goingOn(longer).told(), Quenched.NEVER);
        assertFalse(on.taken(IRON, longer), "it burnt on to the new limit, and nobody said a word of that");
        assertEquals(9000, on.warned(longer).told());
        assertEquals(100, spent.goingOn(SHAPING).told(), "at the same limit still");
        final Piece less = spent.goingOn(shorter);
        assertEquals(most / 2, less.burnt(), "no more than the next work counts");
        assertEquals(100, less.told());
        assertEquals(most, spent.goingOn(longer).burnt());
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
        final Piece nearly = new Piece(1000, 0, 0, 2, false, SHAPING.blows() - 1, 1, Piece.UNTOLD, Quenched.NEVER);
        assertEquals(Blow.FORGED, struck(nearly).blow(), "it wants the quench now (QuenchTest)");
    }

    @Test
    void metalIsLostOnlyByAnActNeverByTimePassing() {
        final Piece white = at(1300, BURN - 1, CRACK - 1);
        final Piece left = white.settled(IRON.cooling(1300), IRON, SHAPING, 100_000);
        assertEquals(BURN, left.burnt(), "it stops at the limit");
        assertFalse(left.doomed(IRON, SHAPING), "and once it is cool again nothing threatens it");
        assertEquals(Blow.SHAPED, struck(at(950, BURN, 0)).blow(), "cooled to yellow it can be worked on");
        assertEquals(Blow.CRUMBLED, struck(told(1200, BURN, TIME)).blow(), "struck while it burns, its smith told in time, it is gone");
    }

    private static final int TIME = BURN - SHAPING.burn().warn();

    /** A piece whose smith was told this many ticks ago. */
    private static Piece told(final double degrees, final int burnt, final int ago) {
        return new Piece(degrees, 5000, burnt, 1, false, 3, 0, 5000 - ago, Quenched.NEVER);
    }

    @Test
    void aPieceIsTakenOnlyAtItsLimitWhileItBurnsAndToldInTime() {
        assertTrue(told(1200, BURN, TIME).taken(IRON, SHAPING));
        assertFalse(told(1200, BURN, TIME - 1).taken(IRON, SHAPING), "one tick too soon after the first word");
        assertFalse(told(1200, BURN - 1, 5000).taken(IRON, SHAPING), "one tick before the limit");
        assertFalse(told(950, BURN, 5000).taken(IRON, SHAPING), "cooled to yellow");
        assertFalse(at(1200, BURN, 0).taken(IRON, SHAPING), "nobody was told");
    }

    @Test
    void theWordThatCountsIsTheOneAtTheLimit() {
        assertEquals(0, at(1200, BURN, 0).warned(SHAPING).told());
        assertEquals(Piece.UNTOLD, at(1200, BURN - 1, 0).warned(SHAPING).told(), "burning away, but not at its limit yet");
        assertEquals(0, at(950, BURN, 0).warned(SHAPING).told(), "told cold too: its next burning is its last");
        final Piece once = told(1200, BURN, 30);
        assertEquals(once, once.warned(SHAPING), "said again it is no later");
    }

    @Test
    void theWordGoesWithThePieceForGood() {
        final Piece white = told(1300, BURN, 10);
        assertEquals(white.told(), white.fromFire().told(), "out of the fire");
        assertEquals(white.told(), struck(white).piece().told(), "through a blow");
        assertEquals(white.told(), white.settled(IRON.cooling(1300), IRON, SHAPING, 5020).told(), "through a while in the hand");
        assertEquals(white.told(), white.settled(IRON.cooling(1300), IRON, SHAPING, 50_000).told(), "cooled: a moment under white buys nothing");
        assertEquals(Piece.UNTOLD, white.settled(IRON.cooling(1300), IRON, SHAPING, 100).told(), "but for a word from a clock ahead of this one");
        assertFalse(told(950, BURN, 5000).taken(IRON, SHAPING), "and it can be worked while it does not burn");
    }

    @Test
    void aBlowSaysWhetherTheMetalWasTooColdOrTooHot() {
        final Metal glass = new Metal(20, 600, 0, java.util.List.of(new Metal.Band("cold", 0, 0, 0, false, false, false), new Metal.Band("good", 500, 0, 0, true, false, false),
                new Metal.Band("runny", 900, 0, 0, false, false, false)), Metal.Temper.NONE, Metal.Best.ANY);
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
        final double best = WITHOUT_QUENCH.score(new Piece(20, 0, 0, SHAPING.forging().heats(), false, 18, 0, Piece.UNTOLD, Quenched.NEVER));
        assertEquals(1, best);
        assertTrue(WITHOUT_QUENCH.score(new Piece(20, 0, 0, SHAPING.forging().heats() + 1, false, 18, 0, Piece.UNTOLD, Quenched.NEVER)) < best, "a heat too many");
        assertTrue(WITHOUT_QUENCH.score(new Piece(20, 0, 0, 2, false, 18, 1, Piece.UNTOLD, Quenched.NEVER)) < best, "a crack");
        assertTrue(WITHOUT_QUENCH.score(new Piece(20, 0, BURN / 2, 2, false, 18, 0, Piece.UNTOLD, Quenched.NEVER)) < best, "burning");
        assertEquals(0, WITHOUT_QUENCH.score(new Piece(20, 0, BURN, 40, false, 18, 3, Piece.UNTOLD, Quenched.NEVER)), "never below nothing");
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

    /** White laid over a dark picture leaves it dark: near white heat it goes over to white by itself, and nowhere else. */
    @Test
    void onlyNearWhiteHeatDoesAThingTurnWhite() {
        assertEquals(0, IRON.whiteness(20), "cold and grey");
        for (int i = 0; i < 5; i++) assertTrue(IRON.whiteness(IRON.bands().get(i + 1).from() - IRON.blend() - 1) < 0.1, IRON.bands().get(i).name());
        assertTrue(IRON.whiteness(IRON.bands().get(5).from() + IRON.blend() + 1) > 0.8, "white");
    }

    @Test
    void aBlowBesideAPlatesMarksCoolsItAndShapesNothing() {
        final Piece.Struck s = at(950, 0, 0).struck(IRON, WITHOUT_QUENCH, false, false);
        assertEquals(Blow.ASTRAY, s.blow());
        assertEquals(3, s.piece().blows());
        assertEquals(0, s.piece().cracks());
        assertEquals(950 - WITHOUT_QUENCH.chill(), s.piece().degrees());
        assertFalse(s.blow().lost());
    }

    @Test
    void aPlateIsFinishedByItsLastMarkNotByACount() {
        final Piece full = new Piece(950, 0, 0, 1, false, WITHOUT_QUENCH.blows(), 0, Piece.UNTOLD, Quenched.NEVER);
        assertEquals(Blow.SHAPED, full.struck(IRON, WITHOUT_QUENCH, true, false).blow(), "a dent is left");
        assertEquals(Blow.FINISHED, full.struck(IRON, WITHOUT_QUENCH, true, true).blow());
        assertEquals(WITHOUT_QUENCH.blows(), full.struck(IRON, WITHOUT_QUENCH, true, false).piece().blows(), "never above its count");
    }
}
