package dev.acemagex.stint.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Stint 0.16.3: what a player is told after a change of dimension. */
class RecountTest {

    @Test
    void anOrdinaryChangeForgetsAll() {
        assertEquals(new Recount(Set.of("a", "b"), Set.of()), Recount.of(Map.of("a", 1, "b", 3), Map.of()));
    }

    @Test
    void whatIsStillWatchedIsNeitherForgottenNorSentAgain() {
        assertEquals(new Recount(Set.of("b"), Set.of()), Recount.of(Map.of("a", 2, "b", 1), Map.of("a", 1)), "fewer chunks of it still count");
    }

    @Test
    void whatIsWatchedAndNotHeldIsSent() {
        assertEquals(new Recount(Set.of(), Set.of("c")), Recount.of(Map.of("a", 1), Map.of("a", 1, "c", 1)));
        assertEquals(new Recount(Set.of(), Set.of()), Recount.of(Map.of(), Map.of()));
    }
}
