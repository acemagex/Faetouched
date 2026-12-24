package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import java.util.ArrayList;
import java.util.List;

/**
 * The hitches of one session. Hitches close together with the same cause become one entry, and what happened while a
 * loading screen was up is only counted.
 */
public final class Diary {

    private static final long TOGETHER = 15_000L;
    private static final int MOST = 2_000;

    /**
     * One hitch, or some with the same cause close together. {@code first} and {@code last} are clock times in
     * milliseconds, the lengths nanoseconds. {@code example} is a look at the longest one, or null.
     */
    public record Entry(Beat.Kind kind, long first, long last, int times, long shortest, long longest, long total, Verdict verdict, Around around, Look example) {

        private Entry with(final long at, final Hitch hitch, final Verdict its, final Look look) {
            final long length = hitch.late().length();
            final boolean worst = length > longest;
            return new Entry(kind, first, at, times + 1, Math.min(shortest, length), Math.max(longest, length), total + length, worst ? its : verdict, around, worst ? look : example);
        }
    }

    private final long started = System.currentTimeMillis();
    private final List<Entry> entries = new ArrayList<>();
    private Hitch lastPicture;
    private int whileLoading;
    private int onPurpose;
    private int dropped;

    /** @param at the clock time at which the hitch began */
    public synchronized void add(final long at, final Hitch hitch, final Verdict verdict) {
        if (verdict.why() == Why.ON_PURPOSE) {
            onPurpose++;
            return;
        }
        if (hitch.late().around().loading()) {
            whileLoading++;
            return;
        }
        // A stop of the whole program holds up the picture and the world at once: one hitch, not two.
        final boolean stop = verdict.why() == Why.MEMORY || verdict.why() == Why.STANDSTILL;
        if (hitch.late().kind() == Beat.Kind.PICTURE) lastPicture = hitch;
        else if (stop && lastPicture != null && lastPicture.late().start() < hitch.late().end() && lastPicture.late().end() > hitch.late().start()) return;

        final Look look = example(hitch, verdict);
        for (int i = entries.size() - 1; i >= 0 && i >= entries.size() - 4; i--) {
            final Entry old = entries.get(i);
            if (old.kind() == hitch.late().kind() && at - old.last() <= TOGETHER && old.verdict().same(verdict)) {
                entries.set(i, old.with(at, hitch, verdict, look));
                return;
            }
        }
        if (entries.size() >= MOST) {
            dropped++;
            return;
        }
        final long length = hitch.late().length();
        entries.add(new Entry(hitch.late().kind(), at, at, 1, length, length, length, verdict, hitch.late().around(), look));
    }

    /** The middle one of the looks: the first and the last often show the way into and out of the hitch. */
    private static Look example(final Hitch hitch, final Verdict verdict) {
        return hitch.looks().isEmpty() || verdict.why() == Why.MEMORY ? null : hitch.looks().get(hitch.looks().size() / 2);
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(entries);
    }

    public synchronized int hitches(final Beat.Kind kind) {
        return entries.stream().filter(e -> e.kind() == kind).mapToInt(Entry::times).sum();
    }

    public long started() {
        return started;
    }

    synchronized int whileLoading() {
        return whileLoading;
    }

    synchronized int onPurpose() {
        return onPurpose;
    }

    synchronized int dropped() {
        return dropped;
    }
}
