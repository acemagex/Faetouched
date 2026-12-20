package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.ActivityView;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.LogicalSide;

/**
 * A knack's state for one player as a reader sees it: from the server's state, or on a client the copy last sent.
 * speedsUntil: the clock time until which a run's speed applies, filled by Knack per side ({@link Long#MAX_VALUE} for a
 * run with no end, 0 for none): on the server an unpaused run's own end, or the moment a run ended or paused for
 * another reason than its end by time, death or leaving survival plus the margin; on a client an unpaused run's stated
 * end. So the client stops first, every time. Since 0.1.0.
 */
public record KnackView(LogicalSide side, Optional<ActivityView> run, long cooldownUntil, long clock, CompoundTag data,
                        long speedsUntil) {

    public KnackView {
        data = data.copy();
    }

    /** A run exists and is not paused. */
    public boolean running() {
        return run.isPresent() && !run.get().paused();
    }

    /** {@code max(0, cooldownUntil - clock)}. */
    public long cooldownLeft() {
        return Math.max(0, cooldownUntil - clock);
    }

    /** Ticks to the stated end (the run's own end minus the margin), never below 0; empty with no run or no end. */
    public OptionalLong timeLeft() {
        if (run.isEmpty() || run.get().endsAt().isEmpty()) return OptionalLong.empty();
        return OptionalLong.of(Math.max(0, run.get().endsAt().getAsLong() - KnackRuns.MARGIN_TICKS - clock));
    }

    /** Whether a run's speed applies now: {@code clock < speedsUntil}. */
    public boolean speeding() {
        return clock < speedsUntil;
    }

    /** A copy of the knack's small data. */
    @Override
    public CompoundTag data() {
        return data.copy();
    }
}
