package dev.acemagex.instinct.way;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The edge of an area as it shows itself to an eye near it. */
class RimTest {
    private static final int TICKS = 4000;

    private static List<double[]> picked(final Area area, final double x, final double y, final double z) {
        final List<double[]> out = new ArrayList<>();
        final Random random = new Random(11);
        for (int i = 0; i < TICKS; i++) Rim.pick(area, x, y, z, 1, random, (px, py, pz) -> out.add(new double[] {px, py, pz, Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z))}));
        return out;
    }

    private static Area ball(final double radius) {
        return new Area(0.5, 60, 0.5, radius, Double.NaN, Double.NaN);
    }

    @Test
    void itIsOnTheSphereAndThinsOutWithDistance() {
        for (final double from : new double[] {-20, -3, 0, 6}) {
            final List<double[]> all = picked(ball(48), 48.5 + from, 60, 0.5);
            assertTrue(all.size() > 100, from + " blocks from the edge: " + all.size());
            for (final double[] p : all) {
                assertEquals(48, Math.sqrt((p[0] - 0.5) * (p[0] - 0.5) + (p[1] - 60) * (p[1] - 60) + (p[2] - 0.5) * (p[2] - 0.5)), 1e-6);
                assertTrue(p[3] < Rim.FAR);
            }
        }
        final List<double[]> all = picked(ball(48), 48.5, 60, 0.5);
        final double near = all.stream().filter(p -> p[3] < 12).count() / 144.0;
        final double far = all.stream().filter(p -> p[3] >= 12).count() / 432.0;
        assertTrue(near > 2.5 * far && far > 0, near + " near by, " + far + " farther off");
        for (int side = 0; side < 4; side++) { // all round the nearest point, not to one side of it
            final double up = side % 2 == 0 ? 1 : -1;
            final double along = side < 2 ? 1 : -1;
            final long there = all.stream().filter(p -> (p[1] - 60) * up > 0 && (p[2] - 0.5) * along > 0).count();
            assertTrue(there > all.size() / 5, "one quarter has " + there + " of " + all.size());
        }
    }

    @Test
    void aLargeAreaHasNoMoreOfItThanASmallOne() {
        for (final double radius : new double[] {16, 48, 200}) {
            final double each = picked(ball(radius), radius + 0.5, 60, 0.5).size() / (double) TICKS;
            assertTrue(each > 3 && each < 6, radius + " blocks: " + each + " a tick");
        }
    }

    @Test
    void whoIsFarFromTheEdgeSeesNone() {
        assertEquals(0, picked(ball(48), 0.5, 60, 0.5).size());
        assertEquals(0, picked(ball(48), 73, 60, 0.5).size());
        assertTrue(!picked(ball(8), 0.5, 60, 0.5).isEmpty(), "the middle of a small one");
    }

    @Test
    void thereIsNoneBeneathItsFloor() {
        final int[] flat = new int[new Surface(0.5, 0.5, 48, null).heights().length];
        Arrays.fill(flat, 60);
        final Area area = new Area(0.5, 60, 0.5, 48, 5, Double.NaN).on(new Surface(0.5, 0.5, 48, flat));
        final List<double[]> all = picked(area, 48.5, 61, 0.5);
        assertTrue(all.size() > 1000);
        assertTrue(all.stream().allMatch(p -> p[1] > 54.9), "the floor is at 55, and one is at " + all.stream().mapToDouble(p -> p[1]).min().orElse(0));
    }
}
