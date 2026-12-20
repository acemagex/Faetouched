package dev.acemagex.stint.net;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How many {@code stint:act} payloads a client may send (Stint 0.9.0; 0.1.0's was 4 a tick): a bucket of {@link #SIZE} a
 * player, one back each tick, across every record. An act past it is dropped and counted. Server thread only.
 */
public final class ActBuckets {

    public static final int SIZE = 20;

    private final Map<UUID, Integer> spent = new HashMap<>();
    /** When each player's acts were last complained of, and how many were not taken since. */
    private final Map<UUID, long[]> said = new HashMap<>();
    static final int SAY_EVERY = 1200;

    /** Takes one act from the player's bucket; false when it is empty. */
    public boolean take(final UUID player) {
        final int used = spent.getOrDefault(player, 0);
        if (used >= SIZE) return false;
        spent.put(player, used + 1);
        return true;
    }

    /**
     * An act of this player's was not taken (too many, or unreadable): how many weren't since the last word about them,
     * or 0 when less than a minute has passed since it, and nothing is said.
     */
    public long say(final UUID player, final long now) {
        final long[] last = said.computeIfAbsent(player, u -> new long[] {now - SAY_EVERY, 0});
        last[1]++;
        if (now - last[0] < SAY_EVERY) return 0;
        final long n = last[1];
        last[0] = now;
        last[1] = 0;
        return n;
    }

    /** Between servers: their clocks are not one another's. */
    public void clear() {
        spent.clear();
        said.clear();
    }

    /** Each server tick: one act back for everyone. */
    public void refill() {
        spent.replaceAll((u, n) -> n - 1);
        spent.values().removeIf(n -> n <= 0);
    }
}
