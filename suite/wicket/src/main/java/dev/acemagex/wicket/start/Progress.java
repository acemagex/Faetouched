package dev.acemagex.wicket.start;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * How far the castle's start is. Its server writes down each step it reaches; between two of them the times of the last start
 * say how much is done. Asked by the game's drawing and fed by the thread that starts the castle.
 */
public final class Progress {

    /** What the castle's server is at, in order. */
    public enum Step { SERVER, MODS, NAMES, ROOM }

    private static final String AT = "step.txt", TOOK = "took.txt";
    private static final int ALL = Step.values().length;
    /** When each step but the first was reached, and when the castle stood, in ms: a start with about 280 mods. */
    private static final long[] USUAL = {17_500, 24_000, 37_000, 45_000};

    private final Path castle;
    private final long[] last, now = new long[ALL];
    private Step step = Step.SERVER;
    private long began;
    private boolean stands;

    public Progress(final Path castle) {
        this.castle = castle;
        this.last = last(castle);
    }

    /** In the castle's server. */
    public static void reach(final Path castle, final Step step) {
        try {
            Files.writeString(castle.resolve(AT), step.name());
        } catch (final IOException e) {
            // it is only for the picture: no reason to have no castle
        }
    }

    /** A process starts, perhaps not the first of this round. */
    public synchronized void begin(final long ms) throws IOException {
        Files.deleteIfExists(castle.resolve(AT));
        began = ms;
        step = Step.SERVER;
        stands = false;
    }

    public synchronized void look(final long ms) {
        final Step at;
        try {
            at = Step.valueOf(Files.readString(castle.resolve(AT)).strip());
        } catch (final IOException | IllegalArgumentException e) {
            return; // not there yet, or just being written
        }
        // one that was passed too quickly to be seen counts as reached now
        while (step.ordinal() < at.ordinal()) {
            now[step.ordinal()] = ms - began;
            step = Step.values()[step.ordinal() + 1];
        }
    }

    public synchronized void stands(final long ms) throws IOException {
        look(ms);
        stands = true;
        Arrays.fill(now, step.ordinal(), ALL, ms - began);
        Files.writeString(castle.resolve(TOOK), Arrays.stream(now).mapToObj(Long::toString).collect(Collectors.joining(" ")));
    }

    public synchronized Step step() {
        return step;
    }

    /** From 0 to 1, and 1 only once the castle stands. A step that takes longer than the last time stands still at its end. */
    public synchronized double at(final long ms) {
        if (stands) return 1;
        final int i = step.ordinal();
        final long from = i == 0 ? 0 : last[i - 1], reached = i == 0 ? 0 : now[i - 1];
        return Math.min(0.98, (double) (from + Math.clamp(ms - began - reached, 0, last[i] - from)) / last[ALL - 1]);
    }

    private static long[] last(final Path castle) {
        try {
            final long[] t = Arrays.stream(Files.readString(castle.resolve(TOOK)).strip().split(" ")).mapToLong(Long::parseLong).toArray();
            boolean sound = t.length == ALL && t[0] >= 0 && t[ALL - 1] > 0;
            for (int i = 1; sound && i < ALL; i++) sound = t[i] >= t[i - 1];
            if (sound) return t;
        } catch (final IOException | NumberFormatException e) {
            // the first start, or a file that somebody changed
        }
        return USUAL.clone();
    }
}
