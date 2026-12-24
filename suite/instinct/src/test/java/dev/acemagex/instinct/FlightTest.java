package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.instinct.way.Flight;
import dev.acemagex.instinct.way.Flight.Now;
import org.junit.jupiter.api.Test;

/** One who was thrown: when a wall hurts them, and when they are watched no more. */
class FlightTest {
    /** Goes so far in each tick, on the ground or not, and gives how it stands after the last. */
    private static Now fly(final Flight f, final boolean grounded, final boolean walled, final double... gone) {
        Now now = null;
        for (final double g : gone) {
            assertEquals(now == null ? Now.FLIES : now, Now.FLIES, "it was over before tick " + (f.age() + 1));
            now = f.tick(g, grounded, () -> walled);
        }
        return now;
    }

    @Test
    void aWallThatStopsThemHurts() {
        assertEquals(Now.STRUCK, fly(new Flight(), false, true, 0, 0, 1.8, 1.6, 0.2));
        assertEquals(Now.STRUCK, fly(new Flight(), false, true, 0, 0, 1.8, 1.0, 0), "it stops them within a tick's way");
        assertEquals(Now.FLIES, fly(new Flight(), false, false, 0, 0, 1.8, 1.6, 0.2), "there is no wall");
        assertEquals(Now.FLIES, fly(new Flight(), false, true, 0, 0, 1.8, 1.6, 1.5), "they fly along it");
        assertEquals(Now.FLIES, fly(new Flight(), false, true, 0, 0, 0.4, 0.4, 0), "that slow it is no blow");
    }

    @Test
    void whoeverLandsInTheOpenIsAtRest() {
        final Flight f = new Flight();
        fly(f, false, false, 0, 0, 1.8, 1.6);
        assertEquals(Now.FLIES, fly(f, true, false, 0.9), "they slide");
        assertEquals(Now.FLIES, fly(f, true, false, 0.4), "a wall may have cut this step short");
        assertEquals(Now.RESTS, fly(f, true, false, 0.2));
    }

    @Test
    void aWallMayCutAStepShortBeforeItStopsThem() {
        assertEquals(Now.STRUCK, fly(new Flight(), false, true, 0, 0, 1.1, 1.0, 0.45, 0));
        assertEquals(Now.STRUCK, fly(new Flight(), true, true, 0, 0, 1.1, 1.0, 0.45, 0), "at its foot, on the ground");
        assertEquals(Now.RESTS, fly(new Flight(), true, true, 0, 0, 1.0, 0.55, 0.3, 0.16), "they slide to rest before it");
    }

    /** As the game moves whoever flies: so far in a tick, then slowed by the air. */
    @Test
    void aWallHurtsHoweverFarOffItIs() {
        for (int far = 200; far <= 1300; far++) {
            final Flight f = new Flight();
            Now now = Now.FLIES;
            double at = 0;
            for (double speed = 1.8; now == Now.FLIES; speed *= 0.91) {
                final double step = f.age() < 2 ? 0 : Math.min(speed, far / 100.0 - at);
                if (step == 0) speed = 1.8 / 0.91;
                at += step;
                final boolean there = far / 100.0 - at < 0.6;
                now = f.tick(step, false, () -> there);
            }
            assertEquals(Now.STRUCK, now, far + " hundredths of a block off");
        }
    }

    /** A third of a second passes until their own game has word of it, and until then they count as standing. */
    @Test
    void whoeverLearnsOfItLateIsWatchedStill() {
        final Flight f = new Flight();
        fly(f, true, false, 0, 0, 0, 0, 0, 0, 0);
        fly(f, false, false, 1.8, 1.6);
        assertEquals(Now.STRUCK, fly(f, false, true, 0));
    }

    @Test
    void aTickWithoutWordOfThemIsNoStop() {
        final Flight f = new Flight();
        assertEquals(Now.FLIES, fly(f, false, false, 0, 0, 1.8, 0), "nothing is before them");
        assertEquals(Now.STRUCK, fly(f, false, true, 0.4), "less than half a block was left to the wall");
    }

    /** They are set down in the first two ticks: what moves them then is not the throw. */
    @Test
    void beingSetDownIsNoBlow() {
        assertEquals(Now.FLIES, fly(new Flight(), false, true, 1.8, 0));
    }

    @Test
    void nobodyIsWatchedForEver() {
        final Flight f = new Flight();
        for (int i = 0; i < Flight.LASTS; i++) assertEquals(Now.FLIES, f.tick(0, true, () -> true));
        assertEquals(Now.RESTS, f.tick(0, true, () -> true));
    }
}
