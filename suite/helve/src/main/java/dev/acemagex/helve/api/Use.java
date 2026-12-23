package dev.acemagex.helve.api;

import net.minecraft.server.level.ServerPlayer;

/**
 * A player working a part. Both hands are the player's own, live: read them with {@code player.getItemInHand}, and use up what the
 * work costs. Helve never changes a held item.
 */
public record Use(ServerPlayer player, SurfaceId surface, String part, Phase phase) {

    public enum Phase {
        /** The button went down on the part. Every press starts with one, and there is one for each press however long it is held. */
        PRESS,
        /** The press lasted as long as {@link SurfaceOwner#hold} asked. */
        HELD,
        /** The press is over: let go, looked away, out of reach, dead, gone, or the part was taken away. Exactly one for each PRESS. */
        END
    }

    public Use at(final Phase p) {
        return new Use(player, surface, part, p);
    }
}
