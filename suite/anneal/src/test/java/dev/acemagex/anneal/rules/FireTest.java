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
    void whatAWorldWithALaterClockDidGoesOnFromThisOne() {
        final Fire.Blaze there = new Fire.Blaze(300, 9000);
        assertEquals(Fire.Blaze.NONE, there.on(100), "nobody pulled here");
        assertEquals(there, there.on(9000));
        assertEquals(there, there.on(12_000));
        final Piece piece = new Piece(1000, 9000, 7, 2, true, 5, 1, 8990, Quenched.NEVER);
        assertEquals(new Piece(1000, 100, 7, 2, true, 5, 1, Piece.UNTOLD, Quenched.NEVER), piece.on(100), "as it was, read now and untold");
        assertEquals(piece, piece.on(9000));
        assertEquals(piece, piece.on(12_000));
    }

    @Test
    void aFuelBurnsForItsShareOfTheFurnacesTime() {
        assertEquals(533, FIRE.worth(1600), "charcoal");
        assertEquals(33, FIRE.worth(100), "a stick");
        assertEquals(1, FIRE.worth(1), "whatever burns at all burns for a tick");
        assertEquals(0, FIRE.worth(0), "a stone does not burn");
        assertEquals(0, FIRE.worth(-1));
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
