package dev.acemagex.handandhearth.rules;

import java.util.Map;

/** What all the slots of one kind of station share. */
public record Station(Map<String, Reading> readings, Map<String, Level> levels, Map<String, Pool> pools) {

    public Station {
        readings = Map.copyOf(readings);
        levels = Map.copyOf(levels);
        pools = Map.copyOf(pools);
    }
}
