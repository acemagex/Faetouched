package dev.acemagex.knack.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.HitResult;

/** A real survival player activated a knack and Knack's checks passed. player: the same player as
 *  {@code knack().player()}, typed for the server. clock: the player's clock now. Since 0.1.0. */
public record ActivationRequest<S>(ServerPlayer player, KnackContext<S> knack, HitResult hit, boolean whileMining, long clock,
                                   KnackRuns runs) {

    /** The carrier, always present here. */
    public Carried carried() {
        return knack.carried().orElseThrow();
    }
}
