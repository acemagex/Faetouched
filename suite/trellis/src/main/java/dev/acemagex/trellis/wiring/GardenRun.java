package dev.acemagex.trellis.wiring;

import com.mojang.serialization.Codec;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.GardenState;
import java.util.Optional;

/**
 * What Stint keeps of a garden, by reference: its saved state until the session is made from it, then the running
 * session, which is turned into a state only when Stint writes it. Empty before the garden has begun.
 */
public final class GardenRun {

    public static final Codec<GardenRun> CODEC = GardenState.CODEC.optionalFieldOf("state").codec().xmap(GardenRun::new, GardenRun::state);

    private final Optional<GardenState> saved;
    private GardenSession session;

    /** The session's host: one for as long as the session, bound anew for each of Stint's calls. */
    final StintHost host = new StintHost();
    /** The game time of its last tick. Not saved. */
    long tickedAt = Long.MIN_VALUE / 2;
    /** Why it could not be made from its state was logged. */
    boolean told;
    /** Why the last act was refused, null when it was taken: for the rows. */
    String lastRefusal;
    /** What a row does to the garden inside its next tick. */
    java.util.function.Consumer<GardenSession> testNext;
    /** What a row does with the next tick's own context. */
    java.util.function.Consumer<dev.acemagex.stint.api.LiveContext<net.minecraft.util.Unit, GardenRun, dev.acemagex.trellis.core.rules.GardenView>> testCall;

    public GardenRun() {
        this(Optional.empty());
    }

    private GardenRun(final Optional<GardenState> saved) {
        this.saved = saved;
    }

    /** The session, to read; empty until it has been made. */
    public Optional<GardenSession> session() {
        return Optional.ofNullable(session);
    }

    void begun(final GardenSession s) {
        session = s;
    }

    /** The session, made from the saved state the first time. Throws when the data loaded now cannot carry it; the state is kept. */
    GardenSession resume(final GardenData data) {
        if (session == null) {
            session = GardenSession.resume(saved.orElseThrow(() -> new IllegalStateException("a garden that never began")), data, host);
        }
        return session;
    }

    /** What is written: the session as it stands, else the state as it was read. */
    Optional<GardenState> state() {
        return session == null ? saved : Optional.of(session.checkpoint());
    }
}
