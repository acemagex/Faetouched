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
     * milliseconds, the lengths nanoseconds. {@code example} is a look at the longest one, or null. {@code stopped} is the time in them in which Java
     * had stopped all threads, {@code stops} times.
     */
    public record Entry(Beat.Kind kind, long first, long last, int times, long shortest, long longest, long total, Verdict verdict, Around around, Look example, long stopped, long stops) {

        private Entry with(final long at, final Hitch hitch, final Verdict its, final Look look) {
            final long length = hitch.late().length();
            final boolean worst = length > longest;
            return new Entry(kind, first, at, times + 1, Math.min(shortest, length), Math.max(longest, length), total + length, worst ? its : verdict, around, worst ? look : example,
                    stopped + Math.max(0, hitch.late().stopped()), stops + hitch.late().stops());
        }
    }

    /** Something about Snag itself that a reader has to know: at that time it was switched off, or it broke. */
    public record Note(long at, String text) {
    }

    private final long started = System.currentTimeMillis();
    private final List<Entry> entries = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();
    private Hitch lastPicture;
    private Why lastWhy;
    /** A stop of the whole program that held up the world. It waits here for the picture's, which counts instead. */
    private Runnable waiting;
    private Hitch waits;
    private Why waitsFor;
    private int count;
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
        // A stop of the whole program holds up the picture and the world at once: one hitch, not two. When the picture had another cause, both count.
        if (hitch.late().kind() == Beat.Kind.PICTURE) {
            lastPicture = hitch;
            lastWhy = verdict.why();
            if (waits != null && waitsFor == lastWhy && together(waits, hitch)) waiting = null;
            settle();
        } else if (verdict.why() == Why.MEMORY || verdict.why() == Why.STANDSTILL) {
            settle();
            if (lastPicture != null && lastWhy == verdict.why() && together(lastPicture, hitch)) return;
            waits = hitch;
            waitsFor = verdict.why();
            waiting = () -> enter(at, hitch, verdict);
            return;
        }
        enter(at, hitch, verdict);
    }

    private static boolean together(final Hitch a, final Hitch b) {
        return a.late().start() < b.late().end() && a.late().end() > b.late().start();
    }

    private void settle() {
        final Runnable entry = waiting;
        waiting = null;
        waits = null;
        if (entry != null) entry.run();
    }

    private void enter(final long at, final Hitch hitch, final Verdict verdict) {
        count++;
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
        entries.add(new Entry(hitch.late().kind(), at, at, 1, length, length, length, verdict, hitch.late().around(), look, Math.max(0, hitch.late().stopped()), hitch.late().stops()));
    }

    /** The middle one of the looks: the first and the last often show the way into and out of the hitch. */
    private static Look example(final Hitch hitch, final Verdict verdict) {
        return hitch.looks().isEmpty() || verdict.why() == Why.MEMORY || verdict.why() == Why.STANDSTILL ? null : hitch.looks().get(hitch.looks().size() / 2);
    }

    public synchronized void note(final long at, final String text) {
        notes.add(new Note(at, text));
        count++;
    }

    synchronized List<Note> notes() {
        return List.copyOf(notes);
    }

    public synchronized List<Entry> entries() {
        settle();
        return List.copyOf(entries);
    }

    public synchronized int hitches(final Beat.Kind kind) {
        settle();
        return entries.stream().filter(e -> e.kind() == kind).mapToInt(Entry::times).sum();
    }

    /** All hitches and notes so far, only to see whether there is anything new. */
    public synchronized int count() {
        return count;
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
