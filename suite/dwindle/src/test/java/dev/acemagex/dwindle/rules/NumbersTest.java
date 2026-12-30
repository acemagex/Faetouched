package dev.acemagex.dwindle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The figures are those of reference/research/2026-12-27-truly-tiny/movement.js, worked out there on its own. */
class NumbersTest {

    private static final double SIXTEENTH = 1 / 16.0;
    /** As shipped. */
    private static final double TINY = 1 / 32.0;
    private static final double SCREEN = 16 / 9.0;
    private final Numbers n = Numbers.SHIPPED;

    @Test
    void atASixteenthAndBelowEachNumberIsAsItStandsInTheFile() {
        for (final double size : new double[] {SIXTEENTH, TINY, Num.SIZE.least()}) {
            assertEquals(0.125, n.walk(size), 1e-9);
            assertEquals(0.125, n.pace(size, false), 1e-9);
            assertEquals(0.25, n.pace(size, true), 1e-9);
            assertEquals(0.167, n.jump(size), 1e-9);
            assertEquals(0.25, n.gravity(size), 1e-9);
            assertEquals(0.0625, n.step(size), 1e-9);
            assertEquals(0.25, n.swim(size), 1e-9);
            assertEquals(1.0, 4.5 * n.reach(size), 1e-9);
            assertEquals(0.67, 3 * n.reachCreatures(size), 1e-9);
            assertEquals(0, n.falls(size), 1e-9);
            assertEquals(0.175, n.hopLifts(size), 1e-9);
            assertEquals(0.25, n.glide(size), 1e-9);
            assertEquals(0.25, n.fly(size), 1e-9);
            assertEquals(0.25, n.climb(size), 1e-9);
        }
        assertEquals(TINY, n.get(Num.SIZE));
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
            for (final double f : new double[] {of.walk(size), of.pace(size, true), of.jump(size), of.gravity(size), of.step(size), of.swim(size), of.reach(size), of.reachCreatures(size), of.falls(size),
                    of.glide(size), of.fly(size), of.climb(size)}) assertEquals(1, f);
            assertEquals(0.2, of.climbs(size, 0.2, 0.08));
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
        assertEquals(0.0058, n.near(SIXTEENTH, 70, SCREEN, 0.05), 1e-4);
        assertEquals(0.0045, n.near(SIXTEENTH, 90, SCREEN, 0.05), 1e-4);
        assertEquals(0.0033, n.near(SIXTEENTH, 110, SCREEN, 0.05), 1e-4);
        assertEquals(0.0029, n.near(TINY, 70, SCREEN, 0.05), 1e-4);
        assertEquals(0.0016, n.near(TINY, 110, SCREEN, 0.05), 1e-4);
        assertTrue(n.near(0.99, 70, SCREEN, 0.05) <= 0.05);
        // from behind: as the game has it at 70, and nearer at 110, where the corners would pass the feelers
        assertEquals(0.05 * TINY, n.behind(TINY, 70, SCREEN, 0.05), 1e-6);
        assertEquals(0.00183, n.behind(SIXTEENTH, 110, SCREEN, 0.05), 1e-5);
        assertEquals(0.00092, n.behind(TINY, 110, SCREEN, 0.05), 1e-5);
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

    /** What is left of the speed after the same tick's gravity is the share asked for, whatever pulls, and however fast another mod makes the climb. */
    @Test
    void aClimbKeepsItsShareUnderAnyGravity() {
        for (final double pull : new double[] {0.25, 0.0625, 1}) for (final double climb : new double[] {0.25, 0.5}) {
            final Numbers of = n.with(Num.GRAVITY, pull).with(Num.CLIMB, climb);
            final double gravity = 0.08 * of.gravity(TINY);
            for (final double own : new double[] {0.2, 0.25, 0.5}) assertEquals((own - 0.08) * climb, of.climbs(TINY, own, gravity) - gravity, 1e-9);
        }
    }

    /** The same speck, thrown up beside a small body: as many times the size as high as beside a normal one. */
    @Test
    void dustFliesAsHighAgainstTheBodyAtEveryPace() {
        for (final Pace pace : Pace.values()) for (final double size : new double[] {TINY, SIXTEENTH, 0.25, 0.8}) {
            final Numbers at = pace.in(n);
            final double speed = 0.2 * at.toss(size);
            final double gravity = 0.04 * at.gravity(size);
            assertEquals(size * 0.2 * 0.2 / 0.08, speed * speed / (2 * gravity), 1e-9, pace.key() + " " + size);
        }
        assertEquals(1, n.toss(1));
        assertEquals(1, n.toss(3));
    }

    /** At every pace: so many blocks a tick, times so many steps a block. */
    @Test
    void smallStepsKeepTheirTempoAtEveryPace() {
        for (final Pace pace : Pace.values()) for (final boolean sprints : new boolean[] {false, true}) {
            final Numbers at = pace.in(n);
            assertEquals(1.5, at.pace(TINY, sprints) * at.strides(TINY, sprints), 1e-9, pace.key());
        }
        assertEquals(1, n.strides(1, false));
        assertEquals(1, n.loud(1));
        assertEquals(1, n.pitch(2));
    }

    @Test
    void thePacesAreThoseOfTheStudyAndLeaveTheRestAlone() {
        assertEquals(n, Pace.BRISK.in(Pace.QUICK.in(Pace.STATELY.in(n))));
        final Numbers mine = n.with(Num.REACH, 2);
        assertEquals(2, Pace.STATELY.in(mine).get(Num.REACH));
        assertEquals(SIXTEENTH, Pace.STATELY.in(mine).walk(SIXTEENTH), 1e-9);
        assertEquals(Pace.QUICK, Pace.of("quick").orElseThrow());
    }
}
