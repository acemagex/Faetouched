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

    /** @param whole whether the press is used up, for the other hand too */
    private record Did(int tick, Item hand, boolean whole) { }

    private final Map<Player, Did> did = new WeakHashMap<>();

    /** The use has done its thing: the same press does no more, for as long as the hand holds what it holds now. */
    void done(final Player who) {
        did(who, true);
    }

    /** The use only said why it does nothing: that is not said again, and whatever else the press does goes on. */
    void told(final Player who) {
        did(who, false);
    }

    private void did(final Player who, final boolean whole) {
        did.put(who, new Did(who.tickCount, who.getMainHandItem().getItem(), whole));
    }

    /** Whether the use that this one goes on from left nothing for the other hand to do. */
    boolean whole(final Player who) {
        final Did last = did.get(who);
        return last != null && last.whole();
    }

    /** Whether this use only goes on from one that is done. */
    boolean goesOn(final Player who) {
        final Did last = did.remove(who);
        if (last == null || last.hand() != who.getMainHandItem().getItem()) return false;
        final int since = who.tickCount - last.tick();
        if (since < 0 || since > GAP + way(who)) return false;
        did(who, last.whole());
        return true;
    }

    /** How long the player's client takes to hear that a mend is done and to answer: it sends no use until it has. */
    private static int way(final Player who) {
        return who instanceof ServerPlayer p ? p.connection.latency() / 50 : 0;
    }
}
