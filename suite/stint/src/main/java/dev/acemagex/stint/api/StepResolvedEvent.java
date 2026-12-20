package dev.acemagex.stint.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** A step resolved (passed, failed or skipped). */
public final class StepResolvedEvent extends StintEvent {

    private final StepView step;
    private final StepReason reason;

    public StepResolvedEvent(final RecordView record, final Optional<ServerPlayer> player, final StepView step, final StepReason reason) {
        super(record, player);
        this.step = Objects.requireNonNull(step, "step");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public StepView step() {
        return step;
    }

    public StepReason reason() {
        return reason;
    }
}
