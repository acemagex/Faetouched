package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * What {@link TargetSpec#find} is asked about: the level, the player who touched (if any), and what was touched.
 *
 * <p>Since 0.9.0 (suite/heddle/docs/targets.md).
 */
public record FindContext(ServerLevel level, Optional<ServerPlayer> player, Touched touched) {
    public FindContext {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(touched, "touched");
    }
}
