package dev.acemagex.stint.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A stint ended: completed, failed, its target gone, or reset by an operator. The record is the last state before it ended. */
public final class StintEndedEvent extends StintEvent {

    private final StintEndReason reason;
    private final Optional<Component> detail;

    public StintEndedEvent(final RecordView record, final Optional<ServerPlayer> player, final StintEndReason reason, final Optional<Component> detail) {
        super(record, player);
        this.reason = Objects.requireNonNull(reason, "reason");
        this.detail = Objects.requireNonNull(detail, "detail");
    }

    public StintEndReason reason() {
        return reason;
    }

    /** The failure's own reason (a step type's, or the disturbed zone's cause). */
    public Optional<Component> detail() {
        return detail;
    }
}
