package dev.acemagex.trellis.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.client.Press.Done;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What a press of the right button turns out to be. The game's own rhythm: a click as it goes down, and one every four ticks after. */
class PressTest {

    /** Down for some ticks on one tile, the game clicking as it does; then up. */
    private static List<Done<String>> held(final Press<String> p, final int ticks) {
        final List<Done<String>> out = new ArrayList<>();
        for (int k = 0; k <= ticks; k++) {
            if (k % 4 == 0 && k < ticks) p.clicked("tile").ifPresent(out::add);
            out.addAll(p.tick(k < ticks));
        }
        return out;
    }

    @Test
    void letGoSoonIsATapAndLaterAHold() {
        for (int ticks = 1; ticks < Press.LONG; ticks++) assertEquals(List.of(new Done<>("tile", false)), held(new Press<>(), ticks), ticks + " ticks");
        for (final int ticks : new int[] { Press.LONG, Press.LONG + 1, 40 }) assertEquals(List.of(new Done<>("tile", true)), held(new Press<>(), ticks), ticks + " ticks, told once");
    }

    @Test
    void downAndUpWithinOneTickIsATap() {
        final Press<String> p = new Press<>();
        assertTrue(p.clicked("tile").isEmpty());
        assertEquals(List.of(new Done<>("tile", false)), p.tick(false));
        assertFalse(p.down());
        assertEquals(List.of(), p.tick(false), "and nothing more");
    }

    @Test
    void twoClicksWithinOneTickAreTwoTaps() {
        final Press<String> p = new Press<>();
        assertTrue(p.clicked("a").isEmpty());
        assertEquals(new Done<>("a", false), p.clicked("b").orElseThrow());
        assertEquals(List.of(new Done<>("b", false)), p.tick(false));
    }

    @Test
    void thePressStaysOnTheTileItCameDownOn() {
        final Press<String> p = new Press<>();
        p.clicked("a");
        for (int k = 0; k < 4; k++) p.tick(true);
        assertTrue(p.clicked("b").isEmpty(), "the game says it again, over another tile by now");
        assertEquals(List.of(new Done<>("a", false)), p.tick(false));
    }

    @Test
    void aForgottenPressTellsNothing() {
        final Press<String> p = new Press<>();
        p.clicked("tile");
        p.tick(true);
        p.forget();
        for (int k = 0; k < 20; k++) assertEquals(List.of(), p.tick(true));
    }

    @Test
    void theNextPressAfterAHoldIsANewOne() {
        final Press<String> p = new Press<>();
        assertEquals(1, held(p, 20).size());
        assertEquals(List.of(new Done<>("tile", false)), held(p, 2));
    }
}
