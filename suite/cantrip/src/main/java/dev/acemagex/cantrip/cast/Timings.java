package dev.acemagex.cantrip.cast;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * How long a client's casts took to be seen, for {@code /cantrip timing} [the sketch of 0.4.0, section 1]: from the press to
 * the first frame that shows it on the HUD, to the first effect drawn, to the server's answer, and to the first hurt it
 * caused. The last 50 that were cast at the press: one that waited its turn says nothing of the delay. Names no game; times are
 * given to it in nanoseconds.
 */
public final class Timings {

    public enum What { HUD, EFFECT, ANSWER, HURT }

    private static final int KEPT = 50;
    private static final long TOO_LATE = 3_000_000_000L;
    /** A hurt and the answer to its press leave the server in one moment: further apart than this, it is another's. */
    private static final long TOGETHER = 100_000_000L;

    private static final class Press {
        final int number;
        final long at;
        final boolean hurts;
        final long[] took = {-1, -1, -1, -1};

        Press(final int number, final long at, final boolean hurts) {
            this.number = number;
            this.at = at;
            this.hurts = hurts;
        }

        long took(final What what) {
            return took[what.ordinal()];
        }
    }

    private final Deque<Press> presses = new ArrayDeque<>();

    /**
     * A press shown as a cast.
     *
     * @param at    when the button went down, not when it was acted on
     * @param hurts whether it strikes in the moment it is cast: a bolt's flight and a zone's or a pool's first pulse are no delay
     */
    public void press(final int number, final long at, final boolean hurts) {
        presses.addLast(new Press(number, at, hurts));
        while (presses.size() > KEPT) presses.removeFirst();
    }

    /** The server's answer to a press; {@code cast} false: it was kept or refused, and is no cast to time. */
    public void answer(final int number, final boolean cast, final long now) {
        if (!cast) presses.removeIf(p -> p.number == number);
        for (final Press p : presses) if (p.number == number) set(p, What.ANSWER, now);
    }

    /** The HUD or an effect seen: the latest press's, if it still waits for it. */
    public void seen(final What what, final long now) {
        final Press p = presses.peekLast();
        if (p != null) set(p, what, now);
    }

    /** A spell of this player's hurt someone: the oldest press's that strikes at once and was answered just now, or not yet. */
    public void hurt(final long now) {
        for (final Press p : presses) {
            if (!waitsForHurt(p, now)) continue;
            set(p, What.HURT, now);
            return;
        }
    }

    private static boolean waitsForHurt(final Press p, final long now) {
        return p.hurts && p.took(What.HURT) < 0 && now - p.at <= TOO_LATE && (p.took(What.ANSWER) < 0 || now - p.at - p.took(What.ANSWER) <= TOGETHER);
    }

    private static void set(final Press p, final What what, final long now) {
        if (p.took[what.ordinal()] < 0 && now - p.at <= TOO_LATE) p.took[what.ordinal()] = now - p.at;
    }

    /** Whether a press still waits to be seen so. */
    public boolean waits(final What what, final long now) {
        if (what == What.HURT) return presses.stream().anyMatch(p -> waitsForHurt(p, now));
        final Press p = presses.peekLast();
        return p != null && p.took(what) < 0 && now - p.at <= TOO_LATE;
    }

    /** The least, the middle and the most, in milliseconds, of what was seen; empty for nothing. */
    public List<Integer> of(final What what) {
        final List<Long> all = new ArrayList<>();
        for (final Press p : presses) if (p.took(what) >= 0) all.add(p.took(what));
        if (all.isEmpty()) return List.of();
        all.sort(null);
        return List.of(ms(all.get(0)), ms(all.get(all.size() / 2)), ms(all.get(all.size() - 1)));
    }

    private static int ms(final long nanos) {
        return (int) Math.round(nanos / 1_000_000.0);
    }

    public int count() {
        return presses.size();
    }

    public void clear() {
        presses.clear();
    }
}
