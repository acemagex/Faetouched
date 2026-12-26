package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Cover;
import org.junit.jupiter.api.Test;

/** An eye stands at 0, 0 and looks east; one on two legs stands before it, and somebody small behind that one. */
class CoverTest {
    private static final double EYE = 1.62;
    private static final Cover.Front LEGS = new Cover.Front(0.25, 0.625);

    private static Cover.Body at(final double x, final double yaw, final Cover.Front front) {
        return new Cover.Body(x, 0, 0, 4.95, yaw, front);
    }

    private static boolean hides(final Cover.Body by, final double x, final double y, final double z) {
        return Cover.hides(0, EYE, 0, by, x, y, z, 0.1875, 0.95);
    }

    @Test
    void nobodyIsHiddenBetweenTwoLegs() {
        assertFalse(hides(at(24, 90, LEGS), 39, 0, 0));
        assertTrue(hides(at(24, 90, new Cover.Front(0, 0.95)), 39, 0, 0), "a closed body hides who stands straight behind it");
    }

    @Test
    void behindEitherLegTheyAre() {
        for (final double d : new double[] {8, 14, 24, 40}) {
            for (final double yaw : new double[] {90, -90, 65, 115}) {
                for (final int side : new int[] {1, -1}) {
                    final Cover.Body by = at(d, yaw, LEGS);
                    final double[] way = Cover.behind(0, 0, by, 15, side);
                    assertTrue(hides(by, d + way[0], 0, way[1]), d + " blocks off, turned to " + yaw + ", side " + side);
                    assertEquals(15, way[0], 1e-9);
                }
            }
        }
    }

    @Test
    void aslantItsLegsHideNobody() {
        for (final double yaw : new double[] {0, 50, 130}) {
            for (double z = -1; z <= 1; z += 0.05) assertFalse(hides(at(24, yaw, LEGS), 39, 0, z), z + " aside, turned to " + yaw);
        }
    }

    @Test
    void theirWholeOutlineCounts() {
        final Cover.Body by = at(24, 90, LEGS);
        final double[] way = Cover.behind(0, 0, by, 15, 1);
        assertFalse(hides(by, 24 + way[0], 0, way[1] + 0.3), "it shows beside the leg");
        assertFalse(hides(by, 24 + way[0], 0, way[1] - 0.3), "and between the two");
        assertFalse(hides(by, 24 + way[0], 12, way[1]), "and over its head");
        assertFalse(hides(by, 24 + way[0], -5, way[1]), "and below its feet");
        assertFalse(hides(by, 20, 0, 0.36), "it stands before it");
        assertFalse(hides(by, -20, 0, 0), "it stands behind whoever looks");
    }
}
