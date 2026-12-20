package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Stint 0.9.0: who holds a record, one player or a party (docs/api-sketch-live-sessions.md, 2.4). */
class HoldersTest {

    private static UUID id(final String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private final Set<String> running = new HashSet<>(Set.of("a", "b", "c"));
    private final Holders<String> h = new Holders<>();

    private boolean join(final String who, final int cap) {
        if (!h.room(id(who), cap, running::contains)) return false;
        h.put(id(who), who);
        return true;
    }

    @Test
    void aPartyFillsToItsCapInTheOrderTheyJoined() {
        assertTrue(join("b", 2));
        assertTrue(join("a", 2));
        assertFalse(join("c", 2));
        assertTrue(join("a", 2), "one who holds it already always may");
        assertEquals(List.of("b", "a"), h.players());
        assertEquals("b", h.first().orElseThrow());
        assertTrue(h.remove(id("b")));
        assertFalse(h.remove(id("b")));
        assertTrue(join("c", 2), "one leaving frees one place");
        assertEquals(List.of("a", "c"), h.players());
        h.remove(id("a"));
        h.remove(id("c"));
        assertTrue(h.isEmpty());
    }

    @Test
    void aHolderWhoseSessionNoLongerRunsMakesRoom() {
        assertTrue(join("a", 1));
        assertFalse(join("b", 1));
        running.remove("a");
        assertTrue(join("b", 1));
        assertEquals(List.of("b"), h.players());
    }
}
