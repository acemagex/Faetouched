package net.faetouched.fixes.fix.lithostitched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class IdentityMemoTest {

    /** A key like a density function record: equal by value, with a hash that says when it was asked for. */
    private record Key(String name, AtomicInteger hashed) {
        @Override
        public int hashCode() {
            hashed.incrementAndGet();
            return name.hashCode();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && k.name.equals(name);
        }
    }

    @Test
    void aKeyIsComputedOnceAndNeverHashed() {
        AtomicInteger hashed = new AtomicInteger();
        AtomicInteger computed = new AtomicInteger();
        Key key = new Key("pool/pick", hashed);
        IdentityMemo<Key> memo = new IdentityMemo<>(false);
        Double first = memo.computeIfAbsent(key, k -> (double) computed.incrementAndGet());
        Double second = memo.computeIfAbsent(key, k -> (double) computed.incrementAndGet());
        assertEquals(1.0, first);
        assertEquals(first, second);
        assertEquals(1, computed.get());
        assertEquals(0, hashed.get(), "the point of the fix: no hashCode call");
    }

    @Test
    void theWayWithoutBoxesSharesTheSameNotes() {
        AtomicInteger hashed = new AtomicInteger();
        AtomicInteger computed = new AtomicInteger();
        IdentityMemo<Key> memo = new IdentityMemo<>(false);
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i < 11; i++) { // more than the first arrays hold, so they grow twice
            keys.add(new Key("f" + i, hashed));
        }
        for (int again = 0; again < 2; again++) {
            for (int i = 0; i < keys.size(); i++) {
                final int wanted = i;
                assertEquals(i * 100.0 + 7, memo.value(keys.get(i), 7, (key, place) -> {
                    computed.incrementAndGet();
                    return wanted * 100.0 + place;
                }));
            }
        }
        assertEquals(11, computed.get());
        assertEquals(307.0, memo.computeIfAbsent(keys.get(3), k -> -1.0), "Lithostitched's own question finds the note too");
        assertEquals(0, hashed.get());
    }

    @Test
    void answersMatchAHashMapForAnyOrderOfKeys() {
        // Many keys, some equal but distinct, asked for in a mixed order: every answer is what the
        // original HashMap gives, since each key's value depends only on the key.
        AtomicInteger unused = new AtomicInteger();
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            keys.add(new Key("f" + (i % 25), unused));
        }
        IdentityMemo<Key> memo = new IdentityMemo<>(false);
        HashMap<Key, Double> original = new HashMap<>();
        for (int n = 0; n < 500; n++) {
            Key key = keys.get((n * 7 + n / 3) % keys.size());
            assertEquals(original.computeIfAbsent(key, k -> (double) k.name().hashCode()),
                    memo.computeIfAbsent(key, k -> (double) k.name().hashCode()));
        }
    }

    @Test
    void aNullResultIsNotRemembered() {
        AtomicInteger computed = new AtomicInteger();
        Key key = new Key("x", new AtomicInteger());
        IdentityMemo<Key> memo = new IdentityMemo<>(false);
        assertNull(memo.computeIfAbsent(key, k -> {
            computed.incrementAndGet();
            return null;
        }));
        assertEquals(5.0, memo.computeIfAbsent(key, k -> 5.0));
        assertEquals(1, computed.get());
    }

    @Test
    void verifyModeCountsADifferenceWhenTheFunctionIsNotDeterministic() {
        long checksBefore = IdentityMemo.VERIFIED.checks();
        long mismatchesBefore = IdentityMemo.VERIFIED.mismatches();
        Key key = new Key("steady", new AtomicInteger());
        IdentityMemo<Key> memo = new IdentityMemo<>(true);
        assertEquals(2.0, memo.computeIfAbsent(key, k -> 2.0));
        assertEquals(2.0, memo.computeIfAbsent(key, k -> 2.0));
        assertEquals(checksBefore + 2, IdentityMemo.VERIFIED.checks());
        assertEquals(mismatchesBefore, IdentityMemo.VERIFIED.mismatches());

        // A control: a function that answers differently each time must be caught.
        AtomicInteger calls = new AtomicInteger();
        Key drifting = new Key("drifting", new AtomicInteger());
        // Ours computes first (1.0), the original second (2.0): verify mode must answer with the original's.
        assertEquals(2.0, memo.computeIfAbsent(drifting, k -> (double) calls.incrementAndGet()));
        assertEquals(mismatchesBefore + 1, IdentityMemo.VERIFIED.mismatches());
    }
}
