package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Opening.Way;
import org.junit.jupiter.api.Test;

class GiltTest {

    private static final double PICTURE = 1 / 60.0;
    private static final int PLACES = 400;

    private final Opening light = new Opening();
    private final Gilt gilt = new Gilt();

    private void go(final Way way, final double progress, final double seconds) {
        for (int i = 0; i < seconds / PICTURE; i++) {
            light.step(way, way == Way.SHUT ? null : "a world", progress, PICTURE);
            gilt.step(light, PICTURE);
        }
    }

    /** Where the gleam is: the brightest place on the way round. */
    private double brightest() {
        int best = 0;
        for (int i = 1; i < PLACES; i++) if (gilt.bright((double) i / PLACES) > gilt.bright((double) best / PLACES)) best = i;
        return (double) best / PLACES;
    }

    private double least() {
        double l = 1;
        for (int i = 0; i < PLACES; i++) l = Math.min(l, gilt.bright((double) i / PLACES));
        return l;
    }

    @Test
    void theWayRoundIsASquareFromTheMiddleOfItsLowerEdge() {
        final double[][] at = {{0, 0, -1}, {0.125, 1, -1}, {0.25, 1, 0}, {0.375, 1, 1}, {0.5, 0, 1}, {0.625, -1, 1}, {0.75, -1, 0}, {0.875, -1, -1}, {1, 0, -1}};
        for (final double[] p : at) {
            assertEquals(p[1], Gilt.x(p[0]), 1e-9, "x at " + p[0]);
            assertEquals(p[2], Gilt.up(p[0]), 1e-9, "up at " + p[0]);
        }
        for (double r = 0; r < 1; r += 0.003) assertEquals(1, Math.max(Math.abs(Gilt.x(r)), Math.abs(Gilt.up(r))), 1e-9, "on the edge at " + r);
    }

    @Test
    void whileAWorldLoadsAGleamRunsRoundIt() {
        go(Way.COMING, 0.4, 3);
        assertEquals(1, gilt.there());
        assertEquals(0, gilt.calm());
        final double was = brightest();
        go(Way.COMING, 0.4, 0.45);
        final double went = brightest() - was;
        assertEquals(0.45 / Feel.GLEAM, went - Math.floor(went), 0.02);
    }

    @Test
    void ofAWorldThatWasLeftItIsWholeAtOnceAndFadesWithTheLand() {
        light.step(Way.LEFT, "a world", 1, 0);
        gilt.step(light, 0);
        assertEquals(1, gilt.there());
        assertEquals(1, gilt.calm());
        go(Way.FADING, 1, Opening.FADE / 2);
        assertEquals(0.5, gilt.there(), 0.05);
        assertEquals(1, gilt.calm(), "no gleam runs round it again");
        go(Way.FADING, 1, Opening.FADE);
        assertEquals(0, gilt.there());
    }

    /** Seen for a whole round, so that the gleam is taken out of it. */
    @Test
    void itFillsFromBelowAsFarAsTheLightInTheDoorHasRisen() {
        go(Way.COMING, 0.5, 4);
        final double[] dark = {1, 1, 1};
        for (double t = 0; t < Feel.GLEAM; t += PICTURE) {
            go(Way.COMING, 0.5, PICTURE);
            final double[] at = {0.1, 0.5, 0.9};
            for (int i = 0; i < 3; i++) dark[i] = Math.min(dark[i], gilt.bright(at[i]));
        }
        assertTrue(light.level() > 0.3 && light.level() < 0.8, "the light stands at " + light.level());
        assertTrue(dark[0] >= Feel.FILLED && dark[2] >= Feel.FILLED, "filled below on both sides: " + dark[0] + ", " + dark[2]);
        assertTrue(dark[1] < Feel.WAITING + 0.1, "not yet at the top: " + dark[1]);
    }

    @Test
    void onceTheWorldIsThereAllOfItGlowsCalmly() {
        go(Way.COMING, 0.9, 3);
        go(Way.THERE, 1, 6);
        assertEquals(1, gilt.calm());
        double low = 1, high = 0;
        for (double t = 0; t < Feel.BREATH; t += PICTURE) {
            go(Way.THERE, 1, PICTURE);
            final double b = gilt.bright(brightest());
            assertEquals(b, least(), 1e-9, "the same all round");
            low = Math.min(low, b);
            high = Math.max(high, b);
        }
        assertTrue(low > Feel.FILLED && high > low + Feel.SWELL, low + " to " + high);
        assertTrue(high <= 1);
    }

    @Test
    void ofAWorldThatWasLostNothingStays() {
        go(Way.COMING, 0.5, 3);
        go(Way.LOST, 0.5, 3);
        assertEquals(0, gilt.there());
        // and another one begins from nothing
        go(Way.COMING, 0, PICTURE);
        assertTrue(gilt.there() < 0.1);
    }

    /** With about the menu's colours. From its middle to its end it goes in small steps only, and it looks as large as the ball is. */
    @Test
    void aBubbleHasNoEdge() {
        assertEquals(1, Bubble.there(0));
        assertEquals(0, Bubble.there(1));
        double was = 0, densest = 0;
        for (int i = 100; i >= 0; i--) {
            final double dense = dense(i / 100.0);
            assertEquals(was, dense, 0.04, "at " + i);
            was = dense;
            densest = Math.max(densest, dense);
        }
        assertTrue(densest > dense(0) * 1.5, "it still has a rim, as dense as " + densest);
        assertEquals(densest / 2, dense(1 / Feel.AROUND), densest * 0.15, "half faded where the ball ends");
    }

    private static double dense(final double k) {
        return Bubble.there(k) * (0.29 + 0.56 * Bubble.rim(k));
    }
}
