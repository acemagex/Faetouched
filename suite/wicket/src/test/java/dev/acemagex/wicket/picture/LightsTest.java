package dev.acemagex.wicket.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LightsTest {

    private static final int COUNT = Lights.ORDER.size();

    @Test
    void theyLightUpOneAfterTheOther() {
        for (int step = 0; step <= 5000; step++) {
            final double shown = step / 5000.0;
            int between = 0;
            for (int i = 0; i < COUNT; i++) {
                final double k = Lights.lit(i, shown);
                if (k > 0 && k < 1) between++;
                if (i > 0) assertTrue(Lights.lit(i - 1, shown) >= k, "window " + i + " is ahead of the one before at " + shown);
                if (i > 0 && k > 0) assertEquals(1, Lights.lit(i - 1, shown), "window " + i + " didn't wait at " + shown);
            }
            assertTrue(between <= 1, between + " at once at " + shown);
        }
    }

    @Test
    void allAreDarkAtTheStartAndLitAtTheEnd() {
        for (int i = 0; i < COUNT; i++) {
            assertEquals(0, Lights.lit(i, 0));
            assertEquals(1, Lights.lit(i, 1));
            assertEquals(0, Lights.flare(i, 1), "a flare that never ends");
        }
        assertEquals(Lights.Kind.GATE, Lights.ORDER.get(COUNT - 1).kind(), "the way in comes last");
    }

    @Test
    void everyWindowHasItsOwnPlaceInTheCastle() {
        for (int i = 0; i < COUNT; i++) {
            final Lights.Window a = Lights.ORDER.get(i);
            assertTrue(a.x() > 1 && a.y() > 1 && a.x() + a.wide() < Painting.CASTLE_WIDE - 1 && a.y() + a.high() < Painting.CASTLE_HIGH - 1, a + " leaves the picture");
            for (int j = i + 1; j < COUNT; j++) {
                final Lights.Window b = Lights.ORDER.get(j);
                // each has a frame one pixel wide
                assertTrue(a.x() + a.wide() + 1 < b.x() || b.x() + b.wide() + 1 < a.x() || a.y() + a.high() + 1 < b.y() || b.y() + b.high() + 1 < a.y(), a + " touches " + b);
            }
        }
    }

    @Test
    void theSmallLightFliesAndNeverLeaps() {
        double x = Lights.wispX(0, 0), y = Lights.wispY(0, 0);
        for (int step = 1; step <= 40000; step++) {
            final double shown = step / 40000.0, now = step * 0.001, nx = Lights.wispX(shown, now), ny = Lights.wispY(shown, now);
            assertTrue(Math.hypot(nx - x, ny - y) < 0.8, "from " + x + ", " + y + " to " + nx + ", " + ny + " at " + shown);
            x = nx;
            y = ny;
        }
    }

    @Test
    void theSmallLightIsAtTheWindowThatLightsUp() {
        for (int i = 0; i < COUNT; i++) {
            double shown = i / (double) COUNT;
            while (Lights.lit(i, shown) <= 0) shown += 1e-5;
            final Lights.Window w = Lights.ORDER.get(i);
            // it hovers a little about its place
            assertTrue(Math.hypot(Lights.wispX(shown, 3) - w.midX(), Lights.wispY(shown, 3) - w.midY()) < 4, "far from " + w);
        }
        assertEquals(1, Lights.wisp(0));
        assertEquals(0, Lights.wisp(1), "it goes in at the gate");
    }
}
