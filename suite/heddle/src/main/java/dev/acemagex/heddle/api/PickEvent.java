package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/**
 * A checked pick, handed to a {@link PickHandler}: who picked, and the report as sent. A record, so fields can be added.
 *
 * <p>Since 0.10.0.
 */
public record PickEvent(ServerPlayer player, PickReport report) {
    public PickEvent {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(report, "report");
    }
}
