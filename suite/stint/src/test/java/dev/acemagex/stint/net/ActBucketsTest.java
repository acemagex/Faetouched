package dev.acemagex.stint.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Stint 0.9.0: how many acts a client may send (docs/data-formats-targets-and-sequences.md). */
class ActBucketsTest {

    private static int taken(final ActBuckets b, final UUID who, final int tries) {
        int n = 0;
        for (int i = 0; i < tries; i++) if (b.take(who)) n++;
        return n;
    }

    @Test
    void eachPlayerIsSpokenOfOnceAMinute() {
        final ActBuckets b = new ActBuckets();
        final UUID one = new UUID(0, 1);
        assertEquals(1, b.say(one, 5000));
        for (int t = 1; t < 1200; t++) assertEquals(0, b.say(one, 5000 + t));
        assertEquals(1, b.say(new UUID(0, 2), 5600), "another's acts are their own");
        assertEquals(1200, b.say(one, 6200), "the count covers what was left unsaid");
    }

    @Test
    void twentyAtOnceThenOneATick() {
        final ActBuckets b = new ActBuckets();
        final UUID one = new UUID(0, 1);
        final UUID two = new UUID(0, 2);
        assertEquals(20, taken(b, one, 30));
        assertEquals(20, taken(b, two, 30), "each player has a bucket of their own");
        assertEquals(0, taken(b, one, 5));
        for (int t = 0; t < 100; t++) {
            b.refill();
            assertEquals(1, taken(b, one, 30), "one a tick for one who never stops");
        }
        for (int t = 0; t < 7; t++) b.refill();
        assertEquals(7, taken(b, one, 30));
        for (int t = 0; t < 500; t++) b.refill();
        assertTrue(b.take(one));
        assertEquals(19, taken(b, one, 30), "a bucket never holds more than it starts with");
    }
}
