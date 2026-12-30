package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What was in the hand of late (0.24.0): for a chip that arrives after its tool was put away. */
class HandsTest {

    private static final UUID ME = new UUID(1, 1);
    private static final UUID YOU = new UUID(2, 2);

    private final Hands<String> hands = new Hands<>(String::equals, s -> s);

    @Test
    void whatWasPutAwayCountsForAMomentAndNoLonger() {
        for (int t = 0; t < 100; t++) hands.see(ME, "saw", t);
        for (int t = 100; t < 110; t++) hands.see(ME, "stick", t);
        assertEquals(List.of("stick", "saw"), hands.lately(ME, 99 + Hands.LATE, Hands.LATE));
        assertEquals(List.of("stick"), hands.lately(ME, 100 + Hands.LATE, Hands.LATE));
        assertEquals(List.of(), hands.lately(YOU, 100, Hands.LATE), "each hand is its player's own");
    }

    @Test
    void severalSlotsInAMomentAreAllRemembered() {
        hands.see(ME, "saw", 1);
        hands.see(ME, "stick", 2);
        hands.see(ME, "bread", 3);
        assertEquals(List.of("bread", "stick", "saw"), hands.lately(ME, 4, Hands.LATE), "the wheel turned past one to another");
    }

    @Test
    void nothingIsKeptOfOneWhoIsNoLongerAtWork() {
        hands.see(ME, "saw", 1);
        hands.forget(2 + Hands.LATE + Hands.SLOW);
        assertEquals(List.of(), hands.lately(ME, 1, Hands.LATE));
    }

    @Test
    void aSlowConnectionGetsThatMuchMoreAndNoEndOfIt() {
        assertEquals(Hands.LATE, Hands.late(0));
        assertEquals(Hands.LATE + 3, Hands.late(140));
        assertEquals(Hands.LATE + Hands.SLOW, Hands.late(60_000));
        hands.see(ME, "saw", 1);
        hands.see(ME, "stick", 8);
        hands.forget(8);
        assertEquals(List.of("stick"), hands.lately(ME, 8, Hands.late(0)));
        assertEquals(List.of("stick", "saw"), hands.lately(ME, 8, Hands.late(140)));
    }
}
