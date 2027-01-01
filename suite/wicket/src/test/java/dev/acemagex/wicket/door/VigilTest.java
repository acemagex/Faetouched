package dev.acemagex.wicket.door;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.door.Vigil.State;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class VigilTest {

    private static Vigil open() {
        final Vigil v = new Vigil();
        assertTrue(v.open());
        return v;
    }

    @Test
    void nothingTouchesThemBeforeTheWayIsOpen() {
        final Vigil v = new Vigil();
        assertTrue(v.isStill());
        assertFalse(v.mayBeHurt());
        assertFalse(v.strike(), "a blow before the way is open brings nobody through");
        assertEquals(State.COMING, v.state());
        assertFalse(v.through(), "nobody goes through a way that isn't open");
    }

    @Test
    void onceItIsOpenTheyLiveAndCanBeHurtButNotKilled() {
        final Vigil v = open();
        assertFalse(v.isStill());
        assertTrue(v.isCarried());
        assertTrue(v.mayBeHurt());
        assertFalse(v.mayDie());
    }

    @Test
    void theFirstBlowBringsThemThroughAndNoOtherLands() {
        final Vigil v = open();
        assertTrue(v.strike());
        assertFalse(v.strike(), "one blow, one rush");
        assertFalse(v.mayBeHurt());
        assertFalse(v.mayDie());
        assertTrue(v.isCarried());
        assertTrue(v.through());
        assertFalse(v.mayBeHurt(), "they haven't seen anything yet");
        assertFalse(v.isCarried(), "their own hands steer them again");
        assertTrue(v.over());
        assertTrue(v.mayBeHurt());
        assertTrue(v.mayDie());
    }

    @Test
    void aWorldThatIsClosedCanNeitherHurtNorTakeThem() {
        for (final boolean struck : new boolean[] {false, true}) {
            final Vigil v = open();
            if (struck) v.strike();
            assertTrue(v.shut());
            assertTrue(v.isStill());
            assertFalse(v.mayBeHurt());
            assertFalse(v.mayDie());
            assertFalse(v.strike());
            assertFalse(v.through());
            assertEquals(State.SHUT, v.state());
        }
    }

    @Test
    void aWorldThatIsPlayedStaysDangerous() {
        final Vigil v = open();
        v.through();
        assertFalse(v.shut());
        v.over();
        assertFalse(v.shut());
        assertTrue(v.mayDie());
    }

    @Test
    void aDeathThatNobodyAskedAboutIsNoticedAndAnOldOneStays() {
        final Vigil left = open();
        assertFalse(left.diedHere(true), "the world was left dead");
        assertFalse(left.diedHere(true));
        final Vigil v = open();
        assertFalse(v.diedHere(false));
        assertTrue(v.diedHere(true));
        v.through();
        v.over();
        assertFalse(v.diedHere(true), "over there they die as anywhere");
    }

    /** Another world is chosen in the very moment of the blow: whichever comes first, never both. */
    @Test
    void aBlowAndAClosingAtOnceNeverEndInARush() throws Exception {
        for (int i = 0; i < 500; i++) {
            final Vigil v = open();
            final CyclicBarrier both = new CyclicBarrier(2);
            final AtomicBoolean through = new AtomicBoolean();
            final Thread world = new Thread(() -> {
                await(both);
                v.strike();
            });
            world.start();
            await(both);
            assertTrue(v.shut());
            through.set(v.through());
            world.join();
            assertFalse(through.get());
            assertEquals(State.SHUT, v.state());
            assertFalse(v.mayDie());
        }
    }

    private static void await(final CyclicBarrier b) {
        try {
            b.await();
        } catch (final Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
