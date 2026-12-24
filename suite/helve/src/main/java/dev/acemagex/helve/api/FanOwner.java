package dev.acemagex.helve.api;

import net.minecraft.server.level.ServerPlayer;

/** What a mod does about its fan. For every fan exactly one of these two is called, once, with the fan closed already. Server thread. Only default methods are ever added. */
public interface FanOwner {

    /**
     * The player picked this. It wasn't grey and hadn't changed since they saw it, and they are alive and still near. Decide again whether they
     * may have it and can pay, then do it. A choice's hold is counted by the player's own computer, so it guards against a slip, not against cheating.
     */
    void picked(ServerPlayer player, String choice);

    /** It is gone and nothing was picked. */
    default void closed(final ServerPlayer player) {
    }
}
