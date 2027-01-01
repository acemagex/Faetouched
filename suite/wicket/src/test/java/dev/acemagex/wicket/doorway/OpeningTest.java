package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Opening.Way;
import org.junit.jupiter.api.Test;

class OpeningTest {

    private static final double FRAME = 1 / 60.0;
    private final Opening door = new Opening();

    private void run(final Way way, final Object choice, final double progress, final double seconds) {
        for (int i = 0; i < seconds / FRAME; i++) door.step(way, choice, progress, FRAME);
    }

    /** Seconds until one may pass, or -1. */
    private double wait(final Way way, final Object choice, final double longest) {
        for (double t = 0; t < longest; t += FRAME) {
            door.step(way, choice, 1, FRAME);
            if (door.passable()) return t;
        }
        return -1;
    }

    @Test
    void nothingIsChosen() {
        run(Way.SHUT, null, 0, 5);
        assertEquals(0, door.glow());
        assertEquals(1, door.veil());
        assertFalse(door.passable());
    }

    @Test
    void behindOneWhoComesBackItStaysOpen() {
        final Opening back = Opening.open("a");
        for (int i = 0; i < 300; i++) {
            assertEquals(0, back.veil(), "no light rises and nothing covers the land");
            assertTrue(back.passable());
            back.step(Way.THERE, "a", 1, FRAME);
        }
        for (int i = 0; i < 60; i++) back.step(Way.COMING, "b", 0, FRAME);
        assertFalse(back.passable(), "another world has to come first");
    }

    @Test
    void aWorldOnItsWayNeverOpensTheDoor() {
        // not even one that says that it has come all the way
        assertEquals(-1, wait(Way.COMING, "a", 60));
        assertEquals(1, door.veil());
        assertEquals(1, door.glow());
        assertTrue(door.level() < Opening.FULL, "the last bit is kept for the moment at which it is there: " + door.level());
    }

    @Test
    void theLightOnlyRises() {
        double before = 0;
        for (final double p : new double[] {0, 0.1, 0.1, 0.6, 0.3, 0.9}) {
            for (int i = 0; i < 90; i++) {
                door.step(Way.COMING, "a", p, FRAME);
                assertTrue(door.level() >= before, "it fell from " + before + " to " + door.level());
                before = door.level();
            }
        }
        assertTrue(before > 0.8, "it stands at " + before);
    }

    @Test
    void itOpensByItselfAndOneSeesItBefore() {
        run(Way.COMING, "a", 0.5, 3);
        final double t = wait(Way.THERE, "a", 10);
        assertTrue(t > 0.8 && t < 4, "passable after " + t + " s");
        assertTrue(door.veil() < Opening.THIN);
        run(Way.THERE, "a", 1, 2);
        assertEquals(0, door.veil(), 1e-9);
        // and it stays so, for as long as the player walks about
        run(Way.THERE, "a", 1, 600);
        assertTrue(door.passable());
    }

    @Test
    void aWorldThatIsThereAtOnceStillShowsTheLight() {
        final double t = wait(Way.THERE, "a", 10);
        assertTrue(t > 0.8, "passable after " + t + " s");
    }

    @Test
    void whatIsTakenBackOrLostIsShutAtOnce() {
        for (final Way end : new Way[] {Way.SHUT, Way.LOST, Way.COMING}) {
            assertTrue(wait(Way.THERE, end, 10) > 0);
            door.step(end, end, 0, FRAME);
            assertFalse(door.passable(), "still passable: " + end);
            run(end, end, 0, 2);
            assertEquals(1, door.veil(), 1e-9);
            if (end != Way.COMING) assertEquals(0, door.glow());
            run(Way.SHUT, null, 0, 1);
        }
    }

    @Test
    void anotherChoiceBeginsAtTheSill() {
        run(Way.COMING, "a", 0.8, 5);
        assertTrue(door.level() > 0.7);
        door.step(Way.COMING, "b", 0, FRAME);
        assertTrue(door.level() < 0.05);
        // the same one again too, once the light has gone out
        run(Way.COMING, "b", 0.8, 5);
        run(Way.SHUT, null, 0, 1);
        door.step(Way.COMING, "b", 0, FRAME);
        assertTrue(door.level() < 0.05);
    }

    @Test
    void aWorldThatWasLeftIsOpenAtOnceAndNobodyStepsThrough() {
        door.step(Way.LEFT, "a", 1, 0);
        assertEquals(0, door.veil());
        assertEquals(1, door.there());
        for (int i = 0; i < 600; i++) {
            door.step(Way.LEFT, "a", 1, FRAME);
            assertFalse(door.passable());
        }
        assertEquals(0, door.veil());
    }

    @Test
    void itFadesIntoTheDarkAndStaysThere() {
        run(Way.LEFT, "a", 1, 1);
        double before = 0;
        for (double t = 0; t < Opening.FADE - 2 * FRAME; t += FRAME) {
            door.step(Way.FADING, "a", 1, FRAME);
            assertTrue(door.veil() > before && door.veil() < 1, "at " + t + " s it went from " + before + " to " + door.veil());
            assertEquals(1 - door.veil(), door.there(), 1e-9);
            assertEquals(0, door.glow(), "no light may cover it");
            assertFalse(door.passable());
            before = door.veil();
        }
        run(Way.FADING, "a", 1, 0.2);
        assertEquals(1, door.veil());
        assertEquals(0, door.there());
    }

    @Test
    void afterItTheSameWorldBeginsAtTheSill() {
        run(Way.LEFT, "a", 1, 1);
        run(Way.FADING, "a", 1, 2);
        run(Way.SHUT, null, 0, FRAME);
        door.step(Way.COMING, "a", 0, FRAME);
        assertTrue(door.level() < 0.05, "it stands at " + door.level());
        assertEquals(1, door.veil());
    }

    @Test
    void anotherWorldCoversItSoon() {
        run(Way.LEFT, "a", 1, 1);
        run(Way.COMING, "b", 0.5, Opening.COVER + FRAME);
        assertEquals(1, door.veil());
        assertFalse(door.passable());
    }

    @Test
    void aLongStandstillIsNoLeap() {
        run(Way.COMING, "a", 0.5, 3);
        final double before = door.level();
        door.step(Way.THERE, "a", 1, 30);
        assertFalse(door.passable());
        assertTrue(door.level() - before < 0.2, "from " + before + " to " + door.level());
    }
}
