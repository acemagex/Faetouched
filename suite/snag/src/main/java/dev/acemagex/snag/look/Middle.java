package dev.acemagex.snag.look;

import java.util.Arrays;

/**
 * The middle one of the last 63 values. Unlike an average it stays where it is when one of them is far off, so a late
 * picture can be told from those around it. Only one thread adds; any may ask.
 */
final class Middle {

    private static final int KEPT = 63;

    private final long[] order = new long[KEPT];
    private final long[] sorted = new long[KEPT];
    private int filled;
    private int oldest;
    private volatile long middle;

    Middle(final long first) {
        middle = first;
    }

    void add(final long value) {
        int at;
        if (filled < KEPT) {
            at = filled++;
        } else {
            at = Arrays.binarySearch(sorted, order[oldest]);
        }
        order[oldest] = value;
        oldest = (oldest + 1) % KEPT;
        // The gap that the oldest one leaves moves to where the new one belongs.
        while (at > 0 && sorted[at - 1] > value) sorted[at] = sorted[--at];
        while (at + 1 < filled && sorted[at + 1] < value) sorted[at] = sorted[++at];
        sorted[at] = value;
        middle = sorted[filled / 2];
    }

    /** Whether it has seen enough to say what is usual. */
    boolean settled() {
        return filled > KEPT / 2;
    }

    long get() {
        return middle;
    }
}
