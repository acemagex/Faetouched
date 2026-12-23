package dev.acemagex.trellis.core.rules;

import java.util.Set;
import java.util.UUID;

/**
 * What the rules ask of whoever runs them: a fake in plain tests, the world side's test host in the test world, Stint's
 * live session from 9b on (the contract's "The boundary, as an interface"). The host owns the clock that calls
 * {@link GardenSession#tick()}, the tier's timer, the players and the blocks; the rules own everything else.
 */
public interface GardenHost {

    /** Holders online now. Acts from anyone else are refused. */
    Set<UUID> holders();

    /**
     * A tile's coarse state changed (every tile at begin, then each change). {@code shown}: a change a player should
     * notice; not the board being laid, nor what is cleared away as the garden ends.
     */
    void place(Tile at, TileState state, boolean shown);

    /** A new pest at an edge tile. The world side makes its entity (and again from {@link GardenSession#pests()} after a load). */
    void spawnPest(PestState pest);

    /** {@code shown} as for a tile. */
    void removePest(java.util.UUID pest, boolean shown);

    /** The view changed, or a charge is on its way back and its wait has not been told for a second; at most every 5 ticks. */
    void send(GardenView view);

    /** Won: the species unlocked (every species bred and defended here). The host gives them to its holders. */
    void win(Set<String> unlocked);

    /** Lost, with a reason key (the tier's timer: trellis.end.timer). */
    void fail(String reasonKey);
}
