package dev.acemagex.anneal.station;

import net.minecraft.world.entity.player.Player;

/** A station a sneaking hand lifts something out of ({@link StationBlock#usedSneaking}). */
interface Liftable {

    /** Whether something is there to lift. */
    boolean liftable();

    /** Whether this player's use key is still down from the press that lifted something: it does nothing more, however long. */
    boolean stillHeld(Player player);
}
