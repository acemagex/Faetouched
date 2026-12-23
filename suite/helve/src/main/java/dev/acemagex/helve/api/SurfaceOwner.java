package dev.acemagex.helve.api;

import net.minecraft.server.level.ServerPlayer;

/**
 * What a mod answers about its surface. The mod keeps and saves everything that lies there and moves every item itself; Helve
 * asks, checks and reports. Called on the server thread. Only default methods are ever added.
 *
 * <p>Before any call about a use, Helve has checked that the player is a real one, alive, no spectator, near enough to the part, and
 * that the surface and the part are there. Claims and protected land are the owner's to ask about (in {@link #mayUse}).
 */
public interface SurfaceOwner {

    /** What this player is shown at a part. Asked again about four times a second while they look, so it may depend on what they hold or on the time. */
    Look look(ServerPlayer player, String part);

    /**
     * A press is about to be checked against what the player saw. An owner whose record is elsewhere than in the world (in a
     * player's save, say) puts its surface right here; if that changes the part, the press is refused as out of date.
     */
    default void beforeUse(final Use use) {
    }

    /** Whether this player may work this part with what they hold. Asked at the press and again before every {@link Use.Phase#HELD}. */
    default Answer mayUse(final Use use) {
        return Answer.YES;
    }

    /** How long this press must be held. Asked before the press is handed over, so a thing just laid down is not also worked by the same press. */
    default Hold hold(final Use use) {
        return Hold.NONE;
    }

    /** The player did it. {@link Use.Phase#END} comes once for every PRESS and needs no answer. */
    void used(Use use);
}
