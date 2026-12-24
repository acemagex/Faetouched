package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.rules.Fire.Blaze;
import org.junit.jupiter.api.Test;

/** The bellows. */
class FireTest {

    private static final Fire FIRE = Forge.HEARTH;

    @Test
    void pullsAddUpToTheMostAndSinkAgain() {
        Blaze b = Blaze.NONE;
        assertEquals(0, FIRE.extra(b, 0), 1e-6, "a fire nobody pulled stands at its own heat");
        long now = 0;
        double before = 0;
        for (int i = 0; i < 60; i++) {
            b = FIRE.pulled(b, now);
            assertTrue(FIRE.extra(b, now) > before || FIRE.extra(b, now) == FIRE.most(), "pull " + i);
            assertTrue(FIRE.extra(b, now) <= FIRE.most(), "pull " + i);
            before = FIRE.extra(b, now + 1);
            now++;
        }
        assertEquals(FIRE.most(), FIRE.extra(b, now - 1), 1e-9);
        assertTrue(FIRE.extra(b, now + 10 * (long) FIRE.fade()) < 0.1, "it sinks");
    }

    @Test
    void aStrokeTakesItsTime() {
        final Blaze b = FIRE.pulled(Blaze.NONE, 100);
        assertTrue(FIRE.ready(Blaze.NONE, 0), "a new world's first tick too");
        assertFalse(FIRE.ready(b, 100 + FIRE.stroke() - 1));
        assertTrue(FIRE.ready(b, 100 + FIRE.stroke()));
        assertTrue(FIRE.ready(b, 50), "a clock set back never blocks the bellows");
    }

    @Test
    void aHearthFromAWorldFartherOnStandsAtItsOwnHeat() {
        final Blaze b = FIRE.pulled(Blaze.NONE, 1_000_000);
        assertEquals(b, b.on(1_000_000), "in its own world it goes on");
        assertEquals(b, b.on(1_000_100), "and so it does after a while away");
        assertEquals(0, FIRE.extra(b.on(5000), 5000), 1e-6, "nobody pulled the bellows in this one");
    }
}
