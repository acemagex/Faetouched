package dev.acemagex.snag.judge;

import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import java.util.List;

/** A late beat with everything that was seen of it. */
public record Hitch(Beat.Late late, List<Look> looks, List<Span> pauses, List<Span> standstills) {

    /** How much longer it took than usual: this is what needs an explanation. */
    long excess() {
        return Math.max(1, late.length() - late.usual());
    }
}
