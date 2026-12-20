package dev.acemagex.stint.run;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Who holds one record (Stint 0.9.0): a set up to a cap, in the order they joined. An act-driven stint's cap is one; a
 * live session's is its party. Pure: whether a holder's session still runs is asked of the caller.
 */
final class Holders<P> {

    private final Map<UUID, P> in = new LinkedHashMap<>();

    /**
     * Whether a player may hold it: one who does already may; else the holders whose session no longer runs are dropped,
     * and there must be room under the cap. Nobody is added here.
     */
    boolean room(final UUID who, final int cap, final Predicate<P> runs) {
        if (in.containsKey(who)) return true;
        in.values().removeIf(runs.negate());
        return in.size() < cap;
    }

    void put(final UUID who, final P player) {
        in.put(who, player);
    }

    /** True when the player was one of them. */
    boolean remove(final UUID who) {
        return in.remove(who) != null;
    }

    boolean has(final UUID who) {
        return in.containsKey(who);
    }

    boolean isEmpty() {
        return in.isEmpty();
    }

    int size() {
        return in.size();
    }

    Optional<P> first() {
        return in.values().stream().findFirst();
    }

    List<UUID> ids() {
        return new ArrayList<>(in.keySet());
    }

    List<P> players() {
        return new ArrayList<>(in.values());
    }
}
