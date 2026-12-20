package dev.acemagex.stint.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * Stint's notices on NeoForge's game bus, posted after a record changes and before the change is sent. Not cancellable.
 * The record is a snapshot. Stint posts them; listeners only read, so a getter may be added in a minor release.
 */
public abstract class StintEvent extends Event {

    private final RecordView record;
    private final Optional<ServerPlayer> player;

    protected StintEvent(final RecordView record, final Optional<ServerPlayer> player) {
        this.record = Objects.requireNonNull(record, "record");
        this.player = Objects.requireNonNull(player, "player");
    }

    public RecordView record() {
        return record;
    }

    /** The player who acted, if one did. */
    public Optional<ServerPlayer> player() {
        return player;
    }
}
