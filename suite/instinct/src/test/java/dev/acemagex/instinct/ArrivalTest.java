package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Arrival;
import dev.acemagex.instinct.way.Arrival.Step;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Three kinds of places, each there or not; what is looked for is found at a look that the test names. */
class ArrivalTest {
    private String near;
    private String out;
    private String under;
    private final List<Step> steps = new ArrayList<>();

    /** Goes on until one comes or nobody does. Gives by which step. */
    private Step come(final Arrival a) {
        steps.clear();
        while (steps.size() < 200) {
            final Arrival.Next<String> n = a.next(false, () -> near, () -> out, () -> under);
            steps.add(n.step());
            switch (n.step()) {
                case NEAR -> assertEquals(near, n.at());
                case FAR -> assertEquals(out, n.at());
                case GROUND -> assertEquals(under, n.at());
                case NOBODY -> assertEquals(null, n.at());
                default -> {
                    assertEquals(null, n.at());
                    continue;
                }
            }
            return n.step();
        }
        throw new AssertionError("a call that never ends: " + steps);
    }

    private long count(final Step s) {
        return steps.stream().filter(s::equals).count();
    }

    @Test
    void nearAndUnseenComesFirst() {
        near = "near";
        out = "out";
        under = "under";
        assertEquals(Step.NEAR, come(new Arrival(true, true)));
        assertEquals(1, steps.size(), "it waits though there is a place");
    }

    @Test
    void whileWaysNearByAreLookedAlongItWaits() {
        out = "out";
        under = "under";
        final Arrival a = new Arrival(true, true);
        for (int i = 0; i < 50; i++) assertEquals(Step.WAIT, a.next(true, () -> near, () -> out, () -> under).step());
        near = "near";
        assertEquals(Step.NEAR, a.next(true, () -> near, () -> out, () -> under).step());
    }

    @Test
    void fartherOffOnlyAfterTheWait() {
        out = "out";
        under = "under";
        final Arrival a = new Arrival(true, true);
        assertEquals(Step.FAR, come(a));
        assertEquals(Arrival.WAITS + 1, steps.size());
        assertEquals(Arrival.SEEKS, count(Step.SEEK_FAR));
        assertEquals(Step.FAR, come(a), "the next one");
        assertEquals(1, steps.size(), "it waits anew for each one that comes from farther off");
        near = "near";
        assertEquals(Step.NEAR, come(a), "near by goes first again as soon as it can");
    }

    @Test
    void outOfTheGroundOnlyWhenNothingElseIsLeft() {
        under = "under";
        final Arrival a = new Arrival(true, true);
        assertEquals(Step.GROUND, come(a));
        assertEquals(Arrival.WAITS + 1, steps.size());
        assertEquals(0, count(Step.SEEK_GROUND), "it looks for ground though it has some");
        out = "out";
        assertEquals(Step.FAR, come(a), "somebody turned away meanwhile");
    }

    @Test
    void withNoGroundKnownItLooksForSome() {
        final Arrival a = new Arrival(true, true);
        assertEquals(Step.NOBODY, come(a));
        assertEquals(Arrival.SEEKS, count(Step.SEEK_FAR));
        assertEquals(Arrival.SEEKS, count(Step.SEEK_GROUND));
        assertTrue(steps.size() <= Arrival.WAITS + Arrival.SEEKS + 1, "the call lasts " + steps.size() + " ticks longer");
        under = "under";
        assertEquals(Step.GROUND, come(a));
    }

    @Test
    void aTaskThatAllowsNeitherOnlyWaits() {
        out = "out";
        under = "under";
        assertEquals(Step.NOBODY, come(new Arrival(false, false)));
        assertEquals(Arrival.WAITS, count(Step.WAIT));
        assertEquals(Arrival.WAITS + 1, steps.size());
        assertEquals(Step.GROUND, come(new Arrival(false, true)));
        assertEquals(Step.FAR, come(new Arrival(true, false)));
    }

    @Test
    void eachThatComesNearIsWaitedForAnew() {
        near = "near";
        final Arrival a = new Arrival(false, false);
        come(a);
        near = null;
        come(a);
        assertEquals(Arrival.WAITS, count(Step.WAIT));
        near = "near";
        come(a);
        near = null;
        come(a);
        assertEquals(Arrival.WAITS, count(Step.WAIT));
    }
}
