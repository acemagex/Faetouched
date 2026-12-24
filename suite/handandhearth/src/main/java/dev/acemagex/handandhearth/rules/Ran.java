package dev.acemagex.handandhearth.rules;

import java.util.List;

/**
 * What a run came to.
 *
 * @param turns every change of stage on the way, in order
 * @param looks how often the core had to look again: what the run cost
 */
public record Ran(State state, List<Turn> turns, int looks) {

    public Ran {
        turns = List.copyOf(turns);
    }
}
