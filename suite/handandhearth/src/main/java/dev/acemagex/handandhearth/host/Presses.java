package dev.acemagex.handandhearth.host;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * What each player's use key is doing. Held down it presses again every 4 ticks, and goes on with what it began: many layers
 * laid, or many lifted, but never one lifted and laid back. Players are told apart by their entity: a machine that acts as its
 * owner has a key of its own.
 */
public final class Presses {

    public enum Act {
        LAY,
        LIFT
    }

    /**
     * Presses closer together than this are one key held down, by the game's ticks or by real time: a server that stood still
     * gets all the presses of that time in one tick, and one that catches up runs many ticks between two.
     */
    public static final int HELD = 10;
    static final long HELD_MS = 500;

    private record Press(Act act, long at, long ms) {

        boolean over(final long now, final long nowMs) {
            return (now - at >= HELD || now < at) && nowMs - ms >= HELD_MS;
        }
    }

    private final Map<Integer, Press> last = new HashMap<>();

    @Nullable
    private Press running(final int player, final long now, final long nowMs) {
        final Press press = last.get(player);
        return press == null || press.over(now, nowMs) ? null : press;
    }

    /** Whether the key that did that is still down; it then counts as pressed again. */
    boolean goesOn(final int player, final Act act, final long now, final long nowMs) {
        final Press before = running(player, now, nowMs);
        if (before == null || before.act() != act) return false;
        last.put(player, new Press(act, now, nowMs));
        return true;
    }

    /** Whether this press may do that; it counts as one either way. */
    boolean may(final int player, final Act act, final long now, final long nowMs) {
        last.values().removeIf(p -> p.over(now, nowMs));
        final Press before = running(player, now, nowMs);
        last.put(player, new Press(before == null ? act : before.act(), now, nowMs));
        return before == null || before.act() == act;
    }
}
