package dev.acemagex.stint.net;

/**
 * Where the client-bound payloads go on a client: set by Stint's client entry at construction, so the payload handlers,
 * registered in common code, never name a client class (rule 4). Empty on a dedicated server, where nothing is received.
 */
public interface ClientSink {

    void summaries(Payloads.SummaryBatch batch);

    void forget(Payloads.Forget forget);

    void holders(Payloads.Holders holders);

    void choreography(Payloads.Choreography choreography);

    void live(Payloads.Live live);

    void linked(Payloads.Linked linked);

    /** The sink installed by the client, or null. */
    final class Holder {
        public static volatile ClientSink sink;

        private Holder() {
        }
    }
}
