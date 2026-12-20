package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * What {@link TargetSpec#harvest} is asked: who harvests, what, and the cause (the touch question's asker, such as a
 * stint's {@code stint:harvest}). Every kind's harvest refuses when the player's level is not the target's: Heddle's
 * break works in the player's level, so a harvest from another dimension would break the same coordinates there; an
 * entity kind checks its entity's level the same way.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public record HarvestContext(ServerPlayer player, Target target, ResourceLocation cause) {
    public HarvestContext {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(cause, "cause");
    }
}
