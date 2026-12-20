package dev.acemagex.knack.api;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;

/** A knack in a context: the player, the side, the knack (with its settings) and the carrier, empty only when a charge
 *  is read while no stack carrying the knack is held. Since 0.1.0. */
public record KnackContext<S>(Player player, LogicalSide side, KnackDefinition<S> knack, Optional<Carried> carried) {

    /** The knack's settings: {@code knack().settings()}. */
    public S settings() {
        return knack.settings();
    }

    /** The knack's ID: {@code knack().id()}. */
    public ResourceLocation id() {
        return knack.id();
    }
}
