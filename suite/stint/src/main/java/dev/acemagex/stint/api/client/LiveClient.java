package dev.acemagex.stint.api.client;

/**
 * A live mechanic's client half (Stint 0.9.0), registered by the mechanic's ID ({@link RegisterStintClientEvent#live}):
 * it hears the views the mechanic sends every watcher, holder or not. It only ever gains {@code default} methods. Client
 * thread only.
 *
 * @param <L> the mechanic's live change
 */
public interface LiveClient<L> {

    /** A view arrived: the whole picture as it is now, never a difference from the last. */
    void received(LiveReceived<L> received);

    /** The client no longer holds the record: it ended, or none of it is watched. */
    default void forgotten(final LiveForgotten forgotten) {
    }
}
