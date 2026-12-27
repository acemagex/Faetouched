package dev.acemagex.instinct.core.show;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A {@link Past} held as it was when someone stopped, and the tick of it that they look at: the newest at first. */
public final class Rewind {
    private static final double SECOND = 20;
    /** A key held down waits so many ticks, then goes a tick in a tick, and after so many faster. */
    private static final int WAITS = 7;
    private static final int FAST = 40;
    private static final int FASTER = 5;

    private final List<Past.Frame> frames;
    private final int stopped;
    private int at;
    private int of = -1;
    private List<Integer> changes = List.of();

    /** @param past not empty */
    public Rewind(final Past past) {
        frames = past.frames();
        stopped = past.now();
        at = frames.size() - 1;
    }

    /** How many ticks a key takes one along in the tick for which it is held down, counted from one. */
    public static int steps(final int held) {
        return held == 1 ? 1 : held <= WAITS ? 0 : held <= FAST ? 1 : FASTER;
    }

    public List<Past.Frame> frames() {
        return frames;
    }

    public Past.Frame frame() {
        return frames.get(at);
    }

    public int at() {
        return at;
    }

    /** Seconds from this tick to when it was stopped. */
    public double ago() {
        return (stopped - frame().tick()) / SECOND;
    }

    /** The same of the oldest kept. */
    public double reaches() {
        return (stopped - frames.get(0).tick()) / SECOND;
    }

    public void step(final int by) {
        at = Math.max(0, Math.min(frames.size() - 1, at + by));
    }

    /** To the next change of a creature's state after this tick, or to the last before it with -1; where there is none, to that end of it all. */
    public void change(final int way, final int creature) {
        int to = way < 0 ? 0 : frames.size() - 1;
        for (final int c : changes(creature)) {
            if (way < 0 && c < at) to = c;
            if (way > 0 && c > at) {
                to = c;
                break;
            }
        }
        at = to;
    }

    /** The ticks, as places in {@link #frames}, in which a creature was first seen in another state than before, in the same one entered anew, held still or let go on, or no more at all. */
    public List<Integer> changes(final int creature) {
        if (creature == of) return changes;
        final List<Integer> found = new ArrayList<>();
        Shot was = null;
        for (int i = 0; i < frames.size(); i++) {
            final Shot is = frames.get(i).shots().get(creature);
            if (is == was) continue;
            if (was != null && (is == null || differ(was.now(), is.now()))) found.add(i);
            was = is;
        }
        of = creature;
        changes = List.copyOf(found);
        return changes;
    }

    private static boolean differ(final Shot.Now a, final Shot.Now b) {
        if (a == null || b == null) return a != b;
        return a.since() != b.since() || !Objects.equals(a.state(), b.state()) || !Objects.equals(a.still(), b.still());
    }

    /** The last creature that was known of, or -1. */
    public int last() {
        for (int i = frames.size() - 1; i >= 0; i--) for (final int id : frames.get(i).shots().keySet()) return id;
        return -1;
    }

    public boolean knows(final int creature) {
        for (final Past.Frame f : frames) if (f.shots().containsKey(creature)) return true;
        return false;
    }
}
