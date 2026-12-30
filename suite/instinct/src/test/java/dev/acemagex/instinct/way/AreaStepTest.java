package dev.acemagex.instinct.way;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** Whether a step has to be looked at for the floor of an area is found out by two questions. They must never pass over one that leads through there. */
class AreaStepTest {
    @Test
    void whatIsTheSameForAStepIsSoAtEachPointOfIt() {
        final Random r = new Random(7);
        final int[] same = new int[2];
        int other = 0;
        for (int i = 0; i < 400; i++) {
            final int size = new Surface(0.5, 0.5, 24, null).heights().length;
            final int[] heights = new int[size];
            final int rough = 1 + r.nextInt(12);
            for (int k = 0; k < size; k++) heights[k] = 60 + (r.nextInt(4) == 0 ? -r.nextInt(rough) : 0);
            final boolean beneath = i % 2 == 0;
            final double deep = 1 + r.nextInt(12) / 2.0;
            final Area area = new Area(0.5, 60, 0.5, 24, beneath ? Double.NaN : deep, beneath ? deep : Double.NaN).on(new Surface(0.5, 0.5, 24, heights));
            final Surface.Hint hint = new Surface.Hint();
            for (int k = 0; k < 100; k++) {
                final double x = r.nextDouble() * 40 - 20;
                final double z = r.nextDouble() * 40 - 20;
                final double least = 60 - deep - rough / 2.0 + (r.nextInt(33) - 16) / 4.0;
                final double most = least + r.nextInt(9) / 4.0;
                if (!area.same(x, z, least, most, 1.5, hint)) {
                    other++;
                    continue;
                }
                final boolean lets = area.lets(x, least, z, 0, new Surface.Hint());
                same[lets ? 1 : 0]++;
                for (int n = 0; n < 24; n++) {
                    final double turn = r.nextDouble() * 2 * Math.PI;
                    final double far = r.nextDouble() * Math.sqrt(2);
                    final double y = n % 3 == 0 ? least : n % 3 == 1 ? most : least + r.nextDouble() * (most - least);
                    assertEquals(lets, area.lets(x + Math.cos(turn) * far, y, z + Math.sin(turn) * far, 0, hint), "land " + i + ", place " + k);
                }
            }
        }
        assertTrue(Math.min(other, Math.min(same[0], same[1])) > 1000, other + " to be looked at, never inside " + same[0] + ", always inside " + same[1]);
    }
}
