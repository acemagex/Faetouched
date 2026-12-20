package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.7.0 (docs/api-sketch-0.7.md, 5.3 and 5.4): tracing's pure rules. */
class TracingTest {

    private static final List<List<Vec3>> LINE = List.of(List.of(new Vec3(0, 0, 0), new Vec3(1, 0, 0)));

    @Test
    void stationsEveryToleranceAndAtMostTheCap() {
        final Tracing.Layout l = Tracing.layout(LINE, 0.1);
        assertEquals(10, l.total());
        assertEquals(0, l.station(0, 0.05));
        assertEquals(9, l.station(0, 0.99));
        assertEquals(9, l.station(0, 5), "past the end: the last station");
        final Tracing.Layout huge = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(100, 0, 0))), 0.01);
        assertTrue(huge.total() <= Tracing.MAX_STATIONS, "capped: " + huge.total());
    }

    @Test
    void theNearestPointOnAPolyline() {
        final Tracing.Layout l = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(1, 0, 0), new Vec3(1, 1, 0))), 0.1);
        final Tracing.Nearest n = Tracing.nearest(l, new Vec3(1.05, 0.5, 0));
        assertEquals(0, n.path());
        assertEquals(1.5, n.along(), 1e-9);
        assertEquals(0.05, n.distance(), 1e-9);
    }

    @Test
    void consecutiveOnSamplesCoverWhatLiesBetweenAndAJumpDoesNot() {
        final Tracing.Layout l = Tracing.layout(LINE, 0.1);
        final BitSet covered = new BitSet();
        Tracing.Judged j = Tracing.judge(l, 0.1, null, new Vec3(0.05, 0.02, 0), covered);
        assertTrue(j.on());
        assertEquals(1, covered.cardinality(), "a single sample: its own station");
        j = Tracing.judge(l, 0.1, j.last(), new Vec3(0.45, -0.03, 0), covered);
        assertTrue(j.on());
        assertEquals(5, covered.cardinality(), "stations 0 to 4");
        final Tracing.Judged off = Tracing.judge(l, 0.1, j.last(), new Vec3(0.6, 0.3, 0), covered);
        assertFalse(off.on());
        assertEquals(null, off.last(), "an off sample breaks the run");
        final Tracing.Judged after = Tracing.judge(l, 0.1, off.last(), new Vec3(0.75, 0.0, 0), covered);
        assertTrue(after.on());
        assertEquals(6, covered.cardinality(), "after an off sample, an on sample covers only its own station (7), not 5 and 6");
        // a jump: the projections 0.45 apart along the path while the samples are... the same distance apart, so it joins;
        // a sample far along the path but reached by a short straight hop is a jump (a U-shaped path's two arms)
        final Tracing.Layout u = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(2, 0, 0), new Vec3(2, 0, 0.2), new Vec3(0, 0, 0.2))), 0.05);
        final BitSet c2 = new BitSet();
        final Tracing.Judged a = Tracing.judge(u, 0.05, null, new Vec3(0.1, 0, 0), c2);
        final Tracing.Judged b = Tracing.judge(u, 0.05, a.last(), new Vec3(0.1, 0, 0.2), c2);
        assertTrue(b.on());
        assertEquals(2, c2.cardinality(), "across the U's gap: only the two samples' own stations");
    }

    @Test
    void theScoreIsCoverageTimesAccuracy() {
        assertEquals(0.5 * 0.75, Tracing.score(0.5, 3, 4), 1e-12);
        assertEquals(0, Tracing.score(1, 0, 0));
    }

    @Test
    void shownPathsRoundTripWithinHalfAQuantum() {
        final Vec3 origin = new Vec3(100, 64, -200);
        final List<Vec3> path = List.of(new Vec3(100.123, 64.5, -199.9), new Vec3(163.9, 0.5, -263.9));
        final List<Vec3> back = Tracing.unquantise(Tracing.quantise(path, origin), origin);
        for (int i = 0; i < path.size(); i++) assertTrue(back.get(i).distanceTo(path.get(i)) < Math.sqrt(3) / (2.0 * Tracing.QUANT) + 1e-9);
    }
}
