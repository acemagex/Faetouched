package dev.acemagex.snag.look;

import java.util.concurrent.atomic.AtomicLongArray;

/** Counts how often something happened in the last two seconds. Any thread may count and ask. */
public final class Lately {

    private static final int PARTS = 5;
    private static final long PART = 500_000_000L;

    /** Each part holds the number of its half second in the upper bits and the count in the lower 24. */
    private final AtomicLongArray parts = new AtomicLongArray(PARTS);

    public void add() {
        add(System.nanoTime());
    }

    void add(final long now) {
        final long part = Math.floorDiv(now, PART);
        parts.updateAndGet((int) Math.floorMod(part, (long) PARTS), old -> (old >> 24 == part ? old : part << 24) + 1);
    }

    public int count() {
        return count(System.nanoTime());
    }

    int count(final long now) {
        final long part = Math.floorDiv(now, PART);
        int sum = 0;
        for (int i = 0; i < PARTS; i++) {
            final long value = parts.get(i);
            if (value != 0 && part - (value >> 24) < PARTS - 1) sum += (int) (value & 0xFFFFFF);
        }
        return sum;
    }
}
