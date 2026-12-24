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
 * @param asker       the mod whose profiler has Java stop all threads again and again, or null
 */
public record Hitch(Beat.Late late, List<Look> looks, List<Span> pauses, List<Span> standstills, String asker) {

    /** How much longer it took than usual: this is what needs an explanation. */
    long excess() {
        return Math.max(1, late.length() - late.usual());
    }
}
