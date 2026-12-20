package dev.acemagex.heddle.timed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * B-138's calibration round, the part a plain test reaches: taps in, a lead out, slips dropped, a short or uneven
 * round refused. The round itself (the sound, the square, the taps from the attack key, the settings saved) is the
 * author's to run (suite/heddle/docs/timing-readout.md).
 */
class CalibrationTest {

    private static Calibration round(final double... taps) {
        final Calibration c = new Calibration();
        for (final double t : taps) c.add(t);
        return c;
    }

    @Test
    void aSteadyRoundGivesItsMean() {
        final Calibration.Result r = round(40, 45, 50, 35, 42, 48, 38, 44, 46, 41, 43, 47).result();
        assertTrue(r.accepted(), r.why());
        assertEquals(43, r.leadMs(), "the taps' mean, whole");
        assertEquals(12, r.kept());
        assertEquals(0, r.dropped());
    }

    @Test
    void aSlipIsDropped() {
        // twelve steady taps and two slips (a tap aimed at the wrong beat, a late double)
        final Calibration.Result r = round(20, 22, 18, 25, 21, 19, 23, 24, 17, 20, 22, 21, 190, -170).result();
        assertTrue(r.accepted(), r.why());
        assertEquals(2, r.dropped());
        assertEquals(21, r.leadMs(), "the slips moved nothing");
    }

    @Test
    void tooFewTapsAreRefused() {
        final Calibration.Result r = round(10, 12, 11).result();
        assertFalse(r.accepted());
        assertTrue(r.why().contains("at least " + Calibration.MIN_TAPS), r.why());
    }

    @Test
    void anUnevenRoundIsRefused() {
        // wide but with no slips by the robust rule: spread far over 60 ms
        final Calibration.Result r = round(-120, -80, -40, 0, 40, 80, 120, -100, -60, -20, 20, 60, 100, 140).result();
        assertFalse(r.accepted());
        assertTrue(r.why().startsWith("too uneven"), r.why());
    }

    @Test
    void theLeadStaysInTheSettingsRange() {
        final Calibration.Result r = round(300, 301, 299, 302, 298, 300, 301, 299, 300, 302, 298, 300).result();
        assertTrue(r.accepted(), r.why());
        assertEquals(Calibration.MAX_LEAD_MS, r.leadMs());
    }

    @Test
    void anEarlyPlayerGetsANegativeLead() {
        final Calibration.Result r = round(-30, -28, -32, -29, -31, -30, -27, -33, -30, -29, -31, -30).result();
        assertTrue(r.accepted(), r.why());
        assertEquals(-30, r.leadMs(), "drawn or played later, so early taps land on the beat");
    }
}
