package dev.acemagex.tendon.client;

/** How long Tendon works in a frame, counted all the time (two clock reads a drawing) and shown by a command. Client thread. Internal. */
final class Cost {

    private static final int FRAMES = 120;
    private static final long[] NANOS = new long[FRAMES];
    private static final int[] WORKED = new int[FRAMES];
    private static final int[] DRAWN = new int[FRAMES];
    private static int at;
    private static int full;

    private Cost() {}

    /** Begins a frame; what the one before took, in nanoseconds. */
    static long frame() {
        final long before = NANOS[at];
        at = (at + 1) % FRAMES;
        full = Math.min(full + 1, FRAMES - 1);
        NANOS[at] = 0;
        WORKED[at] = 0;
        DRAWN[at] = 0;
        return before;
    }

    static void spent(final long nanos) {
        NANOS[at] += nanos;
        DRAWN[at]++;
    }

    static void worked() {
        WORKED[at]++;
    }

    /** The last frames, the running one left out: {mean ms, worst ms, creatures a frame, drawings a frame, frames}. */
    static double[] report() {
        long all = 0;
        long worst = 0;
        long creatures = 0;
        long drawings = 0;
        for (int i = 1; i <= full; i++) {
            final int k = Math.floorMod(at - i, FRAMES);
            all += NANOS[k];
            worst = Math.max(worst, NANOS[k]);
            creatures += WORKED[k];
            drawings += DRAWN[k];
        }
        final double n = Math.max(1, full);
        return new double[] {all / n / 1e6, worst / 1e6, creatures / n, drawings / n, full};
    }
}
