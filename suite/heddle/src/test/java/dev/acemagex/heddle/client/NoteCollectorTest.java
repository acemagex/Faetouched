package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.client.UnusedUseClientHandler;
import dev.acemagex.heddle.input.UnusedUsePayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The notes of one unused right-click (0.9.0: one long per mod): every note a handler gives goes, whatever its value; a
 * handler with nothing to say sends nothing; a throwing handler costs only its own note, logged once; and a report holds
 * at most 16 notes, the 17th mod's and later left out with one line. The click itself needs a client, so the handlers
 * here ignore it.
 */
class NoteCollectorTest {

    private static final ResourceLocation A = ResourceLocation.parse("test:a");
    private static final ResourceLocation NONE = ResourceLocation.parse("test:none");
    private static final ResourceLocation THROWS = ResourceLocation.parse("test:throws");
    private static final ResourceLocation Z = ResourceLocation.parse("test:z");

    private static final class Heard implements NoteCollector.Complaints {
        final List<String> once = new ArrayList<>();
        final Set<ResourceLocation> seen = new HashSet<>();

        @Override
        public void once(final ResourceLocation handler, final String message, final Throwable cause) {
            // as UseReports does: once per handler for the session
            if (seen.add(handler)) once.add(handler + ": " + message);
        }
    }

    @Test
    void everyNoteGoesAndAThrowCostsOnlyItsOwn() {
        final Map<ResourceLocation, UnusedUseClientHandler> h = new LinkedHashMap<>();
        h.put(A, click -> OptionalLong.of(Long.MIN_VALUE));
        h.put(NONE, click -> OptionalLong.empty());
        h.put(THROWS, click -> { throw new IllegalStateException("a handler's own bug"); });
        h.put(Z, click -> OptionalLong.of(0L));
        final Heard heard = new Heard();
        for (int i = 0; i < 3; i++) {
            final Map<ResourceLocation, Long> notes = NoteCollector.collect(h, x -> x.note(null), heard);
            assertEquals(Map.of(A, Long.MIN_VALUE, Z, 0L), notes, "both notes, a zero one too; nothing for the silent handler or the throwing one");
        }
        assertEquals(1, heard.once.size(), "the throwing handler logged once for the session: " + heard.once);
        assertTrue(heard.once.get(0).startsWith("test:throws"), heard.once.get(0));
    }

    @Test
    void aReportHoldsSixteenNotes() {
        final Map<ResourceLocation, UnusedUseClientHandler> h = new LinkedHashMap<>();
        for (int i = 0; i < UnusedUsePayload.MAX_NOTES + 2; i++) {
            final long v = i;
            h.put(ResourceLocation.parse("test:n" + i), click -> OptionalLong.of(v));
        }
        final Heard heard = new Heard();
        final Map<ResourceLocation, Long> notes = NoteCollector.collect(h, x -> x.note(null), heard);
        assertEquals(16, notes.size(), "16 notes go");
        assertTrue(notes.containsKey(ResourceLocation.parse("test:n15")));
        assertFalse(notes.containsKey(ResourceLocation.parse("test:n16")), "the 17th mod's note is left out");
        assertEquals(1, heard.once.size(), "one line for the overflow: " + heard.once);
        assertTrue(heard.once.get(0).startsWith("test:n16") && heard.once.get(0).contains("at most 16"), heard.once.get(0));
    }

    @Test
    void silentHandlersDoNotUseUpTheCap() {
        final Map<ResourceLocation, UnusedUseClientHandler> h = new LinkedHashMap<>();
        for (int i = 0; i < 20; i++) h.put(ResourceLocation.parse("test:quiet" + i), click -> OptionalLong.empty());
        h.put(A, click -> OptionalLong.of(5L));
        final Heard heard = new Heard();
        assertEquals(Map.of(A, 5L), NoteCollector.collect(h, x -> x.note(null), heard), "the cap counts notes sent, not handlers asked");
        assertTrue(heard.once.isEmpty(), heard.once.toString());
    }
}
