package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class LeanTest {

    private static final int SIDE = 400;

    /** A forest of a tree on every block of a square: neighbours all, the hardest case for a figure made from the place. */
    private static Lean tree(final int i) {
        return Lean.at(new BlockPos(i % SIDE - SIDE / 2, 64, i / SIDE - SIDE / 2));
    }

    /** Every tree in every world would lean another way if these changed. */
    @Test
    void theLeanOfAPlaceNeverChanges() {
        final Lean lean = Lean.at(new BlockPos(100, 70, -200));
        assertEquals(lean, Lean.at(new BlockPos(100, 70, -200)));
        final long key = new BlockPos(100, 70, -200).asLong();
        assertEquals(7 * Math.pow(figure(key, 1), 2), lean.degrees(), 1e-12);
        assertEquals(StrictMath.sin(2 * Math.PI * figure(key, 2)), lean.east(), 1e-12);
        assertEquals(-StrictMath.cos(2 * Math.PI * figure(key, 2)), lean.south(), 1e-12);
    }

    /** The nth figure of the JDK's own generator of this kind, which starts from the same seed. */
    private static double figure(final long seed, final int nth) {
        final java.util.SplittableRandom random = new java.util.SplittableRandom(seed);
        double out = 0;
        for (int i = 0; i < nth; i++) out = (random.nextLong() >>> 11) * 0x1.0p-53;
        return out;
    }

    @Test
    void asManyLeanMuchAsTheDesignSays() {
        final int[] bands = new int[4];
        final int all = SIDE * SIDE;
        for (int i = 0; i < all; i++) {
            final double degrees = tree(i).degrees();
            assertTrue(degrees >= 0 && degrees < Lean.MOST);
            bands[degrees < 1 ? 0 : degrees < 3 ? 1 : degrees < 5 ? 2 : 3]++;
        }
        assertEquals(0.378, bands[0] / (double) all, 0.01);
        assertEquals(0.277, bands[1] / (double) all, 0.01);
        assertEquals(0.191, bands[2] / (double) all, 0.01);
        assertEquals(0.155, bands[3] / (double) all, 0.01);
    }

    @Test
    void everyWayIsAsCommon() {
        final Map<Direction, Integer> ways = new EnumMap<>(Direction.class);
        final int[] points = new int[8];
        for (int i = 0; i < SIDE * SIDE; i++) {
            final Lean lean = tree(i);
            assertEquals(1, Math.hypot(lean.east(), lean.south()), 1e-12);
            ways.merge(lean.toward(), 1, Integer::sum);
            points[lean.point()]++;
        }
        assertEquals(4, ways.size());
        ways.values().forEach(n -> assertEquals(0.25, n / (double) (SIDE * SIDE), 0.01));
        for (final int n : points) assertEquals(0.125, n / (double) (SIDE * SIDE), 0.01);
    }

    /** A tree's lean says nothing about its neighbour's: the two go together no more than chance has it. */
    @Test
    void neighboursLeanEachItsOwnWay() {
        double together = 0;
        int pairs = 0;
        for (int i = 0; i + 1 < SIDE * SIDE; i++) {
            final Lean a = tree(i);
            final Lean b = tree(i + 1);
            together += a.east() * b.east() + a.south() * b.south();
            pairs++;
        }
        assertEquals(0, together / pairs, 0.01);
    }

    @Test
    void theWaysAndThePointsAgree() {
        assertEquals(Direction.NORTH, new Lean(3, 0.1, -0.99).toward());
        assertEquals(Direction.EAST, new Lean(3, 0.99, -0.1).toward());
        assertEquals(Direction.SOUTH, new Lean(3, -0.1, 0.99).toward());
        assertEquals(Direction.WEST, new Lean(3, -0.99, 0.1).toward());
        assertEquals(0, new Lean(3, 0, -1).point());
        assertEquals(1, new Lean(3, Math.sqrt(0.5), -Math.sqrt(0.5)).point());
        assertEquals(2, new Lean(3, 1, 0).point());
        assertEquals(4, new Lean(3, 0, 1).point());
        assertEquals(6, new Lean(3, -1, 0).point());
        assertEquals(7, new Lean(3, -Math.sqrt(0.5), -Math.sqrt(0.5)).point());
    }
}
