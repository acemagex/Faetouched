package dev.acemagex.haftandhelm.mend;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * Tells a new use from one held down. While the key is down a client sends a use every four ticks, so without this a tool laid
 * on a bench would be taken up at once, a finished mend would start the next, and a line would be said again and again. One
 * side's thread only.
 */
final class HeldUse {

    /** The most ticks between two uses of one press: four, and some for an uneven line. */
    private static final int GAP = 8;

    private record Did(int tick, Item hand) { }

    private final Map<Player, Did> did = new WeakHashMap<>();

    /** The use has done its thing: the same press does no more, for as long as the hand holds what it holds now. */
    void done(final Player who) {
        did.put(who, new Did(who.tickCount, who.getMainHandItem().getItem()));
    }

    /** Whether this use only goes on from one that is done. */
    boolean goesOn(final Player who) {
        final Did last = did.remove(who);
        if (last == null || last.hand() != who.getMainHandItem().getItem()) return false;
        final int since = who.tickCount - last.tick();
        if (since < 0 || since > GAP + way(who)) return false;
        done(who);
        return true;
    }

    /** How long the player's client takes to hear that a mend is done and to answer: it sends no use until it has. */
    private static int way(final Player who) {
        return who instanceof ServerPlayer p ? p.connection.latency() / 50 : 0;
    }
}
