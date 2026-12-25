package dev.acemagex.handandhearth.rules;

import java.util.List;
import java.util.Optional;

/**
 * One line of what a dose gains in a tick. All the lines that hold add up.
 *
 * @param add     what it adds; below 0 it takes away
 * @param when    what must hold for it, all of it
 * @param shortOf a pool this slot must have found too little in, in the same tick
 */
public record Gain(long add, List<When> when, Optional<String> shortOf) {

    public Gain {
        when = List.copyOf(when);
    }
}
