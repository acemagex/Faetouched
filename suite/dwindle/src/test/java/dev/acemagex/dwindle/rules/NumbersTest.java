package dev.acemagex.dwindle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The figures are those of reference/research/2026-12-27-truly-tiny/movement.js, worked out there on its own. */
class NumbersTest {

    private static final double TINY = 1 / 16.0;
    private static final double SCREEN = 16 / 9.0;
    private final Numbers n = Numbers.SHIPPED;

    @Test
    void atASixteenthEachNumberIsAsItStandsInTheFile() {
        assertEquals(0.125, n.walk(TINY), 1e-9);
        assertEquals(0.125, n.pace(TINY, false), 1e-9);
        assertEquals(0.25, n.pace(TINY, true), 1e-9);
        assertEquals(0.167, n.jump(TINY), 1e-9);
        assertEquals(0.25, n.gravity(TINY), 1e-9);
        assertEquals(0.0625, n.step(TINY), 1e-9);
        assertEquals(0.25, n.swim(TINY), 1e-9);
        assertEquals(1.0, 4.5 * n.reach(TINY), 1e-9);
        assertEquals(0.67, 3 * n.reachCreatures(TINY), 1e-9);
        assertEquals(0, n.falls(TINY), 1e-9);
        assertEquals(0.175, n.hopLifts(TINY), 1e-9);
    }

    @Test
    void atAnEighthTheyFollowBySamePower() {
        assertEquals(0.9076 / 4.3172, n.walk(0.125), 1e-3);
        assertEquals(1.9843 / 5.6123, n.pace(0.125, true), 1e-3);
        assertEquals(1 / 15.0, n.falls(0.125), 1e-9);
    }

    /** Whoever isn't small notices nothing of this mod, whatever the numbers say and however large they are. */
    @Test
    void aNormalBodyOrALargerOneKeepsTheGamesNumbers() {
        Numbers odd = n;
        for (final Num num : Num.values()) odd = odd.with(num, num.least());
        for (final Numbers of : new Numbers[] {n, odd}) for (final double size : new double[] {1, 1.0001, 3, 16}) {
            for (final double f : new double[] {of.walk(size), of.pace(size, true), of.jump(size), of.gravity(size), of.step(size), of.swim(size), of.reach(size), of.reachCreatures(size), of.falls(size)}) assertEquals(1, f);
            assertEquals(0.3, of.hop(size, 0.08));
            for (final double view : new double[] {30, 70, 110, 140}) assertEquals(0.05, of.near(size, view, 21 / 9.0, 0.05));
        }
    }

    @Test
    void whatIsNotAllowedIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> n.with(Num.GRAVITY, 0));
        assertThrows(IllegalArgumentException.class, () -> n.with(Num.NEAR, 1));
        assertThrows(IllegalArgumentException.class, () -> n.with(Num.WALK, Double.NaN));
        for (final Num num : Num.values()) assertTrue(num.allows(num.shipped()), num.key());
        // what comes over the network is held to the same
        final double[] sent = n.values();
        sent[Num.NEAR.ordinal()] = 0;
        assertEquals(n, Numbers.of(sent, false));
        assertEquals(n, Numbers.of(new double[0], false));
        assertFalse(n.equals(n.with(true)));
        assertEquals(n.with(Num.HOP, 0.2), Numbers.of(n.with(Num.HOP, 0.2).values(), false));
    }

    @Test
    void theCameraStopsShortOfACeilingInThePicturesCorner() {
        assertEquals(0.0058, n.near(TINY, 70, SCREEN, 0.05), 1e-4);
        assertEquals(0.0045, n.near(TINY, 90, SCREEN, 0.05), 1e-4);
        assertEquals(0.0033, n.near(TINY, 110, SCREEN, 0.05), 1e-4);
        assertTrue(n.near(0.99, 70, SCREEN, 0.05) <= 0.05);
        // from behind: as the game has it at 70, and nearer at 110, where the corners would pass the feelers
        assertEquals(0.05 * TINY, n.behind(TINY, 70, SCREEN, 0.05), 1e-6);
        assertEquals(0.00183, n.behind(TINY, 110, SCREEN, 0.05), 1e-5);
        assertEquals(0.05, n.behind(1, 110, SCREEN, 0.05));
    }

    /** A pond's rim is 0.111 above its water: the hop must lift over it at every pace, and never throw. */
    @Test
    void theHopLiftsAsHighAtEveryPace() {
        for (final Pace pace : Pace.values()) {
            final Numbers at = pace.in(n);
            final double gravity = 0.08 * at.gravity(TINY);
            assertEquals(0.175, Numbers.lift(at.hop(TINY, gravity), gravity), 1e-3, pace.key());
        }
        assertEquals(0.7003, Numbers.lift(0.3, 0.08), 1e-4);
        assertEquals(0.12, Numbers.lift(n.with(Num.HOP, 0.12).hop(TINY, 0.02), 0.02), 1e-3);
    }

    @Test
    void thePacesAreThoseOfTheStudyAndLeaveTheRestAlone() {
        assertEquals(n, Pace.BRISK.in(Pace.QUICK.in(Pace.STATELY.in(n))));
        final Numbers mine = n.with(Num.REACH, 2);
        assertEquals(2, Pace.STATELY.in(mine).get(Num.REACH));
        assertEquals(TINY, Pace.STATELY.in(mine).walk(TINY), 1e-9);
        assertEquals(Pace.QUICK, Pace.of("quick").orElseThrow());
    }
}
