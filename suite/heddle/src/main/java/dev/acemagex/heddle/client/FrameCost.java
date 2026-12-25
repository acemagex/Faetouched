package dev.acemagex.heddle.client;

import java.util.Arrays;

/** The time a part of the drawing took in each of the last frames (0.27.0), for the test command. Plain, tested without a game. Internal. */
final class FrameCost {

    static final int FRAMES = 240;

    private final long[] taken = new long[FRAMES];
    private int next;
    private int frames;

    void add(final long nanos) {
        taken[next] = nanos;
        next = (next + 1) % FRAMES;
        frames = Math.min(frames + 1, FRAMES);
    }

    void clear() {
        next = 0;
        frames = 0;
    }

    int frames() {
        return frames;
    }

    /** The middle one, in milliseconds: a single slow frame, such as the first, doesn't move it. */
    double middle() {
        if (frames == 0) return 0;
        final long[] sorted = Arrays.copyOf(taken, frames);
        Arrays.sort(sorted);
        return sorted[frames / 2] / 1e6;
    }
}
