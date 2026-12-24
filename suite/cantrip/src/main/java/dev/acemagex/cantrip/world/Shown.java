package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import net.minecraft.resources.ResourceLocation;

/**
 * Which of the pack's resistance displays are run for a creature, and what they then have shown [contract 2.11, "Shown as a
 * quale while active"]. What is shown is the creature's own: its statuses show themselves, and a break rewrites nothing.
 */
final class Shown {

    private Shown() {
    }

    /** One display to run, and what {@code cantrip:resistance} says in it. */
    record Due(Defs.ResistanceDisplay display, int value) { }

    /**
     * @param now    the creature's own resistance to an element
     * @param before what its displays last showed, where that was not 0
     * @param afresh it comes into a level, or the files have been read again: what shows it may have lost the number, or be
     *               another outcome now, so everything that is not 0 is shown again. Else only what has changed is
     * @param all    with {@code afresh}: those at 0 too. A player who died may have been given back an old number of theirs
     */
    static List<Due> due(final Collection<Defs.ResistanceDisplay> displays, final ToIntFunction<ResourceLocation> now, final Map<ResourceLocation, Integer> before,
            final boolean afresh, final boolean all) {
        final List<Due> out = new ArrayList<>();
        for (final Defs.ResistanceDisplay d : displays) {
            final int value = now.applyAsInt(d.element());
            final int was = before.getOrDefault(d.element(), 0);
            if (value != was || afresh && (all || value != 0)) out.add(new Due(d, value));
        }
        return out;
    }

    /** What the displays have shown once they have run: only what is not 0, so most creatures keep nothing. */
    static Map<ResourceLocation, Integer> after(final Collection<Defs.ResistanceDisplay> displays, final ToIntFunction<ResourceLocation> now) {
        final Map<ResourceLocation, Integer> out = new TreeMap<>();
        for (final Defs.ResistanceDisplay d : displays) {
            final int value = now.applyAsInt(d.element());
            if (value != 0) out.put(d.element(), value);
        }
        return out;
    }
}
