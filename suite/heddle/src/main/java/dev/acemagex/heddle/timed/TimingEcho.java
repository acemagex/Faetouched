package dev.acemagex.heddle.timed;

import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;

/**
 * The server's half of B-138's timing readout: for each hit it receives, when it arrived (System.nanoTime on the
 * server), what it made of it (accepted, or why refused), where the server's own clock stood against that beat, and
 * whether the block was gone after the handler ran. Off unless asked for: by the client's {@code timing_readout}
 * setting when the server runs in the same game (single player; then both halves share one clock and the client reads
 * the echo here), or by {@code -Dheddle.timing=true} on a dedicated server, which then logs each hit as one line.
 * Thread-safe (the server thread writes, the client thread reads). Internal.
 */
public final class TimingEcho {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int KEEP = 64;

    /** One hit as the server saw it. verdict: null when accepted, else why it was refused. */
    public record Echo(int wire, long beat, long receivedNanos, String verdict, double serverOffsetTicks, boolean broke) { }

    private static volatile boolean clientWants;
    private static final Map<Long, Echo> ECHOES = new ConcurrentHashMap<>();

    private TimingEcho() {
    }

    /** Whether the server records hits: the client asked for it in this game, or the JVM switch is on. */
    public static boolean enabled() {
        return clientWants || Boolean.getBoolean("heddle.timing");
    }

    /** The client's readout setting, in the same game (single player). */
    public static void clientWants(final boolean on) {
        clientWants = on;
        if (!on) ECHOES.clear();
    }

    private static long key(final int wire, final long beat) {
        return ((long) wire << 40) ^ beat;
    }

    /** The server thread, after a hit: kept for the client (same game), logged under the JVM switch. */
    public static void record(final Echo e) {
        if (!enabled()) return;
        if (ECHOES.size() >= KEEP) ECHOES.clear();
        ECHOES.put(key(e.wire(), e.beat()), e);
        if (Boolean.getBoolean("heddle.timing")) {
            LOG.info("Heddle timing: hit of beat {} (run {}) {}; server clock {} ms from the beat; block {}", e.beat(), e.wire(),
                    e.verdict() == null ? "accepted" : "refused: " + e.verdict(), TimingStats.signed(e.serverOffsetTicks() * 50), e.broke() ? "broken" : "not broken");
        }
    }

    /** The client thread: the server's echo of a hit, once it has come (same game only), taken once. */
    public static Optional<Echo> take(final int wire, final long beat) {
        return Optional.ofNullable(ECHOES.remove(key(wire, beat)));
    }
}
