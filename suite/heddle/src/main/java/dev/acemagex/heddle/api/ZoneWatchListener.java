package dev.acemagex.heddle.api;

/**
 * Told when a watched position stops being what the holder expects. Implemented by mods: may only gain default methods.
 * Called on the server thread, possibly a moment after the change (a change with no event is found by a check a little
 * later). Heddle decides nothing: the holder decides whether the cause counts. After a notice the found state is what
 * is expected there, so one change gives one notice. A listener that throws is logged once and keeps its watch.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 7, "A held zone's watch"). Documentation: suite/heddle/docs/actions.md.
 */
@FunctionalInterface
public interface ZoneWatchListener {
    void disturbed(ZoneDisturbance disturbance);
}
