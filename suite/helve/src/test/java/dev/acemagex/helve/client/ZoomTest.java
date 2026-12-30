package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ZoomTest {

    private static Zoom at(final double strength) {
        final Zoom z = new Zoom();
        z.go(strength, 0, false);
        return z;
    }

    /** The angle the game turns by for a mouse setting, as {@code MouseHandler.turnPlayer} works it out. */
    private static double turned(final double setting) {
        return Math.pow(setting * 0.6 + 0.2, 3) * 8;
    }

    @Test
    void theUsualViewIsLeftAlone() {
        final Zoom z = new Zoom();
        assertFalse(z.on());
        assertEquals(70, z.fov(70), 0);
        assertEquals(0.5, z.sensitivity(0.5), 0);
    }

    @Test
    void thingsAreSoManyTimesLarger() {
        for (final double strength : new double[] {1.5, 2.5, 8}) {
            final double fov = at(strength).fov(70);
            assertEquals(strength, Math.tan(Math.toRadians(35)) / Math.tan(Math.toRadians(fov / 2)), 1e-9);
        }
    }

    @Test
    void theMouseTurnsSoManyTimesLess() {
        for (final double setting : new double[] {0, 0.5, 1}) {
            assertEquals(turned(setting) / 2.5, turned(at(2.5).sensitivity(setting)), 1e-9);
        }
    }

    @Test
    void itIsReachedWithinHalfASecondAndLeftWithinOne() {
        final Zoom z = new Zoom();
        double before = 1;
        for (int frame = 0; frame < 60; frame++) {
            z.go(2.5, 0.5 / 60, true);
            assertTrue(z.now() >= before && z.now() <= 2.5, "it goes one way and never past: " + z.now());
            before = z.now();
        }
        assertEquals(2.5, z.now(), 0.01);
        for (int frame = 0; frame < 60; frame++) z.go(1, 1.0 / 60, true);
        assertEquals(1, z.now(), 0);
        assertFalse(z.on(), "the view stays a little nearer for good");
    }

    /** The same on a slow computer as on a quick one. */
    @Test
    void theNumberOfFramesDoesNotMatter() {
        final Zoom few = new Zoom();
        final Zoom many = new Zoom();
        for (int i = 0; i < 2; i++) few.go(4, 0.05, true);
        for (int i = 0; i < 20; i++) many.go(4, 0.005, true);
        assertEquals(few.now(), many.now(), 1e-9);
    }

    @Test
    void withoutEasingItIsThereAtOnce() {
        assertEquals(2.5, at(2.5).now(), 0);
        final Zoom z = at(2.5);
        z.go(1, 0.001, false);
        assertFalse(z.on());
    }
}
