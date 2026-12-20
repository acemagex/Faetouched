package dev.acemagex.knack.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A break speed asked of a knack. view: this knack's state for the player as the side asking holds it. original: the
 *  game's speed before any knack; speed: the speed the knack before this one returned. Since 0.1.0. */
public record BreakSpeedQuery<S>(KnackContext<S> knack, KnackView view, BlockState state, Optional<BlockPos> pos, float original,
                                 float speed) {

    /** The carrier, always present here. */
    public Carried carried() {
        return knack.carried().orElseThrow();
    }
}
