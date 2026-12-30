package dev.acemagex.instinct.way;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * So many looks for a way in one tick and no more, whoever asks: a crowd that sets out at once looks one after another, in
 * the order it asked, instead of holding the server up. Whoever is told no asks again in the next tick, and keeps its place
 * in the line only by asking.
 */
public final class Share {
    private final int most;
    /** Those told no, in the order they first asked, each with the tick it last asked in. */
    private final Map<UUID, Integer> waits = new LinkedHashMap<>();
    /** Whose turn it is in this tick: the first in the line, for whom a look is kept back. */
    private final Set<UUID> first = new HashSet<>();
    private int left;
    private int tick;

    public Share(final int most) {
        this.most = most;
        this.left = most;
    }

    /** A new tick begins. */
    public void turn() {
        waits.values().removeIf(asked -> asked < tick);
        tick++;
        left = most;
        first.clear();
        final Iterator<UUID> next = waits.keySet().iterator();
        while (first.size() < most && next.hasNext()) first.add(next.next());
    }

    /** Whether it may look in this tick. Told no, it is in the line. */
    public boolean may(final UUID who) {
        if (first.remove(who)) {
            waits.remove(who);
            left--;
            return true;
        }
        if (waits.containsKey(who) || left <= first.size()) {
            waits.put(who, tick);
            return false;
        }
        left--;
        return true;
    }

    /** Whether there is a look to spare for somebody who does not wait for one. */
    public boolean spare() {
        if (left <= first.size()) return false;
        left--;
        return true;
    }

    public void clear() {
        waits.clear();
        first.clear();
        left = most;
    }
}
