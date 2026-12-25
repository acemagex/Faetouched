package dev.acemagex.snag.judge;

import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import java.util.List;

/**
 * A late beat with everything that was seen of it.
 *
 * @param pauses      Java's reports of clearing its memory
 * @param standstills when all threads stood still at once, whatever for
 * @param unwoken     when Snag's own thread wanted to look and was not woken, though it has the highest rank: then no processor was free
 * @param asker       the mod whose profiler has Java stop all threads again and again, or null
 */
public record Hitch(Beat.Late late, List<Look> looks, List<Span> pauses, List<Span> standstills, List<Span> unwoken, String asker) {

    public Hitch(final Beat.Late late, final List<Look> looks, final List<Span> pauses, final List<Span> standstills, final String asker) {
        this(late, looks, pauses, standstills, List.of(), asker);
    }

    /** For how much of it no processor was free, even for the highest rank. */
    long crowded() {
        return Span.within(unwoken, late.start(), late.end());
    }

    /** How much longer it took than usual: this is what needs an explanation. */
    long excess() {
        return Math.max(1, late.length() - late.usual());
    }
}
