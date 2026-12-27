package dev.acemagex.instinct.client.show;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What the debug view takes of a player's own frames, on the processor: over the last of them in which it drew something. */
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

    Component say() {
        final int n = Math.min(measured, FRAMES);
        if (n == 0) return Component.translatable("instinct.show.drew_nothing");
        long sum = 0;
        long worst = 0;
        for (int i = 0; i < n; i++) {
            sum += nanos[i];
            worst = Math.max(worst, nanos[i]);
        }
        return Component.translatable("instinct.show.drew", String.format(Locale.ROOT, "%.3f", sum / 1e6 / n), String.format(Locale.ROOT, "%.3f", worst / 1e6), n);
    }
}
