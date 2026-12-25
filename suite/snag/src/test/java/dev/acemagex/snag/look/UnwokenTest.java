package dev.acemagex.snag.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Snag's own thread has the highest rank. When it isn't woken for long, no processor was free for anybody. */
class UnwokenTest {

    private static final long MS = 1_000_000L;

    private static Beat.Late late(final long stopped) {
        return new Beat.Late(Beat.Kind.PICTURE, 1_000 * MS, 400 * MS, 16 * MS, 150 * MS, stopped, 3, new Around(false, "the nether", true, 7, 9, 0.2));
    }

    @Test
    void aSleepIsTooLongOnlyWithoutTheStopsInIt() {
        assertEquals(new Span(130 * MS, 200 * MS, "not woken"), Watcher.overslept(200 * MS, 100 * MS, 5 * MS, 25 * MS));
        assertNull(Watcher.overslept(200 * MS, 100 * MS, 5 * MS, 90 * MS));
        assertNull(Watcher.overslept(120 * MS, 100 * MS, 5 * MS, 0)); // Windows wakes nobody to the millisecond
    }

    @Test
    void halfOfTheTimeWithoutStopsMakesTheComputerFull() {
        final List<Span> held = List.of(new Span(900 * MS, 1_100 * MS, "not woken"), new Span(1_200 * MS, 1_250 * MS, "not woken")); // 150 ms of it inside
        final Beat.Late quiet = late(0);
        assertSame(quiet, quiet.crowded(held));
        final Beat.Late full = late(120 * MS).crowded(held);
        assertEquals(new Around(false, "the nether", true, 7, 9, 1), full.around());
        assertEquals(late(120 * MS), new Beat.Late(full.kind(), full.start(), full.length(), full.usual(), full.cpu(), full.stopped(), full.stops(), late(0).around()));
    }

    @Test
    void whenJavaStoppedItAllTheTimeNothingIsSaidOfTheComputer() {
        final Beat.Late stopped = late(400 * MS);
        assertSame(stopped, stopped.crowded(List.of()));
        final Beat.Late unknown = late(-1);
        assertSame(unknown, unknown.crowded(List.of(new Span(1_000 * MS, 1_150 * MS, "not woken"))));
    }
}
