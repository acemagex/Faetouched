package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;

/**
 * What can be seen of a running activity: the client's synced copy, or what a command lists. Since 0.7.0.
 */
public record ActivityView(ResourceLocation kind, String key, boolean paused, long begunAt, OptionalLong endsAt, Optional<ActivityAnchor> anchor) {

    public ActivityView {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(endsAt, "endsAt");
        Objects.requireNonNull(anchor, "anchor");
    }
}
