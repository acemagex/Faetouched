package dev.acemagex.helve.api;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Rings of choices, one for each player at most. Implemented by Helve only. Server thread only. */
public interface Fans {

    /**
     * Opens a fan for this player, in place of one they have. If they hold the right button as it reaches them, letting go picks; otherwise a
     * right click does.
     *
     * @return empty for somebody who can't have one: a machine's player, a dead one or a spectator. Then the owner hears nothing more
     */
    Optional<FanHandle> open(ServerPlayer player, Fan fan, FanOwner owner);

    /** The fan this player has open, whoever opened it. */
    Optional<FanHandle> of(ServerPlayer player);
}
