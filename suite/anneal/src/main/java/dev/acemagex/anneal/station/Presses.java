package dev.acemagex.anneal.station;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The use key of each player at one station. A key held down presses again every 4 ticks, and goes on doing only what its first press
 * did: the key that laid the last fuel does not go over to the bellows.
 *
 * @param <K> what a press can do
 */
final class Presses<K extends Enum<K>> {

    /** Presses of one player closer than this are one. */
    static final int HELD = 6;

    private record Press<K>(K kind, long at) { }

    private final Map<UUID, Press<K>> last = new HashMap<>();

    /** Notes a press, and says whether it may do this: not while the key is still down from one that did something else. */
    boolean goesOn(final UUID player, final K kind, final long now) {
        final K was = down(player, now);
        last.values().removeIf(p -> !held(p, now));
        last.put(player, new Press<>(was == null ? kind : was, now));
        return was == null || was == kind;
    }

    /** The same for what a press does once. */
    boolean begins(final UUID player, final K kind, final long now) {
        final boolean fresh = down(player, now) == null;
        goesOn(player, kind, now);
        return fresh;
    }

    /** What the key this player holds down does; null once it was let go. */
    K down(final UUID player, final long now) {
        final Press<K> p = last.get(player);
        return p != null && held(p, now) ? p.kind() : null;
    }

    private static boolean held(final Press<?> p, final long now) {
        return now - p.at() < HELD && now >= p.at();
    }
}
