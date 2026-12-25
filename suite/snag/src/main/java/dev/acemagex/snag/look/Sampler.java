package dev.acemagex.snag.look;

import java.lang.management.ThreadInfo;
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Looks at the drawing thread and the world's thread again and again for some seconds, whether they are late or not, to
 * see where their time goes. It runs on the watcher's thread and only while somebody asked for it, and hands each look on at
 * once: thousands of stacks kept would fill Java's memory and make the pauses Snag looks for.
 */
public final class Sampler {

    /** What one thread did. {@code worked} is the time it spent inside its beats, in nanoseconds. */
    public record Part(long beats, long worked) {
    }

    /** Gets everything on the watcher's thread, so it has to be quick. */
    public interface Sink {
        void look(Beat.Kind kind, Look look);

        void done(Result result);
    }

    /**
     * @param helpers processor time in nanoseconds of all other threads, by name without numbers
     * @param stopped nanoseconds in which Java had stopped all threads, or -1 when it doesn't tell
     */
    public record Result(double seconds, Part picture, Part world, Map<String, Long> helpers, long stopped, long stops) {
    }

    private static final long EVERY = 8_000_000L;

    private final Beat picture;
    private final Beat world;
    private final SplittableRandom random = new SplittableRandom();
    private final Map<Long, Long> before;
    private final long[] counts;
    private final long began;
    private final long stopped;
    private final long stops;
    private final long until;
    private final Watcher watcher;
    private final Senses senses;
    private final Sink sink;

    private Sampler(final Watcher watcher, final Beat picture, final Beat world, final long length, final Sink sink) {
        this.watcher = watcher;
        this.picture = picture;
        this.world = world;
        this.sink = sink;
        senses = watcher.senses();
        began = senses.now();
        stopped = senses.stopped();
        stops = senses.stops();
        until = began + length;
        before = times();
        counts = new long[] {picture.count(), picture.worked(), world.count(), world.worked()};
    }

    /** Starts at once, or answers false when another one is still running. */
    public static boolean start(final Watcher watcher, final Beat picture, final Beat world, final long length, final Sink sink) {
        if (watcher.isBeside()) return false;
        final Sampler sampler = new Sampler(watcher, picture, world, length, sink);
        watcher.beside(sampler::look);
        return true;
    }

    private long look(final long now) {
        if (now >= until) {
            watcher.beside(null);
            sink.done(result(now));
            return EVERY;
        }
        one(picture, now);
        one(world, now);
        // An even step could fall into the rhythm of the frames and always meet the same part of them.
        return EVERY / 2 + random.nextLong(EVERY);
    }

    private void one(final Beat beat, final long now) {
        final Thread thread = beat.thread();
        final long since = beat.since();
        if (since == 0 || thread == null) return;
        final Look look = senses.glance(thread, now);
        if (beat.since() == since && look.stack().length > 0) sink.look(beat.kind(), look);
    }

    private Result result(final long now) {
        final Map<String, Long> helpers = new HashMap<>();
        final Map<Long, String> names = names();
        times().forEach((id, time) -> {
            final long spent = time - before.getOrDefault(id, 0L);
            if (spent > 0 && !isBeat(id) && names.containsKey(id)) helpers.merge(names.get(id), spent, Long::sum);
        });
        return new Result((now - began) / 1e9, new Part(picture.count() - counts[0], picture.worked() - counts[1]), new Part(world.count() - counts[2], world.worked() - counts[3]), helpers, senses.tellsStops() ? senses.stopped() - stopped : -1, senses.stops() - stops);
    }

    private boolean isBeat(final long id) {
        return isOf(picture.thread(), id) || isOf(world.thread(), id);
    }

    private static boolean isOf(final Thread thread, final long id) {
        return thread != null && thread.threadId() == id;
    }

    private static Map<Long, Long> times() {
        final Map<Long, Long> times = new HashMap<>();
        for (final long id : Beat.THREADS.getAllThreadIds()) times.put(id, Beat.THREADS.getThreadCpuTime(id));
        return times;
    }

    private static Map<Long, String> names() {
        final Map<Long, String> names = new HashMap<>();
        for (final ThreadInfo info : Beat.THREADS.getThreadInfo(Beat.THREADS.getAllThreadIds())) {
            if (info != null) names.put(info.getThreadId(), kind(info.getThreadName()));
        }
        return names;
    }

    /** "Worker-Main-12" and "Worker-Main-3" are the same kind of thread. A number inside a name ("c2me") stays. */
    static String kind(final String name) {
        return name.replaceAll("[\\s#(\\[:@-]+\\d+[)\\]]*(?![A-Za-z0-9])|(?<=[a-z])\\d+$", "").trim();
    }
}
