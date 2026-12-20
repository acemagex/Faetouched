package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.Charge;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Knack did not take a cost because it would break the tool, and told the player. Since 0.1.0. */
public record KnackCostRefused<S>(ServerPlayer player, KnackContext<S> knack, CostWhen when, Charge.WouldBreak charge,
                                  Optional<BlockPos> pos) {

    /** The carrier, always present here. */
    public Carried carried() {
        return knack.carried().orElseThrow();
    }
}
