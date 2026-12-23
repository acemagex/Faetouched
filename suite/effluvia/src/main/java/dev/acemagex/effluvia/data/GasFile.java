package dev.acemagex.effluvia.data;

import dev.acemagex.effluvia.engine.Gas;
import java.util.List;

/**
 * One gas, from {@code data/<namespace>/effluvia/gas/<path>.json}. Its colour, light and name are not here: they belong to
 * the cloud block and the fluid, which are registered before any data is read.
 *
 * @param id         the file's id, by which every other file names the gas
 * @param cloud      the cloud block it is in the world
 * @param fluid      the fluid it is in pipes and tanks
 * @param motion     how it moves
 * @param settlesInto the fluid a full, still cell becomes a source of, or null if it never settles
 * @param effects    what it does to a living entity inside it
 */
public record GasFile(String id, String cloud, String fluid, Gas motion, String settlesInto, List<Effect> effects) {

    public GasFile {
        effects = List.copyOf(effects);
    }

    public sealed interface Effect {
    }

    /** A mob effect, given again when it runs low. Amplifier 0 is level I. */
    public record Potion(String effect, int seconds, int amplifier) implements Effect {
    }

    /** Damage, at most once every {@code every} ticks for one entity. */
    public record Damage(String type, double amount, int every) implements Effect {
    }
}
