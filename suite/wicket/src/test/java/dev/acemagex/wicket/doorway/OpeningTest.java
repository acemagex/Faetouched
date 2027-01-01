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

    /** Nothing but the door's own night, and the gold nowhere. */
    private void night() {
        assertTrue(door.isCovered());
        assertEquals(1, door.cover());
        assertEquals(0, door.open());
        assertEquals(0, door.level());
        assertFalse(door.passable());
    }

    @Test
    void nothingIsChosen() {
        run(Way.SHUT, null, 0, 5);
        assertEquals(0, door.glow());
        night();
    }

    @Test
    void behindOneWhoComesBackItStaysOpen() {
        final Opening back = Opening.open("a");
        for (int i = 0; i < 300; i++) {
            assertEquals(1, back.open(), "nothing covers the land");
            assertEquals(1, back.level(), "and the frame is gold");
            assertTrue(back.passable());
            back.step(Way.THERE, "a", 1, FRAME);
        }
        for (int i = 0; i < 60; i++) back.step(Way.COMING, "b", 0, FRAME);
        assertFalse(back.passable(), "another world has to come first");
        assertTrue(back.isCovered());
    }

    @Test
    void aWorldOnItsWayNeverOpensTheDoor() {
        // not even one that says that it has come all the way
        assertEquals(-1, wait(Way.COMING, "a", 60));
        assertTrue(door.isCovered());
        assertEquals(1, door.glow());
        assertTrue(door.level() < Opening.FULL, "the last bit is kept for the moment at which it is there: " + door.level());
    }

    @Test
    void theGoldOnlyRises() {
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
        double before = 0;
        for (double t = 0; !door.passable(); t += FRAME) {
            assertTrue(t < 5, "passable after " + t + " s");
            door.step(Way.THERE, "a", 1, FRAME);
            assertTrue(door.open() == 0 || door.level() >= Opening.FULL, "the gold is at the top before the door opens");
            assertTrue(door.open() >= before && door.open() - before < 0.01, "it leaps from " + before + " to " + door.open());
            before = door.open();
        }
        assertFalse(door.isCovered(), "the world is seen before anybody may step in");
        run(Way.THERE, "a", 1, Opening.OPENS);
        assertEquals(1, door.open());
        assertEquals(1, door.calm());
        // and it stays so, for as long as the player walks about
        run(Way.THERE, "a", 1, 600);
        assertTrue(door.passable());
    }

    @Test
    void aWorldThatIsThereAtOnceStillShowsTheWhirl() {
        final double t = wait(Way.THERE, "a", 10);
        assertTrue(t > Opening.OPENS * Opening.WIDE, "passable after " + t + " s");
    }

    @Test
    void whatIsTakenBackOrLostRunsBackTheWayItCame() {
        for (final Way end : new Way[] {Way.SHUT, Way.LOST, Way.COMING}) {
            for (final double open : new double[] {0.2, 0.36, 0.7, 1}) {
                final Object next = end == Way.COMING ? "another" : end;
                assertTrue(wait(Way.THERE, end, 10) > 0);
                run(Way.SHUT, null, 0, 1);
                while (door.open() < open) door.step(Way.THERE, end, 1, FRAME);
                double before = door.open();
                for (double t = 0; t < Opening.SHUTS + 2 * FRAME; t += FRAME) {
                    door.step(end, next, 0, FRAME);
                    assertFalse(door.passable(), "still passable: " + end);
                    assertEquals(1, door.cover(), "the gold that is there stays: " + end);
                    assertTrue(door.open() <= before && before - door.open() < 0.05, "it leaps from " + before + " to " + door.open());
                    assertEquals(door.open() <= Opening.TEARS, door.isCovered());
                    before = door.open();
                }
                assertEquals(0, door.open());
                run(end, next, 0, 3);
                if (end != Way.COMING) night();
                run(Way.SHUT, null, 0, 1);
            }
        }
    }

    /** As a server is: it is there as soon as it is chosen. */
    @Test
    void throughADoorThatIsOpenToOneNobodyStepsIntoAnother() {
        assertTrue(wait(Way.THERE, "a", 10) > 0);
        run(Way.THERE, "a", 1, Opening.OPENS);
        for (double t = 0; door.open() > 0; t += FRAME) {
            assertTrue(t < 1, "it doesn't close");
            door.step(Way.THERE, "b", 1, FRAME);
            assertFalse(door.passable());
        }
        assertTrue(wait(Way.THERE, "b", 10) > Opening.OPENS * Opening.WIDE);
    }

    @Test
    void oneThatWasLostBeginsAtTheSillAgain() {
        run(Way.THERE, "a", 1, 6);
        run(Way.LOST, "a", 1, 3);
        night();
        door.step(Way.COMING, "a", 0, FRAME);
        assertTrue(door.level() < 0.01, "it stands at " + door.level());
        // and one that is chosen again before its gold has gone
        run(Way.COMING, "a", 0.8, 5);
        door.step(Way.SHUT, null, 0, FRAME);
        run(Way.COMING, "a", 0, 0.8);
        assertTrue(door.level() < 0.05, "it stands at " + door.level());
    }

    @Test
    void forAnotherChoiceTheGoldRunsDownFastAndBeginsAtTheSill() {
        run(Way.COMING, "a", 0.8, 5);
        double before = door.level();
        assertTrue(before > 0.7);
        for (double t = 0; t < 0.5; t += FRAME) {
            door.step(Way.COMING, "b", 0, FRAME);
            assertTrue(door.level() < before, "it runs down all the time");
            assertTrue(before - door.level() < 0.15, "and doesn't vanish at once: from " + before + " to " + door.level());
            before = door.level();
        }
        assertTrue(door.level() < 0.05, "it stands at " + door.level());
        // the same one again too, once the gold on the wheel has gone out
        run(Way.COMING, "b", 0.8, 5);
        run(Way.SHUT, null, 0, 1);
        door.step(Way.COMING, "b", 0, FRAME);
        assertTrue(door.level() < 0.05);
    }

    @Test
    void aWorldThatWasLeftIsOpenAtOnceAndNobodyStepsThrough() {
        door.step(Way.LEFT, "a", 1, 0);
        assertEquals(0, door.cover());
        assertEquals(1, door.there());
        for (int i = 0; i < 600; i++) {
            door.step(Way.LEFT, "a", 1, FRAME);
            assertFalse(door.passable());
            assertEquals(1, door.level(), "the frame is gold as before");
        }
        assertEquals(0, door.cover());
    }

    @Test
    void itFadesIntoTheNightAndStaysThere() {
        run(Way.LEFT, "a", 1, 1);
        double before = 0;
        for (double t = 0; t < Opening.FADE - 2 * FRAME; t += FRAME) {
            door.step(Way.FADING, "a", 1, FRAME);
            assertTrue(door.cover() > before && door.cover() < 1, "at " + t + " s it went from " + before + " to " + door.cover());
            assertEquals(1 - door.cover(), door.there(), 1e-9);
            assertEquals(0, door.open(), "no gold may cover it");
            assertFalse(door.isCovered());
            assertFalse(door.passable());
            before = door.cover();
        }
        run(Way.FADING, "a", 1, 0.2);
        night();
        assertEquals(0, door.there());
    }

    @Test
    void afterItTheSameWorldBeginsAtTheSill() {
        run(Way.LEFT, "a", 1, 1);
        run(Way.FADING, "a", 1, 2);
        run(Way.SHUT, null, 0, FRAME);
        door.step(Way.COMING, "a", 0, FRAME);
        assertTrue(door.level() < 0.05, "it stands at " + door.level());
        assertTrue(door.isCovered());
    }

    @Test
    void anotherWorldCoversItSoon() {
        run(Way.LEFT, "a", 1, 1);
        run(Way.COMING, "b", 0.5, Opening.COVER + FRAME);
        assertTrue(door.isCovered());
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
