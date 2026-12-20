package dev.acemagex.knack.api;

import java.util.Optional;
import java.util.OptionalLong;

/** What an activation may do with runs; handed in {@link ActivationRequest#runs()}. Implemented by Knack only. Since
 *  0.1.0. */
public interface KnackRuns {

    /** The margin by which the server's speed outlasts what the client plays to: 10 ticks, half a second, wider than an
     *  ordinary ping and the client clock's lag behind the server's. A constant, known to both sides without being sent. */
    int MARGIN_TICKS = 10;

    /** This knack's run for this player, if any. */
    Optional<KnackRun> current();

    /**
     * Begins a run in the behaviour's {@link RunningKind}. With durationTicks, the stated end is clock + durationTicks
     * and Heddle's end time clock + durationTicks + {@link #MARGIN_TICKS}. For {@link RunningKind#MODE}, when another
     * {@code knack:mode} run of this player is current and not paused, Knack ends it first ({@code STOPPED}) and then
     * begins; a paused one means something higher holds the claim, and the refusal stands. Refused as Heddle refuses:
     * outside survival, for a stand-in, or when a higher activity holds a claim.
     */
    RunStart start(OptionalLong durationTicks);

    /** A toggle's off: {@link KnackEndReason#ACTIVATED_AGAIN}. */
    void stop();
}
