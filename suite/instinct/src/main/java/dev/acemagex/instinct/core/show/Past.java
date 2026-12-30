package dev.acemagex.instinct.core.show;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The last {@link #TICKS} ticks of the creatures someone has pinned: for each tick the looks they had of them by then, and where
 * all stood that those looks speak of. Looks share what did not change, so this takes about as much as came in; it never takes
 * more than it was given, and lets go of its oldest ticks for that.
 */
public final class Past {
    /** Thirty seconds. */
    public static final int TICKS = 600;
    /** What it may take in memory, by {@link Weight}'s count. */
    public static final int BYTES = 8 << 20;

    private static final int FRAME = 64;
    private static final int MAP = 48;
    private static final int ENTRY = 40;
    private static final int POSE = 56;

    /**
     * One tick.
     *
     * @param tick counted by this, and only while the game's own time goes on
     * @param time the level's
     * @param adds what it takes beyond the one before
     */
    public record Frame(int tick, long time, Map<Integer, Shot> shots, Map<Integer, Pose> poses, int adds) {
    }

    private final int most;
    private final List<Frame> frames = new ArrayList<>();
    private int now;
    private long time = Long.MIN_VALUE;
    /** What the oldest takes in whole: what it shares with those before it is its own once they are gone. */
    private int first;
    /** What all others add. */
    private int others;

    public Past(final int most) {
        this.most = most;
    }

    /** A tick of the player's game. Where the level's time stands still, no tick went by. */
    public void tick(final long time) {
        if (time != this.time) now++;
        this.time = time;
        while (!frames.isEmpty() && now - frames.get(0).tick >= TICKS) drop();
    }

    /** What is known in this tick. What was kept of the same tick before gives way. */
    public void keep(final Map<Integer, Shot> shots, final Map<Integer, Pose> poses) {
        if (!frames.isEmpty() && last().tick == now) {
            final Frame gone = frames.remove(frames.size() - 1);
            if (frames.isEmpty()) first = 0;
            else others -= gone.adds;
        }
        final Frame before = frames.isEmpty() ? null : last();
        final Map<Integer, Shot> s = before != null && same(shots, before.shots) ? before.shots : Map.copyOf(shots);
        final Map<Integer, Pose> p;
        if (before == null) p = Map.copyOf(poses);
        else if (before.poses.equals(poses)) p = before.poses;
        else {
            final Map<Integer, Pose> shared = new HashMap<>(poses);
            shared.replaceAll((id, is) -> is.equals(before.poses.get(id)) ? before.poses.get(id) : is);
            p = Map.copyOf(shared);
        }
        final Frame bare = new Frame(now, time, s, p, 0);
        final int adds = weighs(bare, before);
        frames.add(new Frame(now, time, s, p, adds));
        if (before == null) first = adds;
        else others += adds;
        while (bytes() > most && frames.size() > 1) drop();
    }

    private static boolean same(final Map<Integer, Shot> a, final Map<Integer, Shot> b) {
        if (a.size() != b.size()) return false;
        for (final Map.Entry<Integer, Shot> e : a.entrySet()) if (b.get(e.getKey()) != e.getValue()) return false;
        return true;
    }

    private static int weighs(final Frame f, final Frame before) {
        int n = FRAME;
        if (before == null || f.shots != before.shots) {
            n += MAP;
            for (final Map.Entry<Integer, Shot> e : f.shots.entrySet()) n += ENTRY + Weight.of(e.getValue(), before == null ? null : before.shots.get(e.getKey()));
        }
        if (before == null || f.poses != before.poses) {
            n += MAP;
            for (final Map.Entry<Integer, Pose> e : f.poses.entrySet()) n += ENTRY + (before != null && before.poses.get(e.getKey()) == e.getValue() ? 0 : POSE);
        }
        return n;
    }

    private void drop() {
        frames.remove(0);
        if (frames.isEmpty()) {
            first = others = 0;
            return;
        }
        others -= frames.get(0).adds;
        first = weighs(frames.get(0), null);
    }

    public void clear() {
        frames.clear();
        first = others = 0;
    }

    public boolean isEmpty() {
        return frames.isEmpty();
    }

    /** About what it takes in memory. */
    public int bytes() {
        return first + others;
    }

    /** All of it, oldest first, as it is now. */
    public List<Frame> frames() {
        return List.copyOf(frames);
    }

    public int size() {
        return frames.size();
    }

    /** This tick, by its own count. */
    int now() {
        return now;
    }

    private Frame last() {
        return frames.get(frames.size() - 1);
    }
}
