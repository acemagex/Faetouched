package dev.acemagex.stint.api;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** A stint began on a target (a new one, or a new stint on a released record). */
public final class StintBegunEvent extends StintEvent {

    private final boolean fromRelease;

    public StintBegunEvent(final RecordView record, final Optional<ServerPlayer> player, final boolean fromRelease) {
        super(record, player);
        this.fromRelease = fromRelease;
    }

    /** True when it began on a released record, its members and numbers reused; also on one kept for its numbers alone when its first begin was refused (0.21.0). */
    public boolean fromRelease() {
        return fromRelease;
    }
}
