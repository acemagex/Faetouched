package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Share;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Looks for a way shared out among all who ask. */
class ShareTest {
    private static UUID id(final int i) {
        return new UUID(0, i);
    }

    @Test
    void aFewAreNeverToldNo() {
        final Share s = new Share(5);
        for (int t = 0; t < 50; t++) {
            s.turn();
            for (int i = 0; i < 5; i++) assertTrue(s.may(id(i)), "tick " + t);
        }
    }

    @Test
    void aCrowdLooksOneAfterAnotherInTheOrderItAsked() {
        final Share s = new Share(5);
        final List<Integer> looked = new ArrayList<>();
        for (int t = 0; t < 8; t++) {
            s.turn();
            final int had = looked.size();
            // asked from the last on in every other tick: the order of the first tick holds
            for (int k = 0; k < 40; k++) {
                final int i = t % 2 == 0 ? k : 39 - k;
                if (!looked.contains(i) && s.may(id(i))) looked.add(i);
            }
            assertEquals(5, looked.size() - had, "tick " + t);
        }
        final List<Integer> fives = new ArrayList<>();
        for (final int i : looked) fives.add(i / 5);
        assertEquals(fives.stream().sorted().toList(), fives, "nobody is passed over: " + looked);
    }

    /** Each asks again ten ticks after it has looked, and those ticked first ask first: more than can be served, all the same. */
    @Test
    void whoIsTickedFirstDoesNotLookForAllTheOthers() {
        final Share s = new Share(5);
        final Map<Integer, Integer> last = new HashMap<>();
        int worst = 0;
        for (int t = 0; t < 400; t++) {
            s.turn();
            int n = 0;
            for (int i = 0; i < 100; i++) {
                if (t - last.getOrDefault(i, -10) < 10 || !s.may(id(i))) continue;
                if (t > 30) worst = Math.max(worst, t - last.get(i));
                last.put(i, t);
                n++;
            }
            assertTrue(n <= 5, n + " looks in tick " + t);
        }
        assertTrue(worst <= 22, "one waited " + worst + " ticks from one look to the next");
    }

    @Test
    void whoAsksNoMoreHoldsNobodyUp() {
        final Share s = new Share(2);
        s.turn();
        for (int i = 0; i < 6; i++) s.may(id(i));
        // four wait, and are gone
        s.turn();
        s.turn();
        assertTrue(s.may(id(10)));
        assertTrue(s.may(id(11)));
        assertFalse(s.may(id(12)));
    }

    @Test
    void whatIsSparedIsNotTakenFromWhoeverWaits() {
        final Share s = new Share(2);
        s.turn();
        assertTrue(s.spare());
        assertTrue(s.may(id(1)));
        assertFalse(s.spare());
        assertFalse(s.may(id(2)));
        s.turn();
        assertTrue(s.spare(), "one is kept back for the one that waits, and one is left");
        assertFalse(s.spare());
        assertTrue(s.may(id(2)));
        assertFalse(s.may(id(3)));
    }
}
