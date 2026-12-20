package dev.acemagex.knack.api.client;

/** Implemented by mods, on the client: what a behaviour draws in Knack's HUD piece. Empty defaults; every method takes
 *  one record. Since 0.1.0. */
public interface KnackClientBehaviour<S> {

    /** Asked every frame for each knack the main-hand stack carries, active first: keep it cheap. */
    default boolean hudVisible(final KnackHudQuery<S> query) {
        return false;
    }

    default int hudWidth(final KnackHudQuery<S> query) {
        return 0;
    }

    default int hudHeight(final KnackHudQuery<S> query) {
        return 0;
    }

    /** Top-left corner at frame.x(), frame.y(). */
    default void renderHud(final KnackHudFrame<S> frame) {
    }
}
