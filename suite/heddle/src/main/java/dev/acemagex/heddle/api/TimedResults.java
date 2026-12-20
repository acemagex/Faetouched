package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/** Beat results in beat order, batched by the server ({@link TimedInputHandler#results}). Since 0.7.0. */
public record TimedResults(ServerPlayer player, TimedInput input, List<BeatResult> results) {

    public TimedResults {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        results = List.copyOf(results);
    }
}
