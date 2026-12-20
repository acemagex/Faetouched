package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * What {@link TargetSpec#stillThere}, {@link TargetSpec#numbers} and {@link TargetSpec#anchors} are asked about.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public record TargetQuery(MinecraftServer server, Target target) {
    public TargetQuery {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(target, "target");
    }

    /** The target's level, when its identity has a dimension and that level is loaded; empty otherwise (an entity's). */
    public Optional<ServerLevel> level() {
        return target.identity().dimension().map(server::getLevel);
    }
}
