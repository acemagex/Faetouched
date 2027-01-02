package dev.acemagex.helve.api;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * What a mod answers about its surface. The mod keeps and saves everything that lies there and moves every item itself; Helve
 * asks, checks and reports. Called on the server thread. Only default methods are ever added.
 *
 * <p>Before any call about a use, Helve has checked that the player is a real one, alive, no spectator, near enough to the part, and
 * that the surface and the part are there. Before {@link #mayUse} it has also asked the game whether the player may touch the surface's
 * place at all (the spawn's protection, the world's border), since 0.7.1. Claims are the owner's to ask about there.
 */
public interface SurfaceOwner {

    /** What this player is shown at a part. Asked again about four times a second while they look, so it may depend on what they hold or on the time. */
    Look look(ServerPlayer player, String part);

    /**
     * Whether its words show to anybody who looks. By default they show only once the player has clicked the station or looked closer at it,
     * so that nobody reads what they merely look past. Say yes for what the player has called up themself and nobody else sees, such as a
     * board that hangs before them for as long as they use it. Asked once, as the surface is put. Since 0.8.0.
     */
    default boolean speaksAtOnce() {
        return false;
    }

    /**
     * Everything there is to say of a part, for a player who looks closer at it: what {@link #look} has no room for. Asked again about four
     * times a second meanwhile. Since 0.7.0.
     */
    default Page page(final ServerPlayer player, final String part) {
        return Page.NOTHING;
    }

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

    // ---- sending: the giver --------------------------------------------------------------------------------------------------

    /** What this arrow would send now; empty when there is nothing. A right click also asks {@link #mayUse} about the arrow. */
    default Optional<Offer> offers(final ServerPlayer player, final String arrow) {
        return Optional.empty();
    }

    /**
     * Both sides have agreed: take the offered thing off your surface, call its part changed (or drop it), and return the thing. Return
     * nothing if it can't be done after all, and nothing is sent. Do what may fail first: if this throws, a changed part tells Helve that the
     * thing was taken off already, and the player gets it.
     */
    default ItemStack give(final ServerPlayer player, final String arrow) {
        return ItemStack.EMPTY;
    }

    // ---- sending: the taker --------------------------------------------------------------------------------------------------

    /** Where on this surface the thing could go. Asked while a player looks at an arrow nearby, and again as they send. */
    default Places places(final ServerPlayer player, final ItemStack thing) {
        return Places.NONE;
    }

    /** Whether this player may put something here. The place itself was named by {@link #places} a moment ago. */
    default Answer mayReceive(final ServerPlayer player, final String part, final ItemStack thing) {
        return Answer.YES;
    }

    /**
     * The thing is yours now: put it on that part, call the part changed, and then give the player whatever it replaced. If this throws, a
     * changed part tells Helve that you have the thing; otherwise the player gets it back.
     */
    default void receive(final ServerPlayer player, final String part, final ItemStack thing) {
        throw new UnsupportedOperationException("a surface that names places must take what is sent to them");
    }
}
