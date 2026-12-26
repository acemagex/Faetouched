package dev.acemagex.instinct.world;

import java.util.Locale;

/** What the minds take of the server's time, over the last ten seconds. Server thread. */
public final class Cost {
    private static final int TICKS = 200;
    private static final long[] NANOS = new long[TICKS];
    private static final int[] LIVES = new int[TICKS];
    private static final int[] THOUGHTS = new int[TICKS];
    private static int at;
    private static int filled;

    private Cost() {
    }

    static void add(final long nanos) {
        NANOS[at] += nanos;
        LIVES[at]++;
    }

    /** What the groups take beside their creatures' own. */
    static void packs(final long nanos) {
        NANOS[at] += nanos;
    }

    static void thought() {
        THOUGHTS[at]++;
    }

    /** The server's tick is over. */
    static void turn() {
        at = (at + 1) % TICKS;
        filled = Math.min(TICKS - 1, filled + 1);
        NANOS[at] = 0;
        LIVES[at] = 0;
        THOUGHTS[at] = 0;
    }

    public static void reset() {
        for (int i = 0; i < TICKS; i++) {
            NANOS[i] = 0;
            LIVES[i] = 0;
            THOUGHTS[i] = 0;
        }
        at = 0;
        filled = 0;
    }

    /** Averages of the whole ticks measured: milliseconds a tick in all, the worst tick, microseconds a creature, creatures. */
    public record Report(int ticks, double ms, double worst, double each, double creatures, double thoughts) {
        public String say() {
            return String.format(Locale.ROOT, "%.1f creatures with a mind take %.3f ms of a tick (at worst %.3f ms), %.1f microseconds each; %.1f think in a tick; over %d ticks", creatures, ms, worst, each, thoughts, ticks);
        }
    }

    public static Report report() {
        long sum = 0;
        long worst = 0;
        long lives = 0;
        long thoughts = 0;
        for (int i = 1; i <= filled; i++) {
            final int k = Math.floorMod(at - i, TICKS);
            sum += NANOS[k];
            worst = Math.max(worst, NANOS[k]);
            lives += LIVES[k];
            thoughts += THOUGHTS[k];
        }
        final double n = Math.max(1, filled);
        return new Report(filled, sum / n / 1e6, worst / 1e6, lives == 0 ? 0 : sum / 1e3 / lives, lives / n, thoughts / n);
    }
}
