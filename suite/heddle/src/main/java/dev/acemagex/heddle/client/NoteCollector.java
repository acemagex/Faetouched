package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.client.UnusedUseClientHandler;
import dev.acemagex.heddle.input.UnusedUsePayload;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * Gathers the mods' notes for one unused right-click. A note is one {@code long} per mod (0.9.0, suite/heddle/docs/zone-watches-and-input.md),
 * so no note can be too big: before, a note was a {@code CompoundTag} measured against a limit, and one over
 * it was left out (B-129, B-130). What is left out now: a handler that throws, and notes past
 * {@link UnusedUsePayload#MAX_NOTES}; the report goes on with the others, so one mod's mistake never costs another mod
 * its click. A problem is logged once per handler for the session. Client thread. Internal; package-private for tests.
 */
final class NoteCollector {

    /** Where the collector reports a problem. */
    @FunctionalInterface
    interface Complaints {
        /** Logged once per handler for the session. */
        void once(ResourceLocation handler, String message, Throwable cause);
    }

    private NoteCollector() {
    }

    static Map<ResourceLocation, Long> collect(final Map<ResourceLocation, UnusedUseClientHandler> handlers,
            final Function<UnusedUseClientHandler, OptionalLong> ask, final Complaints complaints) {
        final Map<ResourceLocation, Long> notes = new LinkedHashMap<>();
        for (final Map.Entry<ResourceLocation, UnusedUseClientHandler> h : handlers.entrySet()) {
            if (notes.size() >= UnusedUsePayload.MAX_NOTES) {
                complaints.once(h.getKey(), "Heddle: the unused right-click carries at most " + UnusedUsePayload.MAX_NOTES + " notes; the note of "
                        + h.getKey() + " and any after it are left out", null);
                break;
            }
            // a throw from the handler costs only its own note
            try {
                final OptionalLong note = ask.apply(h.getValue());
                if (note == null || note.isEmpty()) continue;
                notes.put(h.getKey(), note.getAsLong());
            } catch (final RuntimeException e) {
                complaints.once(h.getKey(), "Heddle: the unused right-click note of " + h.getKey() + " failed", e);
            }
        }
        return notes;
    }
}
