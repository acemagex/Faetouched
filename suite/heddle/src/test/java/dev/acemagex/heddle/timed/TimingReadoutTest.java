package dev.acemagex.heddle.timed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Beat;
import org.junit.jupiter.api.Test;

/**
 * B-138's timing readout, the parts a plain test reaches: when a beat falls on the client's clock, a press's offsets
 * from each moment and the line it prints, the running figures, and where the server's clock stands at a hit. The
 * frames, the sounds and the server's echo in a real game are the author's to see (suite/heddle/docs/timing-readout.md).
 */
class TimingReadoutTest {

    private static final long MS = 1_000_000L;
    private static final Beat TEMPO = new Beat(8, 2); // a beat every 400 ms, a window of 100 ms either side

    @Test
    void aBeatFallsWhereTheClockPutsIt() {
        final long start = 5_000 * MS;
        final BeatClock c = new BeatClock(TEMPO, 1, -1, start);
        c.advance(start + 1_000 * MS, false);
        assertEquals(start + 400 * MS, c.beatNanos(1, start + 1_000 * MS), "the first beat one period after the start");
        assertEquals(start + 1_200 * MS, c.beatNanos(3, start + 1_000 * MS), "a beat still to come");
        // the judged offset of a press is the press minus that beat
        final BeatClock.Judgement j = c.judge(start + 1_230 * MS);
        assertEquals(3, j.beat());
        assertEquals(30.0, j.offsetTicks() * 50, 1e-6);
    }

    @Test
    void aPauseDoesNotMoveTheBeatsAfterIt() {
        final long start = 0;
        final BeatClock c = new BeatClock(TEMPO, 1, -1, start);
        c.advance(300 * MS, false);
        c.advance(300 * MS, true);        // paused from 300 ms
        c.advance(2_300 * MS, false);     // 2 s of pause, not counted
        assertEquals(2_400 * MS, c.beatNanos(1, 2_300 * MS), "the first beat 100 ms of play after the pause ended");
    }

    @Test
    void aMomentJustBeforeTheLastAdvanceCountsBack() {
        // since B-138 a cue or sound shifted late reads the clock a little before its last advance, counted back
        final BeatClock c = new BeatClock(TEMPO, 1, -1, 0);
        c.advance(1_000 * MS, false);
        assertEquals(19.0, c.ticksAt(950 * MS), 1e-9, "50 ms before the advance is one tick back, not the advance's value");
    }

    @Test
    void aPressIsMeasuredFromEachMoment() {
        final long beat = 10_000 * MS;
        final TimingPress p = new TimingPress(37, true, beat + 18 * MS, beat, beat - 100 * MS, beat + 98 * MS, beat + 27 * MS,
                beat + 49 * MS, beat + 51 * MS, "accepted", 30, beat + 99 * MS);
        assertEquals(18, p.vsBeat(), 1e-9, "the press 18 ms after the beat");
        assertEquals(118, p.vsFrameStart(), 1e-9, "118 ms after the yellow frame began");
        assertEquals(-80, p.vsFrameEnd(), 1e-9, "80 ms before it ended");
        assertEquals(19, p.vsFrameMiddle(), 1e-9, "19 ms after its middle");
        assertEquals(-9, p.vsSound(), 1e-9, "9 ms before the sound was asked for: the sound came late");
        assertEquals(31, p.sentAfter(), 1e-9);
        assertEquals(33, p.receivedAfter(), 1e-9);
        assertEquals(81, p.brokeAfter(), 1e-9);
        assertEquals("b37 HIT | beat +18 | frame +19 (yellow +118..-80) | sound -9 | sent +31 | server +33 accepted (srv +30) | break +81", p.line());
        assertTrue(p.csvRow().startsWith("37,hit,18.0,19.0,118.0,-80.0,-9.0,31.0,33.0,\"accepted\",30.0,81.0"), p.csvRow());
        assertEquals(p.csvRow().split(",", -1).length, TimingPress.csvHeader().split(",").length, "a column for every header");
    }

    @Test
    void aMistimedPressLeavesTheClickOut() {
        final TimingPress p = new TimingPress(4, false, 300 * MS, 400 * MS, TimingPress.NONE, TimingPress.NONE, 410 * MS,
                TimingPress.NONE, TimingPress.NONE, null, Double.NaN, TimingPress.NONE);
        assertEquals("b4 MISS | beat -100 | frame - (yellow -..-) | sound -110", p.line());
        final TimingStats s = new TimingStats();
        p.addTo(s);
        assertEquals(1, s.moment("beat").count());
        assertEquals(0, s.moment("frame").count(), "a moment not seen adds nothing");
        assertEquals(0, s.moment("sent").count());
    }

    @Test
    void theRunningFiguresAreAMeanAndASpread() {
        final TimingStats s = new TimingStats();
        for (final double v : new double[] {10, 20, 30, 40}) s.add("beat", v);
        assertEquals(25, s.moment("beat").mean(), 1e-9);
        assertEquals(12.909944, s.moment("beat").spread(), 1e-6, "the sample standard deviation");
        s.add("sound", -5);
        assertEquals("beat +25+-13 (4)  sound -5+-0 (1)", s.summary());
        s.reset();
        assertEquals("no presses yet", s.summary());
        assertFalse(Double.isFinite(s.moment("beat").mean()));
    }

    @Test
    void theServerSaysWhereItsClockStoodAtAHit() {
        final BeatLedger l = new BeatLedger(TEMPO, 1, 0, 0, java.util.OptionalInt.empty(), 4, 0.5, 4);
        assertEquals(1.0, l.realOffsetTicks(2, 850 * MS), 1e-9, "beat 2 falls at 800 ms; 850 ms is a tick after it");
        final BeatLedger unknown = new BeatLedger(TEMPO, 1, 0, Long.MIN_VALUE, java.util.OptionalInt.empty(), 4, 0.5, 4);
        assertFalse(Double.isFinite(unknown.realOffsetTicks(2, 850 * MS)));
    }
}
