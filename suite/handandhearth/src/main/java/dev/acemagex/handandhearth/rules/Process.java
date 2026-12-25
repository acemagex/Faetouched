package dev.acemagex.handandhearth.rules;

import java.util.List;
import java.util.Optional;

/**
 * What can happen to a piece of work in a slot. By itself it only goes to later stages; a hand may send it back.
 *
 * @param away     for how many ticks it goes on with nobody there: 0 waits, {@link Amount#NEVER} knows no end
 * @param spoils   whether a dose may go over its window with nobody there; else it stops halfway through it
 * @param byItself whether it starts in any empty slot, with nothing laid down
 */
public record Process<R>(long away, boolean spoils, boolean byItself, List<Stage<R>> stages) {

    public Process {
        stages = List.copyOf(stages);
    }

    public Optional<Stage<R>> stage(final String name) {
        return stages.stream().filter(s -> s.name().equals(name)).findFirst();
    }
}
