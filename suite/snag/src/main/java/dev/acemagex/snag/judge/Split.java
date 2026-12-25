package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Where the extra time of one late picture went. How long Java had stopped everything and how long the thread ran are measured, so
 * they are known without a single look; the looks say who was at work and what was waited for. What neither carries is unknown.
 *
 * @param extra  how much longer than usual the picture took, in nanoseconds
 * @param pieces add up to it, the longest first
 */
public record Split(long extra, List<Piece> pieces) {

    /** A look stands for no more than this, or three planned steps. Between two looks further apart nobody saw anything. */
    private static final long REACH = 4_000_000L;
    /** Java's report of a clearing is rounded, and leaves out the wait for the last thread: so little more isn't another stop. */
    private static final long ROUNDED = 1_000_000L;

    /**
     * @param whose whether it is known whose it was. Without that, {@code mod}, {@code what} and {@code line} say nothing.
     * @param mod   a mod's ID, or null for Minecraft itself
     * @param what  plain words for what it was doing or where the game was, or null
     * @param line  the place in the code, in short, or null
     */
    public record Piece(Why why, boolean whose, String mod, String what, String line, long time) {

        static Piece plain(final Why why, final long time) {
            return new Piece(why, false, null, null, null, time);
        }

        private Piece with(final double share) {
            return new Piece(why, whose, mod, what, line, (long) (time * share));
        }

        private Piece as(final Why other) {
            return new Piece(other, whose, mod, what, line, time);
        }
    }

    /** Its cause is said only when one kind takes at least half of the extra time. Otherwise null: several things together. */
    public Why main() {
        for (final Why why : Why.values()) if (2 * time(why) >= extra) return why;
        if (2 * (time(Why.LOCK) + time(Why.WAITING)) >= extra) return time(Why.LOCK) > time(Why.WAITING) ? Why.LOCK : Why.WAITING;
        return null;
    }

    public long time(final Why why) {
        return pieces.stream().filter(p -> p.why == why).mapToLong(Piece::time).sum();
    }

    static Split of(final Hitch hitch, final Judge judge) {
        final long extra = hitch.excess();
        final var late = hitch.late();
        final List<Piece> pieces = new ArrayList<>();

        // 1. Java's stops: it counts them itself.
        final List<Span> stops = new ArrayList<>(hitch.standstills());
        stops.addAll(hitch.pauses());
        final long stood = Judge.stopped(hitch, stops);
        final long stopped = Math.min(extra, stood);
        final long reported = Math.min(stopped, Judge.cleared(hitch, stood));
        final long cleared = reported > 0 && stopped - reported < ROUNDED ? stopped : reported;
        pieces.add(Piece.plain(Why.MEMORY, cleared));
        pieces.add(new Piece(Why.STANDSTILL, hitch.asker() != null, hitch.asker(), null, null, stopped - cleared));
        final long rest = extra - stopped;

        // 2. What the looks showed. They begin before the usual time is over, so together they may stand for more than was too much.
        final List<Look> looks = hitch.looks();
        final long[] worth = Judge.worth(late.kind(), looks, stops, late.end(), REACH);
        List<Piece> seen = new ArrayList<>();
        long all = 0;
        for (int i = 0; i < worth.length; i++) {
            seen.add(judge.piece(looks.get(i), worth[i]));
            all += worth[i];
        }
        if (all > rest) {
            final double share = (double) rest / all;
            seen = new ArrayList<>(seen.stream().map(p -> p.with(share)).toList());
        }
        final long unseen = Math.max(0, rest - all);
        if (!late.exact()) {
            seen.forEach(p -> pieces.add(p.why == Why.OUTSIDE ? p.as(Why.WORKING) : p));
            pieces.add(Piece.plain(Why.UNKNOWN, unseen));
            return whole(extra, pieces);
        }

        // 3. How long it didn't run beyond that is measured. Seen waiting explains it, and so does a call into the driver or to the disk, which may
        // both run and wait. Then a call that leaves Java does: it can sleep there. Last, a thread at work in Java that didn't run was held up.
        final long still = Math.clamp(late.length() - late.cpu() - stood - late.idle(), 0, rest);
        final long explained = sum(seen, p -> p.why != Why.WORKING && p.why != Why.OUTSIDE);
        final long inCalls = sum(seen, p -> p.why == Why.OUTSIDE);
        final long atWork = sum(seen, p -> p.why == Why.WORKING);
        final long open = Math.max(0, still - explained);
        final long slept = Math.min(open, inCalls);
        final long starved = Math.min(open - slept, atWork);
        for (final Piece piece : seen) {
            if (piece.why == Why.OUTSIDE) {
                final double share = (double) slept / inCalls;
                pieces.add(piece.with(share));
                pieces.add(piece.as(Why.WORKING).with(1 - share));
            } else {
                pieces.add(piece.why == Why.WORKING ? piece.with(1 - (double) starved / atWork) : piece);
            }
        }
        pieces.add(Piece.plain(Why.STARVED, starved));

        // 4. Nobody looked at the rest. Whether it ran is known all the same. When the watcher, with the highest rank, wasn't woken either, no processor was free.
        final long asleep = Math.min(unseen, open - slept - starved);
        final long crowded = Math.min(asleep, hitch.crowded());
        pieces.add(Piece.plain(Why.STARVED, crowded));
        pieces.add(Piece.plain(Why.UNKNOWN, asleep - crowded));
        pieces.add(Piece.plain(Why.WORKING, unseen - asleep));
        return whole(extra, pieces);
    }

    private static long sum(final List<Piece> pieces, final Predicate<Piece> which) {
        return pieces.stream().filter(which).mapToLong(Piece::time).sum();
    }

    /** Looks that showed the same become one piece. */
    private static Split whole(final long extra, final List<Piece> pieces) {
        final Map<Piece, Long> sums = new LinkedHashMap<>();
        for (final Piece p : pieces) sums.merge(new Piece(p.why, p.whose, p.mod, p.what, p.line, 0), p.time, Long::sum);
        return new Split(extra, sums.entrySet().stream().filter(e -> e.getValue() > 0).map(e -> new Piece(e.getKey().why, e.getKey().whose, e.getKey().mod, e.getKey().what, e.getKey().line, e.getValue()))
                .sorted((a, b) -> Long.compare(b.time, a.time)).toList());
    }
}
