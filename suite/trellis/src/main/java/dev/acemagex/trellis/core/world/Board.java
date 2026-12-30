package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A garden's board in a level, whoever runs it: Stint's live session ({@code trellis.wiring}), or the test host
 * ({@link WorldHost}). What the pests, the gardening tool and the held tiles need of it, and all they know of it.
 * Server thread only.
 */
public interface Board {

    /** Where it stands, and how its tiles and pests are made there. */
    BoardWorld world();

    /** The session, to read only. Empty while it cannot be read (part of the plot not loaded, its data gone) and once it is over for good. */
    Optional<GardenSession> play();

    /** True once the garden has ended for good: its pests go. False while it merely cannot be read. */
    boolean gone();

    /** True while its simulation moves: somebody holds it and all of it is loaded (C5). */
    boolean held();

    boolean holds(Player player);

    /** Takes the player into its party; empty when they hold it now, else why not. */
    Optional<Component> join(ServerPlayer player);

    /** A holder's act. A refusal is told to the player. */
    void act(ServerPlayer player, GardenAct act);

    /** Lets the player choose a seed for an empty tilled tile. False when they are shown nothing: their click then plants the first there is. */
    default boolean offerSeeds(final ServerPlayer player, final Tile tile) {
        return false;
    }

    /** Lets a holder choose what the garden's mana buys; {@code tile} is where they asked. */
    default void offerPurchases(final ServerPlayer player, final Tile tile) {
    }

    /** What a pest's entity tells the rules. Not heard while nobody holds the garden. */
    void report(UUID pest, PestState.Report report);

    /** A place a fleeing pest runs from as from a player: the test host's, on a server with none. Null otherwise. */
    default Vec3 lure() {
        return null;
    }
}
