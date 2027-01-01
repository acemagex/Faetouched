package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Doorway.Place;
import org.junit.jupiter.api.Test;

class PassingTest {

    private static final Doorway DOOR = Doorway.CASTLE;
    private final Passing p = new Passing();

    private boolean at(final double right, final double ahead) {
        return p.through(DOOR, new Place(right, 1.62, ahead));
    }

    @Test
    void whoeverTurnsRoundAndWalksBackIsNoticedOnce() {
        assertFalse(at(0, -0.1));
        assertFalse(at(0, -1.5));
        assertFalse(at(0, -0.2));
        assertTrue(at(0, 0.1));
        assertFalse(at(0, 0.3));
    }

    @Test
    void whoeverHasJustComeOutStandsInThePlaneAndStays() {
        assertFalse(at(0, 0));
        assertFalse(at(0, -0.01));
        assertFalse(at(0, 0));
        assertFalse(at(0, 0.02));
    }

    @Test
    void roundTheDoorIsNotThroughIt() {
        assertFalse(at(0, -1));
        assertFalse(at(2.5, -0.5));
        assertFalse(at(2.5, 0.5), "past it");
        assertFalse(at(0, 0.5), "behind it");
        assertFalse(at(0, 0.1));
        assertFalse(at(0, -0.1), "and from behind through it");
        assertTrue(at(0, 0.1), "but then back again");
    }

    @Test
    void aSlowComputerMissesNobody() {
        assertFalse(at(0.5, -0.9));
        assertTrue(at(0.5, 0.9), "past the whole opening between two pictures");
    }

    @Test
    void whoeverIsPutSomewhereElseDidNotWalk() {
        assertFalse(at(0, -1));
        assertFalse(at(0, 30));
    }
}
