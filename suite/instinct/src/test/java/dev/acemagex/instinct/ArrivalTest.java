package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Arrival;
import dev.acemagex.instinct.way.Arrival.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Three kinds of places, each there or not; what is looked for is found at a look that the test names. */
class ArrivalTest {
    private String near;
    private String out;
    private String under;
    /** Whether somebody stands in those two. */
    private boolean taken;
    /** Whether one who is given a place comes there. */
    private boolean comes = true;
    private final List<Step> steps = new ArrayList<>();

    private Arrival.Places<String> places(final Supplier<String> of) {
        return new Arrival.Places<>() {
            @Override
            public String free() {
                return taken ? null : of.get();
            }

            @Override
            public boolean taken() {
                return taken && of.get() != null;
            }
        };
    }

    /** Goes on until one comes or nobody does. Gives by which step. */
    private Step come(final Arrival a) {
        steps.clear();
        while (steps.size() < 200) {
            final Arrival.Next<String> n = a.next(false, () -> near, places(() -> out), places(() -> under));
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
            if (n.step() == Step.NOBODY) return n.step();
            if (!comes && n.step() == Step.NEAR) continue;
            a.came(n.step());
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
        for (int i = 0; i < 50; i++) assertEquals(Step.WAIT, a.next(true, () -> near, places(() -> out), places(() -> under)).step());
        near = "near";
        assertEquals(Step.NEAR, a.next(true, () -> near, places(() -> out), places(() -> under)).step());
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
    void aNearPlaceWhereNobodyCanComeHoldsNobodyUp() {
        near = "behind a leg, where a cow stands";
        comes = false;
        assertEquals(Step.NOBODY, come(new Arrival(false, false)));
        assertEquals(Arrival.WAITS, count(Step.NEAR));
        assertEquals(2 * Arrival.WAITS + 1, steps.size());
        out = "out";
        final Arrival a = new Arrival(true, true);
        assertEquals(Step.FAR, come(a));
        assertEquals(Step.FAR, come(a));
        assertEquals(1, steps.size(), "it is tried anew for each");
    }

    @Test
    void whoeverStandsInTheLastPlaceIsWaitedForAWhile() {
        out = "out";
        under = "under";
        final Arrival a = new Arrival(true, true);
        come(a);
        taken = true;
        for (int i = 0; i < Arrival.STANDS; i++) assertEquals(Step.WAIT, a.next(false, () -> near, places(() -> out), places(() -> under)).step());
        assertEquals(Step.NOBODY, come(a), "it waits for ever");
        assertEquals(Arrival.SEEKS, count(Step.SEEK_GROUND), "it gives up without a look for ground");
        taken = false;
        assertEquals(Step.FAR, come(a));
        out = null;
        taken = true;
        assertEquals(Step.WAIT, a.next(false, () -> near, places(() -> out), places(() -> under)).step(), "it waits no more once one has come");
        taken = false;
        assertEquals(Step.GROUND, come(a));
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
