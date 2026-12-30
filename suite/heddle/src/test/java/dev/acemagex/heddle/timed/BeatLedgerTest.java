package dev.acemagex.heddle.timed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.BeatResult;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * The server's ledger of a timed input's run (suite/heddle/docs/timed-input.md), with no game: the beat due on the clock
 * (the first one period after the start), the bucket over real time (bunched hits after a stall, then refusal; slack
 * 0, 0.5 and 1), rising beat numbers never far ahead, offsets inside the window, results kept by the server (HIT,
 * MISTIMED, NOT_PLAYED after the grace, a late report changing nothing), a counted run's end and a restart's numbers.
 */
class BeatLedgerTest {

    private static final Beat BEAT = new Beat(8, 2);
    private static final long MS = 1_000_000L;

    /** Started at clock 1000: beat 0 falls at 1008, beat 1 at 1016, and so on. */
    private static BeatLedger ledger(final OptionalInt count, final int burst, final double slack) {
        return new BeatLedger(BEAT, 0, 1000, count, burst, slack, 20);
    }

    /**
     * H9 (0.9.0): on a slow server the player's clock falls behind real time, and before 0.9.0 a perfect player's hits were
     * refused as "beyond the next beat" (the lag row H21: 12 of 60 at 18 ticks a second). With the run's real start known,
     * the next beat is counted on real time too: a hit the client timed by real time is taken, one beyond real time's next
     * beat is still refused, and without a real start the clock alone decides, as before.
     */
    @Test
    void aSlowServerTakesHitsTimedOnRealTime() {
        final long start = 5_000 * MS;
        // beat 8 ticks = 400 ms; after 10 beats of real time (4.0 s) a server at 18 ticks a second has run only 72 ticks (9 beats)
        final BeatLedger slow = new BeatLedger(BEAT, 0, 1000, start, OptionalInt.empty(), 100, 1.0, 20);
        final long realNow = start + 4_000 * MS + 50 * MS;          // just after beat 9 by real time (beats 0..9 have fallen)
        final long clockNow = 1000 + 72;                             // the player's clock is at beat 8
        assertEquals(8, slow.currentBeat(clockNow));
        assertEquals(9, slow.currentBeatReal(realNow));
        assertEquals(null, slow.hit(10, 0, clockNow, realNow), "beat 10 is the next by real time: taken, though two ahead of the clock");
        assertEquals(BeatLedger.RUNS_AHEAD, slow.hit(11, 0, clockNow, realNow), "beat 11 is beyond real time's next beat: refused");
        final BeatLedger noReal = ledger(OptionalInt.empty(), 100, 1.0);
        assertEquals(BeatLedger.RUNS_AHEAD, noReal.hit(10, 0, clockNow, realNow), "with no real start, the clock alone decides, as in 0.8.0");
        assertEquals(-1, noReal.currentBeatReal(realNow));
        assertEquals(-1, slow.currentBeatReal(start - 1), "before the start");
    }

    @Test
    void theFirstBeatFallsOnePeriodAfterTheStart() {
        final BeatLedger l = ledger(OptionalInt.empty(), 3, 0.5);
        assertEquals(-1, l.currentBeat(999));
        assertEquals(-1, l.currentBeat(1000));
        assertEquals(-1, l.currentBeat(1007));
        assertEquals(0, l.currentBeat(1008));
        assertEquals(1, l.currentBeat(1016));
    }

    @Test
    void hitsRiseAndNeverRunAhead() {
        final BeatLedger l = ledger(OptionalInt.empty(), 3, 0.5);
        assertNull(l.hit(0, -0.5, 1007, 0), "early for beat 0, one beat ahead of the server's count");
        assertEquals("not above the last accepted beat", l.hit(0, 0.5, 1008, 400 * MS));
        assertNull(l.hit(1, -1, 1015, 800 * MS));
        assertEquals(BeatLedger.RUNS_AHEAD, l.hit(5, 0, 1016, 1600 * MS));
    }

    @Test
    void anOffsetOutsideTheWindowOrNotANumberIsRefused() {
        final BeatLedger l = ledger(OptionalInt.empty(), 3, 0.5);
        assertEquals("not inside the window", l.hit(0, 3.0, 1008, 0));
        assertEquals("not inside the window", l.hit(0, Double.NaN, 1008, 0));
        assertNull(l.hit(0, 2.0, 1008, 0), "the window's edge is inside");
    }

    @Test
    void aStallsBunchedHitsLandThenTheBucketRefuses() {
        final BeatLedger l = ledger(OptionalInt.empty(), 3, 0.5);
        // the server stalled; hits for beats 2, 3, 4 arrive in the same moment, at clock 1040 (beat 4 due)
        assertNull(l.hit(2, 0, 1040, 0));
        assertNull(l.hit(3, 0, 1040, 0));
        assertNull(l.hit(4, 0, 1040, 0));
        assertEquals("too fast for the beat", l.hit(5, 0, 1040, 0), "a fourth at once is refused");
        // refill: one per 8 ticks * 50 ms * 0.5 = 200 ms of real time
        assertNull(l.hit(5, 0, 1041, 200 * MS));
    }

