package dev.acemagex.stint.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Stint 0.9.0: a live mechanic's client half hears a record go once, however it goes (docs/api-sketch-live-sessions.md, 2.5). */
class LiveKnownTest {

    @Test
    void toldOnceWhenTheStepGoesOrTheRecordDoes() {
        final LiveKnown<String> k = new LiveKnown<>();
        assertEquals(Set.of(), k.shows("plot", Set.of("garden")));
        assertEquals(Set.of(), k.shows("plot", Set.of("garden")), "the same step in the next summary");
        // a reset: the summary still comes, with no steps
        assertEquals(Set.of("garden"), k.shows("plot", Set.of()));
        assertEquals(Set.of(), k.forget("plot"), "already told");
        k.shows("plot", Set.of("garden"));
        assertEquals(Set.of("garden"), k.shows("plot", Set.of("other")));
        assertEquals(Set.of("other"), k.forget("plot"));
        assertEquals(Set.of(), k.forget("never seen"));
        // a view with no summary that named its mechanic
        k.seen("plot", "garden");
        assertEquals(Set.of("garden"), k.forget("plot"));
    }
}
