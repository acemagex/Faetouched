package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Flight;
import dev.acemagex.instinct.way.Flight.Now;
import org.junit.jupiter.api.Test;

/** One who was thrown: when a wall hurts them, and when they are watched no more. */
class FlightTest {
    /** Thrown along x. */
    private static Flight thrown() {
        return new Flight(1.8, 0);
    }

    /** Goes so far in each tick, on the ground or not, and gives how it stands after the last. */
    private static Now fly(final Flight f, final boolean grounded, final boolean walled, final double... gone) {
        Now now = null;
        for (final double g : gone) {
            assertEquals(now == null ? Now.FLIES : now, Now.FLIES, () -> "it was over before tick " + (f.age() + 1));
            now = f.tick(g, 0, grounded, alongX -> walled);
        }
        return now;
    }

    @Test
    void aWallThatStopsThemHurts() {
        assertEquals(Now.STRUCK, fly(thrown(), false, true, 0, 0, 1.8, 1.6, 0.2));
        assertEquals(Now.STRUCK, fly(thrown(), false, true, 0, 0, 1.8, 1.0, 0, 0), "it stops them within a tick's way");
        assertEquals(Now.FLIES, fly(thrown(), false, false, 0, 0, 1.8, 1.6, 0.2), "there is no wall");
        assertEquals(Now.FLIES, fly(thrown(), false, true, 0, 0, 1.8, 1.6, 1.5), "they fly along it");
        assertEquals(Now.FLIES, fly(thrown(), false, true, 0, 0, 1.8, 0.9, 0.45, 0.4, 0.38, 0, 0), "that slow it is no blow");
    }

    @Test
    void whoeverLandsInTheOpenIsAtRest() {
        final Flight f = thrown();
        fly(f, false, false, 0, 0, 1.8, 1.6);
        assertEquals(Now.FLIES, fly(f, true, false, 0.9), "they slide");
        assertEquals(Now.FLIES, fly(f, true, false, 0.4), "a wall may have cut this step short");
        assertEquals(Now.RESTS, fly(f, true, false, 0.2));
    }

    @Test
    void aWallMayCutAStepShortBeforeItStopsThem() {
        assertEquals(Now.STRUCK, fly(thrown(), false, true, 0, 0, 1.1, 1.0, 0.45, 0, 0));
        assertEquals(Now.STRUCK, fly(thrown(), true, true, 0, 0, 1.1, 1.0, 0.45, 0, 0), "at its foot, on the ground");
        assertEquals(Now.RESTS, fly(thrown(), true, true, 0, 0, 1.0, 0.55, 0.3, 0.16), "they slide to rest before it");
    }

    /** As the game moves whoever flies: so far in a tick, then slowed by the air. */
    @Test
    void aWallHurtsHoweverFarOffItIs() {
        for (int far = 20; far <= 1300; far++) {
            final Flight f = new Flight(0, -1.8);
            Now now = Now.FLIES;
            double at = 0;
            for (double speed = 1.8; now == Now.FLIES; speed *= 0.91) {
                final double step = f.age() < 2 ? 0 : Math.min(speed, far / 100.0 - at);
                if (step == 0) speed = 1.8 / 0.91;
                at += step;
                final boolean there = far / 100.0 - at < 0.6;
                now = f.tick(0, -step, false, alongX -> there);
            }
            assertEquals(Now.STRUCK, now, far + " hundredths of a block off");
        }
    }

    /** A wall across x, met at a slant: it takes what goes into it, and they slide on along it. */
    @Test
    void aWallHurtsHoweverSlantedTheyMeetIt() {
        int struck = 0;
        for (int turn = 0; turn <= 80; turn += 5) {
            final double into = Math.cos(Math.toRadians(turn));
            final double along = Math.sin(Math.toRadians(turn));
            for (int far = 20; far <= 800; far += 5) {
                final Flight f = new Flight(1.8 * into, 1.8 * along);
                Now now = Now.FLIES;
                double at = 0;
                double hard = 0;
                boolean stopped = false;
                for (double speed = 1.8; now == Now.FLIES && f.age() < Flight.LASTS; speed *= 0.91) {
                    final double wants = stopped || f.age() < 2 ? 0 : speed * into;
                    final double step = Math.min(wants, far / 100.0 - at);
                    if (f.age() < 2) speed = 1.8 / 0.91;
                    if (step < wants) {
                        stopped = true;
                        hard = wants;
                    }
                    at += step;
                    final boolean there = far / 100.0 - at < 0.6;
                    now = f.tick(step, f.age() < 2 ? 0 : speed * along, false, alongX -> alongX && there);
                }
                final String of = turn + " degrees aslant, " + far + " hundredths of a block off, " + hard + " blocks a tick into it: ";
                if (hard > 0.5) assertEquals(Now.STRUCK, now, of);
                if (hard < 0.41) assertEquals(Now.FLIES, now, of);
                if (now == Now.STRUCK) struck++;
            }
        }
        assertTrue(struck > 1000, "only " + struck + " were struck");
    }

    @Test
    void whoeverIsPutElsewhereIsWatchedNoMore() {
        final Flight f = thrown();
        fly(f, false, true, 0, 0, 1.8, 1.6);
        assertEquals(Now.RESTS, f.tick(30, 4, false, alongX -> true));
    }

    /** A third of a second passes until their own game has word of it, and until then they count as standing. */
    @Test
    void whoeverLearnsOfItLateIsWatchedStill() {
        final Flight f = thrown();
        fly(f, true, false, 0, 0, 0, 0, 0, 0, 0);
        fly(f, false, false, 1.8, 1.6);
        assertEquals(Now.STRUCK, fly(f, false, true, 0, 0));
        assertEquals(Now.FLIES, fly(thrown(), true, true, 0, 0, 0.02, 0.1, 0.14, 0.05, 1.8, 1.6), "first they take a step of their own, with something close by");
        assertEquals(Now.FLIES, fly(thrown(), false, true, 0, 0, 0, 0, 4.05, 1.12, 1.0), "the first word brings three ticks at once");
    }

    /** They fly past something close by: what the next tick brings is what they went in both. */
    @Test
    void aTickWithoutWordOfThemIsNoStop() {
        assertEquals(Now.FLIES, fly(thrown(), false, true, 0, 0, 1.8, 0, 3.1, 1.3, 1.2), "one tick is silent");
        final Flight f = thrown();
        assertEquals(Now.FLIES, fly(f, false, false, 0, 0, 1.8, 0.8, 0, 0), "two are, and nothing is before them");
        assertEquals(Now.FLIES, fly(f, false, true, 2.1, 0.5), "that long a step was three, so the next is no stop");
        assertEquals(Now.STRUCK, fly(thrown(), false, true, 0, 0, 1.8, 0, 0.4), "less than half a block was left to the wall");
        assertEquals(Now.STRUCK, fly(thrown(), false, true, 0, 0, 1.8, 0, 0), "they are at the wall");
    }

    /** They are set down in the first two ticks: what moves them then is not the throw. */
    @Test
    void beingSetDownIsNoBlow() {
        assertEquals(Now.FLIES, fly(thrown(), false, true, 0.3, 0.3));
    }

    @Test
    void nobodyIsWatchedForEver() {
        final Flight f = thrown();
        for (int i = 0; i < Flight.LASTS; i++) assertEquals(Now.FLIES, f.tick(0, 0, true, alongX -> true));
        assertEquals(Now.RESTS, f.tick(0, 0, true, alongX -> true));
    }
}
