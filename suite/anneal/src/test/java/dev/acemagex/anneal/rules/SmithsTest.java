package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** Scripted smiths work the shipped blade: one who reads the colour, one who works at the edge of burning, and one who strikes at random. */
class SmithsTest {

    /** Puts the piece in, pulls until it is this hot, carries it over, strikes while it shows a working colour, and again. */
    private static Forge smith(final double draw, final int interval, final int carry) {
        return work(new Forge(), draw, interval, carry);
    }

    private static Forge work(final Forge f, final double draw, final int interval, final int carry) {
        for (int heat = 0; heat < 12 && !f.over(); heat++) {
            f.intoFire();
            for (int t = 0; t < 2000 && f.read().degrees() < draw && !f.over(); t++) {
                f.pull();
                f.wait(1);
            }
            f.outOfFire();
            f.wait(carry);
            while (!f.over() && f.band().works()) {
                f.strike();
                f.wait(interval);
            }
            f.wait(carry);
        }
        return f;
    }

    @Test
    void aCarefulSmithFinishesInTwoOrThreeHeatsAndForgesWell() {
        final Forge f = smith(1075, 8, 25);
        assertTrue(f.finished, "finished");
        assertTrue(f.piece.heats() >= 2 && f.piece.heats() <= 3, "in two or three heats, not " + f.piece.heats());
        assertEquals(0, f.piece.cracks());
        assertEquals(0, f.piece.burnt());
        assertTrue(f.forging() >= 0.85, "forged at " + f.forging());
    }

    /** Straight from the bloomery onto the anvil, the lump takes most of its blows in the furnace's own heat, and the blade after it is no worse for it. */
    @Test
    void aLumpIsHammeredCleanInOneHeatOfTheHearthAndGoesOnAsABlade() {
        final Forge f = Forge.lump(1080);
        f.wait(25);
        int gift = 0;
        while (!f.over() && f.band().works()) {
            assertTrue(f.strike().good());
            gift++;
            f.wait(8);
        }
        assertTrue(gift >= 3 && gift <= Forge.LUMP.blows(), gift + " blows in the furnace's heat");
        assertEquals(0, f.piece.heats());
        work(f, 1075, 8, 25);
        assertTrue(f.finished && f.piece.heats() <= 1 && f.piece.cracks() == 0, "clean after " + f.piece.heats() + " heats: " + f.piece);
        assertEquals(1, Forge.LUMP.score(f.piece), 1e-9, "a careful smith loses nothing here");
        f.goOn();
        work(f, 1075, 8, 25);
        assertTrue(f.finished && f.piece.heats() <= 3 && f.forging() >= 0.85, "forged at " + f.forging() + " after " + f.piece.heats() + " heats");
    }

    @Test
    void aBoldSmithAtTheEdgeOfBurningSavesAHeat() {
        final Forge bold = smith(1145, 6, 20);
        assertTrue(bold.finished);
        assertEquals(2, bold.piece.heats());
        assertTrue(bold.forging() > smith(1075, 8, 25).forging(), "the hotter heat pays");
    }

    @Test
    void strikingAtRandomDoesNotMakeAGoodBlade() {
        int good = 0;
        int lost = 0;
        final Random random = new Random(4);
        for (int run = 0; run < 200; run++) {
            final Forge f = new Forge();
            f.intoFire();
            for (int t = 0; t < 4000 && !f.over(); t++) {
                switch (random.nextInt(40)) {
                    case 0 -> {
                        if (f.inFire) f.outOfFire();
                        else f.intoFire();
                    }
                    case 1, 2, 3 -> {
                        if (f.inFire) f.pull();
                        else f.strike();
                    }
                    default -> { }
                }
                f.wait(1);
            }
            if (f.lost) lost++;
            if (f.lost && f.piece.doomed(Forge.IRON, Forge.SHAPING)) assertTrue(f.told >= 0 && f.now - 1 - f.told >= TIME, "run " + run + ": told at " + f.told + ", lost at " + f.now);
            if (f.finished && f.forging() >= 0.85) good++;
        }
        assertTrue(good <= 10, good + " of 200 made a good blade without looking");
        assertTrue(lost >= 100, "only " + lost + " of 200 lost the metal");
    }

    @Test
    void aSmithWhoNeverPullsLosesNothingAndStillFinishes() {
        final Forge f = new Forge();
        for (int heat = 0; heat < 20 && !f.over(); heat++) {
            f.intoFire();
            f.wait(1000);
            f.outOfFire();
            f.wait(20);
            while (!f.over() && f.band().works()) {
                f.strike();
                f.wait(10);
            }
        }
        assertTrue(f.finished && !f.lost);
        assertEquals(0, f.piece.burnt());
    }

    @Test
    void leavingAPieceInAHotFireBurnsItToTheLimitAndNoFurther() {
        final Forge f = new Forge();
        f.intoFire();
        // pulled hard, then the smith logs out
        for (int t = 0; t < 600; t++) {
            if (f.read().burnt() >= SHORT) break;
            f.pull();
            f.wait(1);
        }
        assertTrue(f.read().burnt() > 0, "it burns");
        f.wait(1_000_000);
        assertFalse(f.lost, "nobody did anything to it");
        f.outOfFire();
        assertFalse(f.piece.doomed(Forge.IRON, Forge.SHAPING));
        assertTrue(f.strike().good(), "it can still be worked");
    }

