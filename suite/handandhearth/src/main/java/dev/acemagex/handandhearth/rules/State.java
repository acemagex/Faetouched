package dev.acemagex.handandhearth.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A station at one moment: everything it keeps, and all a client needs to go on by itself. Names its data does not know are
 * kept as they are.
 *
 * @param clock  the name of the clock it counts by
 * @param at     what that clock said at this moment
 * @param looked what the game's own clock said then: from it follows whether anybody was there since
 * @param alone  the ticks of its clock nobody has been there by then; 0 with somebody there
 * @param seen   the readings as they were last seen
 */
public record State(String clock, long at, long looked, long alone, Map<String, Long> seen, Map<String, Long> levels, Map<String, Long> pools, List<Optional<Work>> slots) {

    public State {
        seen = Map.copyOf(seen);
        levels = Map.copyOf(levels);
        pools = Map.copyOf(pools);
        slots = List.copyOf(slots);
    }

    /** A new station with nothing in it. */
    public static State empty(final Clock clock, final long game, final int slots) {
        return new State(clock.name(), clock.now(), game, 0, Map.of(), Map.of(), Map.of(), Collections.nCopies(slots, Optional.empty()));
    }

    /** The same with what is seen around it now; a reading nobody could take stays as it was. */
    public State seeing(final Map<String, Long> readings) {
        final Map<String, Long> now = new HashMap<>(seen);
        now.putAll(readings);
        return new State(clock, at, looked, alone, now, levels, pools, slots);
    }

    /** The same with one more slot at the end and this in it, after an act: a slot is a layer of a stack. */
    public State more(final Work work) {
        return resized(slots.size() + 1).with(slots.size(), Optional.of(work));
    }

    /** The same without its last slot, after an act. */
    public State fewer() {
        return new State(clock, at, looked, 0, seen, levels, pools, slots.subList(0, slots.size() - 1));
    }

    /** The same as if so many more ticks of its clock had gone by since, with somebody there: to try a station without waiting. */
    public State older(final long ticks) {
        return new State(clock, at - ticks, looked - 1, 0, seen, levels, pools, slots);
    }

    /** The same with so many slots, new ones empty: for a save whose parts do not agree. */
    public State resized(final int count) {
        if (count == slots.size()) return this;
        final List<Optional<Work>> next = new ArrayList<>(slots.subList(0, Math.min(count, slots.size())));
        while (next.size() < count) next.add(Optional.empty());
        return new State(clock, at, looked, alone, seen, levels, pools, next);
    }

    State at(final Clock now, final long game) {
        return new State(now.name(), now.now(), game, alone, seen, levels, pools, slots);
    }

    /** After an act at it, and so with somebody there. */
    State with(final Map<String, Long> newPools) {
        return new State(clock, at, looked, 0, seen, levels, newPools, slots);
    }

    /** After an act at it, and so with somebody there. */
    State with(final int slot, final Optional<Work> work) {
        final List<Optional<Work>> next = new ArrayList<>(slots);
        next.set(slot, work);
        return new State(clock, at, looked, 0, seen, levels, pools, next);
    }
}
