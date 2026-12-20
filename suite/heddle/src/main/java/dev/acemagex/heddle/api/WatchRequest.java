package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * What a watch is asked for: who holds it (for logs), the level, the part of the zone watched (the board's layer and the
 * air above it, or only the layer: the holder's choice), and who is told.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 7, "A held zone's watch"). Documentation: suite/heddle/docs/actions.md.
 */
public record WatchRequest(ResourceLocation owner, ServerLevel level, BoundingBox watched, ZoneWatchListener listener) {
    public WatchRequest {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(watched, "watched");
        Objects.requireNonNull(listener, "listener");
    }
}
