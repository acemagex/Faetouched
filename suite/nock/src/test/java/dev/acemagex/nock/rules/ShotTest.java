package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShotTest {

    @Test
    void aHeavyBowShootsFasterAndDrawsSlower() {
        Shot before = new Shot(0.3, 0.5);
        for (double w = 0.35; w < 1.6; w += 0.05) {
            final Shot s = new Shot(w, 0.5);
            assertTrue(s.speed() >= before.speed() && s.drawTicks() >= before.drawTicks(), "at " + w);
            before = s;
        }
        assertEquals(0.8, new Shot(0.3, 0.5).speed(), 1e-9);
        assertEquals(1.1, new Shot(1.6, 0.5).speed(), 1e-9);
        assertEquals(16, new Shot(0.3, 0.5).drawTicks());
        assertEquals(26, new Shot(1.6, 0.5).drawTicks());
    }

    @Test
    void aTrueBowStraysLess() {
        assertEquals(2, new Shot(1, 0).spread(), 1e-9);
        assertEquals(0.25, new Shot(1, 1).spread(), 1e-9);
        assertTrue(new Shot(1, 0.8).spread() < new Shot(1, 0.6).spread());
    }

    /** At its own full draw, and not a tick before, it is as far drawn as the game's bow at 20 ticks. */
    @Test
    void itIsFullyDrawnWhenItSaysSo() {
        for (double w = 0.3; w < 1.6; w += 0.01) {
            final Shot s = new Shot(w, 0.5);
            assertEquals(20, s.asTheGamesOwn(s.drawTicks()), "at " + w);
            assertTrue(s.asTheGamesOwn(s.drawTicks() - 1) < 20, "at " + w);
            assertEquals(0, s.asTheGamesOwn(0));
        }
        assertTrue(new Shot(0.5, 0.5).asTheGamesOwn(72_000) > 0);
    }

    /** The hand that draws it is all the way back at the bow's own full draw, by the game's own curve. */
    @Test
    void theHandGoesBackAsLongAsTheDrawTakes() {
        for (double w = 0.3; w < 1.6; w += 0.05) {
            final Shot s = new Shot(w, 0.5);
            assertEquals(0, s.back(-1));
            assertEquals(1, s.back(s.drawTicks()), 1e-9);
            assertEquals(1, s.back(500), 1e-9);
            assertTrue(s.back(s.drawTicks() - 1) < 1, "at " + w);
        }
        final Shot asTheGames = new Shot(0.76, 0.5);
        assertEquals(20, asTheGames.drawTicks());
        for (int k = 0; k <= 20; k++) assertEquals((k / 20.0 * k / 20.0 + k / 20.0 * 2) / 3, asTheGames.back(k), 1e-9);
        assertTrue(new Shot(1.15, 0.5).back(16) < new Shot(0.5, 0.5).back(16));
    }

    @Test
    void aWrongOneIsRefused() {
        for (final double w : new double[] {0, -1, Double.NaN, 101}) assertThrows(IllegalArgumentException.class, () -> new Shot(w, 0.5));
        for (final double t : new double[] {-0.1, 1.1, Double.NaN}) assertThrows(IllegalArgumentException.class, () -> new Shot(1, t));
    }

    @Test
    void strainCostsTruenessAndNoWeight() {
        assertEquals(new Shot(1.1, 0.5), new Shot(1.1, 0.6).strained(0.1));
        assertEquals(new Shot(1.1, 0), new Shot(1.1, 0.05).strained(0.1));
    }
}
