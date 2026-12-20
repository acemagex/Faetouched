package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * What {@link PickHandler#reach} is asked for: the player, the scene's ID and its target. A record, so fields can be added.
 *
 * <p>Since 0.10.0.
 */
public record ReachQuery(ServerPlayer player, ResourceLocation scene, TargetIdentity target) {
    public ReachQuery {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(target, "target");
    }
}
