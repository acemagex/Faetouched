package dev.acemagex.instinct.client.show;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What the debug view takes of a player's own frames, or of the ticks of their game, on the processor: over the last of them in which it did something. */
final class ShowCost {
    private static final int FRAMES = 200;

    private final long[] nanos = new long[FRAMES];
    private int measured;
    private long now;

    /** A frame begins: what was drawn before it is one more. */
    void frame() {
        if (now > 0) nanos[measured++ % FRAMES] = now;
        now = 0;
    }

    void add(final long since) {
        now += System.nanoTime() - since;
    }

    /** The words under {@code key}, given what else they need and then the mean, the worst and of how many. */
    Component say(final String key, final Object... with) {
        final int n = Math.min(measured, FRAMES);
        if (n == 0) return Component.translatable(key + "_nothing");
        long sum = 0;
        long worst = 0;
        for (int i = 0; i < n; i++) {
            sum += nanos[i];
            worst = Math.max(worst, nanos[i]);
        }
        final Object[] all = Arrays.copyOf(with, with.length + 3);
        all[with.length] = String.format(Locale.ROOT, "%.3f", sum / 1e6 / n);
        all[with.length + 1] = String.format(Locale.ROOT, "%.3f", worst / 1e6);
        all[with.length + 2] = n;
        return Component.translatable(key, all);
    }
}
