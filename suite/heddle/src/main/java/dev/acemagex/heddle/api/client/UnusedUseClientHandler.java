package dev.acemagex.heddle.api.client;

import java.util.OptionalLong;

/**
 * Implemented by mods, on the client: a note sent with an unused right-click to the server, where
 * {@code UnusedUseEvent.note(id)} reads it (Knack: a hash of the knack slot it would activate). Registered in
 * {@link RegisterHeddleClientEvent#unusedUse}. A note is one {@code long} per mod (since 0.9.0; before, a
 * {@code CompoundTag} under a size limit): room for a hash the server checks against what it works out itself, or a hash
 * and a small index in its two halves, never for a message. Client thread; keep it cheap. A handler that throws sends no
 * note, with one log line.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/zone-watches-and-input.md); a {@code long} since 0.9.0.
 */
@FunctionalInterface
public interface UnusedUseClientHandler {
    OptionalLong note(UnusedUseClick click);
}
