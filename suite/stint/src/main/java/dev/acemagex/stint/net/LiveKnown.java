package dev.acemagex.stint.net;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Which live mechanics a client has been shown on each record (Stint 0.9.0), so each one's client half is told once that
 * the record is gone for it: forgotten whole, or kept with no live step any more (a reset, a sequence that no longer
 * loads). Pure.
 *
 * @param <M> a mechanic's ID
 */
public final class LiveKnown<M> {

    private final Map<String, Set<M>> shown = new HashMap<>();

    /** A summary names these mechanics now; gives the ones it no longer names. */
    public Set<M> shows(final String record, final Set<M> now) {
        final Set<M> gone = new HashSet<>(shown.getOrDefault(record, Set.of()));
        gone.removeAll(now);
        if (now.isEmpty()) shown.remove(record);
        else shown.put(record, new HashSet<>(now));
        return gone;
    }

    /** A view of this mechanic's arrived: it counts as shown, whatever the last summary named. */
    public void seen(final String record, final M mechanic) {
        shown.computeIfAbsent(record, k -> new HashSet<>()).add(mechanic);
    }

    /** The client drops the record; gives every mechanic it was shown on it. */
    public Set<M> forget(final String record) {
        final Set<M> was = shown.remove(record);
        return was == null ? Set.of() : was;
    }
}
