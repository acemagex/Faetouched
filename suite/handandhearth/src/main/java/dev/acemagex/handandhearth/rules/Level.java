package dev.acemagex.handandhearth.rules;

import java.util.List;
import java.util.Optional;

/**
 * A number of the station itself that moves at a steady pace: the heat of a vessel.
 *
 * @param towards where it goes: the first line that holds. With none it stays
 */
public record Level(long starts, long rises, long falls, List<Aim> towards) {

    /**
     * @param reading where given, it goes to what this reading says; else to {@code to}
     */
    public record Aim(long to, Optional<String> reading, List<When> when) {
        public Aim {
            when = List.copyOf(when);
        }
    }

    public Level {
        towards = List.copyOf(towards);
    }
}
