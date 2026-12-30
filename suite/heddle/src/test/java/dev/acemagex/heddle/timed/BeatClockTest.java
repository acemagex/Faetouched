package dev.acemagex.heddle.timed;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Beat;
import org.junit.jupiter.api.Test;

/**
 * The client's clock of a timed input's run (suite/heddle/docs/timed-input.md), with no game: the first beat one period
 * after the start, the press judged from its own time (not the tick), a beat spent by every judged press, a press
 * before the first beat not a strike, numbers continuing after a restart, the clock standing still while the game is
 * paused, and a counted run's end.
 */
class BeatClockTest {

    private static final Beat BEAT = new Beat(8, 2);       // 400 ms a beat, 100 ms window either side
    private static final long MS = 1_000_000L;

    @Test
    void aPressIsJudgedFromItsOwnTime() {
        final BeatClock c = new BeatClock(BEAT, 0, -1, 0);
        c.advance(350 * MS, false);
        final BeatClock.Judgement j = c.judge(380 * MS);             // 20 ms early for beat 0 (at 400 ms): -0.4 ticks
        assertEquals(0, j.beat());
        assertTrue(j.hit());
        assertEquals(-0.4, j.offsetTicks(), 1e-9);
    }

    @Test
    void outsideTheWindowIsMistimedAndSpendsTheBeat() {
        final BeatClock c = new BeatClock(BEAT, 0, -1, 0);
        final BeatClock.Judgement miss = c.judge(250 * MS);          // 150 ms before beat 0: outside the 100 ms window
        assertEquals(0, miss.beat());
        assertFalse(miss.hit());
        final BeatClock.Judgement again = c.judge(400 * MS);         // on the beat, but beat 0 is spent
        assertEquals(0, again.beat());
        assertFalse(again.hit());
        assertTrue(c.judge(800 * MS).hit(), "beat 1 is fresh");
    }

    @Test
    void aPressBeforeTheFirstBeatIsNotAStrike() {
        final BeatClock c = new BeatClock(BEAT, 0, -1, 0);
        assertNull(c.judge(100 * MS), "nearer the start than beat 0");
        assertTrue(c.judge(400 * MS).hit(), "and it spent nothing");
    }

    @Test
    void numbersContinueFromTheFirstBeat() {
        final BeatClock c = new BeatClock(BEAT, 12, -1, 1000 * MS);
        assertEquals(12, c.judge(1400 * MS).beat());
        assertEquals(11.5, c.phaseAt(1200 * MS), 1e-9);
    }

    @Test
    void thePausedGameStopsTheClock() {
        final BeatClock c = new BeatClock(BEAT, 0, -1, 0);
        c.advance(200 * MS, true);                                    // paused from 200 ms
        c.advance(5200 * MS, false);                                  // five seconds later, unpaused
        assertEquals(-0.5, c.phaseAt(5200 * MS), 1e-9);
        assertEquals(0.0, c.phaseAt(5400 * MS), 1e-9);
    }

    @Test
    void beatsPassInOrderAndACountedRunStops() {
        final BeatClock c = new BeatClock(BEAT, 0, 3, 0);             // beats 0, 1, 2 at 400, 800, 1200 ms
        assertArrayEquals(new long[0], c.passed(10 * MS), "no beat at the start");
        assertArrayEquals(new long[] {0}, c.passed(400 * MS));
        assertArrayEquals(new long[] {1, 2}, c.passed(1300 * MS));
        assertArrayEquals(new long[0], c.passed(5000 * MS), "no beat past the last");
        assertNull(new BeatClock(BEAT, 0, 3, 0).judge(1600 * MS), "a press aimed at beat 3 is not a strike");
    }
}
