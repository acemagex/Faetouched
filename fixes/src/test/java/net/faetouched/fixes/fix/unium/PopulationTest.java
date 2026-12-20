package net.faetouched.fixes.fix.unium;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PopulationTest {

    private static Population of(Object... keyHeight) {
        final Population p = new Population();
        for (int i = 0; i < keyHeight.length; i += 2) {
            p.add((String) keyHeight[i], (Integer) keyHeight[i + 1]);
        }
        return p;
    }

    @Test
    void theSameMixHasNoGapAndADisjointOneHasTheWholeGap() {
        final Population a = of("oak", 5, "oak", 6, "birch", 7, "birch", 8);
        final Population b = of("birch", 1, "oak", 2);
        assertEquals(0.0, Population.gap(a, b), 1e-9);
        assertEquals(1.0, Population.gap(a, of("spruce", 3)), 1e-9);
        // 3/4 oak against 1/4: half of |0.75-0.25| + |0.25-0.75| = 0.5
        assertEquals(0.5, Population.gap(of("oak", 1, "oak", 1, "oak", 1, "birch", 1), of("oak", 1, "birch", 1, "birch", 1, "birch", 1)), 1e-9);
        assertTrue(Double.isNaN(Population.gap(a, new Population())));
    }

    @Test
    void quantilesAreNearestRank() {
        final Population p = new Population();
        for (int h = 1; h <= 10; h++) {
            p.add("oak", h);
        }
        assertArrayEquals(new double[]{1, 3, 5, 8, 9}, p.quantiles(), 1e-9);
        assertEquals(5.5, p.meanHeight(), 1e-9);
    }

    @Test
    void aTallerSetShiftsUpAndTheGapIsItsSize() {
        final Population a = new Population();
        final Population b = new Population();
        for (int h = 1; h <= 10; h++) {
            a.add("oak", h);
            b.add("oak", h + 4);
        }
        assertEquals(4.0, Population.quantileShift(a, b), 1e-9);
        assertEquals(-4.0, Population.quantileShift(b, a), 1e-9);
        assertEquals(4.0, Population.quantileGap(a, b), 1e-9);
        assertEquals(0.0, Population.quantileGap(a, a), 1e-9);
    }

    @Test
    void perKeyListsCountsAndMeans() {
        final Population a = of("oak", 4, "oak", 6, "birch", 9);
        final Population b = of("oak", 8, "spruce", 2);
        assertEquals("{\"birch\":[1,0,9.000,null],\"oak\":[2,1,5.000,8.000],\"spruce\":[0,1,null,2.000]}",
                Population.perKey(a, b, 1));
        assertEquals("{\"oak\":[2,1,5.000,8.000]}", Population.perKey(a, b, 2));
    }
}