    /** Any number of pulls, any wait with hands off, then the bellows again with the key held down: how the metal goes, if it goes. */
    @Test
    void noPieceBurnsAwayBeforeItsSmithHadTheTimeToSaveIt() {
        int lost = 0;
        int untold = 0;
        for (int pulls = 1; pulls <= 40; pulls++) {
            for (int wait = 12; wait <= 300; wait += 3) {
                final Forge f = new Forge();
                f.intoFire();
                for (int i = 0; i < pulls && !f.over(); i++) {
                    f.pull();
                    f.wait(12);
                }
                f.wait(wait);
                if (!f.over() && f.told < 0 && f.read().doomed(Forge.IRON, Forge.SHAPING)) untold++;
                for (int i = 0; i < 40 && !f.over(); i++) {
                    f.pull();
                    if (!f.over()) f.wait(12);
                }
                if (!f.lost) continue;
                lost++;
                assertTrue(f.told >= 0 && f.now - f.told >= TIME, pulls + " pulls and a wait of " + wait + ": told at " + f.told + ", lost at " + f.now);
            }
        }
        assertTrue(lost > 1000 && untold > 50, "the test plays the danger: " + lost + " lost, " + untold + " at the limit with nothing said yet");
    }

    /** Pulls on without a look until the smith is told that the piece is at its limit. */
    private static Forge atTheLimit() {
        final Forge f = new Forge();
        f.intoFire();
        for (int t = 0; t < 2000 && f.told < 0; t++) {
            f.pull();
            f.wait(1);
        }
        assertTrue(!f.lost && f.told >= 0 && f.read().doomed(Forge.IRON, Forge.SHAPING), "at its limit, and its smith told");
        return f;
    }

    @Test
    void aSmithDeafToTheWarningsLosesItOnTheAnvilToo() {
        final Forge f = atTheLimit();
        while (f.now - f.told < TIME - 10) {
            f.pull();
            f.wait(1);
        }
        assertFalse(f.lost, "the bellows give the whole time too");
        f.outOfFire();
        f.wait(20);
        assertEquals(Piece.Blow.CRUMBLED, f.strike());
    }

    /** Whether a piece taken out now burns on to its limit before it cools under white. */
    private static boolean spentInTheHand(final Forge f) {
        final Piece is = f.read();
        return is.settled(Forge.IRON.cooling(is.degrees()), Forge.IRON, SHAPING, f.now + 500).spent(SHAPING);
    }

    /** Carried white, it comes to its limit in the hand: whoever lays it down is told so, and has the time from there. */
    @Test
    void aLimitReachedInTheHandIsToldAsThePieceIsLaidDown() {
        final Forge f = new Forge();
        f.intoFire();
        for (int t = 0; t < 2000 && !spentInTheHand(f); t++) {
            f.pull();
            f.wait(1);
        }
        f.outOfFire();
        f.until(() -> f.read().spent(SHAPING), "its limit in the hand");
        assertEquals(-1, f.told, "nobody could tell them on the way");
        f.intoFire();
        assertEquals(f.now, f.piece.told());
        for (int t = 0; t < TIME; t++) {
            f.pull();
            assertFalse(f.lost, "taken " + t + " ticks after the word");
            f.wait(1);
        }
    }

    @Test
    void aMomentUnderWhiteBuysNoTime() {
        final Forge f = atTheLimit();
        int rounds = 0;
        for (; rounds < 40 && !f.lost; rounds++) {
            f.outOfFire();
            f.until(() -> !f.band().burns(), "a colour under white");
            f.intoFire();
            for (int t = 0; t < TIME - 10 && !f.lost; t++) {
                f.pull();
                f.wait(1);
            }
        }
        assertTrue(f.lost, "kept at its limit for " + rounds + " rounds, never white for as long as the word gives");
        assertTrue(f.now - f.told >= TIME, "told at " + f.told + ", lost at " + f.now);
    }

    @Test
    void liftingItOutAndLayingItBackBuysNoTime() {
        final Forge f = atTheLimit();
        for (int t = 0; t < 600 && !f.lost; t++) {
            if (t % 50 == 0) {
                f.outOfFire();
                f.wait(1);
                f.intoFire();
            }
            f.pull();
            f.wait(1);
        }
        assertTrue(f.lost, "pulled for 600 ticks at its limit");
    }

    /** A piece that burnt to its limit with nobody at the bellows: carrying it over and striking it at once is never the end of it. */
    @Test
    void theFirstBlowOnAPieceThatBurntUnseenDoesNotTakeIt() {
        int white = 0;
        for (int pulls = 1; pulls <= 40; pulls++) {
            for (int wait = 12; wait <= 300; wait += 3) {
                final Forge f = new Forge();
                f.intoFire();
                for (int i = 0; i < pulls && !f.over(); i++) {
                    f.pull();
                    f.wait(12);
                }
                f.wait(wait);
                if (f.over() || f.told >= 0 || !f.read().doomed(Forge.IRON, Forge.SHAPING)) continue;
                f.outOfFire();
                f.wait(10);
                if (f.read().doomed(Forge.IRON, Forge.SHAPING)) white++;
                assertTrue(f.strike().good(), pulls + " pulls and a wait of " + wait);
            }
        }
        assertTrue(white >= 10, "only " + white + " were still burning on the anvil");
    }

    private static final Shaping SHAPING = Forge.SHAPING;
    private static final int TIME = Forge.SHAPING.burn().most() - Forge.SHAPING.burn().warn();
    private static final int SHORT = Forge.SHAPING.burn().most() - 5;
}
