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
        final Forge f = new Forge();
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

    private static final int SHORT = Forge.SHAPING.burn().most() - 5;
}