    @Test
    void slackZeroHoldsHitsToTheBeatsPace() {
        final BeatLedger l = ledger(OptionalInt.empty(), 1, 0.0);
        assertNull(l.hit(0, 0, 1008, 0));
        assertEquals("too fast for the beat", l.hit(1, 0, 1016, 200 * MS), "half a period of real time is too soon");
        assertNull(l.hit(1, 0, 1016, 400 * MS), "a whole period (8 ticks * 50 ms) refills one");
    }

    @Test
    void slackOneHasNoBound() {
        final BeatLedger l = ledger(OptionalInt.empty(), 1, 1.0);
        assertNull(l.hit(0, 0, 1008, 0));
        assertNull(l.hit(1, 0, 1016, 0));
        assertNull(l.hit(2, 0, 1024, 0));
    }

    @Test
    void theServerKeepsEveryResult() {
        final BeatLedger l = ledger(OptionalInt.empty(), 3, 0.5);
        l.hit(0, 0.25, 1008, 0);
        l.mistimed(1, 3.0, 1008, 0);
        l.mistimed(0, 1.0, 1008, 0);                             // a beat already hit stays a hit
        assertTrue(l.resolve(1029).isEmpty(), "beat 0 (1008) waits for its window and grace, to 1030");
        final List<BeatResult> r = l.resolve(1046);              // beats 0 (1030), 1 (1038) and 2 (1046); 3 waits to 1054
        assertEquals(3, r.size());
        assertEquals(BeatResult.Kind.HIT, r.get(0).kind());
        assertEquals(0.25, r.get(0).offsetTicks().getAsDouble(), 1e-9);
        assertEquals(BeatResult.Kind.MISTIMED, r.get(1).kind());
        assertEquals(BeatResult.Kind.NOT_PLAYED, r.get(2).kind());
        assertEquals("already resolved", l.hit(2, 0, 1046, 400 * MS));
        l.mistimed(2, 1.0, 1046, 400 * MS);                      // a late report for a resolved beat
        final List<BeatResult> later = l.resolve(1100);
        assertEquals(3, later.get(0).beat(), "beat 2 is not resolved a second time");
        assertTrue(later.stream().noneMatch(b -> b.kind() == BeatResult.Kind.MISTIMED), "and the late report went nowhere");
    }

    @Test
    void aCountedRunEndsByItselfAndDrainsTheRest() {
        final BeatLedger l = ledger(OptionalInt.of(3), 3, 0.5);   // beats 0, 1, 2 at 1008, 1016, 1024
        assertFalse(l.countedOut(1045));
        assertTrue(l.countedOut(1046), "start + 3 periods + window + grace: 1000 + 24 + 2 + 20");
        l.hit(1, 0, 1016, 0);
        final List<BeatResult> rest = l.drain(1046);
        assertEquals(3, rest.size());
        assertEquals(BeatResult.Kind.HIT, rest.get(1).kind());
        assertEquals("not a beat of this run", l.hit(3, 0, 1050, 0));
    }

    @Test
    void aRestartContinuesTheNumbersAndTheCount() {
        final BeatLedger l = ledger(OptionalInt.of(10), 3, 0.5);
        assertEquals(OptionalInt.of(8), l.beatsLeft(1016));      // beats 0 and 1 have fallen
        assertEquals(2, l.nextFirstBeat(1016));
        final BeatLedger next = new BeatLedger(BEAT, l.nextFirstBeat(1016), 2000, l.beatsLeft(1016), 3, 0.5, 20);
        assertEquals(9, next.lastBeat());
        assertEquals(1, next.currentBeat(2000), "the new run's first beat (2) falls one period after its start");
        assertEquals(OptionalInt.empty(), ledger(OptionalInt.empty(), 3, 0.5).beatsLeft(5000));
    }

    /** A mistimed press is bound as a hit is: a client may not fill the ledger with beats that are far from due. */
    @Test
    void aMistimedPressNeverRunsAhead() {
        final BeatLedger l = ledger(OptionalInt.empty(), 3, 0.5);
        for (long b = 2; b < 1_000; b++) l.mistimed(b, 3.0, 1008, 0);   // beat 0 is due: beat 1 is the furthest one taken
        l.mistimed(1, 3.0, 1008, 0);
        final List<BeatResult> r = l.resolve(1000 + 8 * 12);
        assertEquals(BeatResult.Kind.MISTIMED, r.get(1).kind(), "the next beat is taken");
        assertTrue(r.stream().skip(2).allMatch(b -> b.kind() == BeatResult.Kind.NOT_PLAYED), "none beyond it was kept: " + r);
    }

    /** A hit taken just before its beat is due is played: a pause or an end reports it, and the next run starts after it. */
    @Test
    void anEarlyHitIsCountedAtAPauseAndNotPlayedAgain() {
        final BeatLedger l = ledger(OptionalInt.of(10), 3, 0.5);
        assertNull(l.hit(0, 0, 1008, 0));
        assertNull(l.hit(1, -1, 1015, 400 * MS), "a tick before beat 1 (1016)");
        assertEquals(OptionalInt.of(8), l.beatsLeft(1015), "beats 0 and 1 are played");
        assertEquals(2, l.nextFirstBeat(1015), "a run started again does not ask for beat 1 a second time");
        final List<BeatResult> r = l.drain(1015);
        assertEquals(List.of(BeatResult.Kind.HIT, BeatResult.Kind.HIT), r.stream().map(BeatResult::kind).toList(), "the pause reports the early hit");
    }
}
