package dev.acemagex.snag.look;

import java.util.List;

/** A stretch of time on {@link System#nanoTime}'s clock, with a word on what it was. */
public record Span(long from, long to, String what) {

    /** How much of these spans falls between the two times. Spans that overlap each other count once. */
    public static long within(final List<Span> spans, final long from, final long to) {
        long sum = 0;
        long done = from;
        for (final Span span : spans.stream().sorted((a, b) -> Long.compare(a.from, b.from)).toList()) {
            final long start = Math.max(done, span.from);
            final long end = Math.min(to, span.to);
            if (end > start) {
                sum += end - start;
                done = end;
            }
        }
        return sum;
    }

    public boolean touches(final long start, final long end) {
        return from < end && to > start;
    }
}
