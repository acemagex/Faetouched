package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Definitions;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A combatant's resistance to an element [contract 2.11], worked out at each hit, steps 1 to 3: the sum (the element's
 * default, its Types' and its Species' own values, every status once, a player's frame and wood), then its Kind's
 * immunity in place of that sum whole, then a creature's Physical held at 99. {@code Battle} adds what is left: a broken
 * creature's value halved or doubled (step 4) and the clamp (step 5), which caps only the total (the author, 2026-12-12).
 * A quantity is rounded toward zero.
 */
public final class Resistances {

    private Resistances() {
    }

    /**
     * Steps 1 to 3. {@code creature}: it has a Kind, Types, a Species and the Physical ceiling, which a player and a
     * player's summon have not. {@code worn}: what a player's attuned staff adds.
     */
    static int of(final Definitions defs, final Combatant c, final boolean creature, final ResourceLocation element, final List<Model.Boon> statuses, final int worn,
            final Settings settings, final RuleHost host, final Instruments instruments) {
        final Defs.Element e = defs.elements().get(element);
        long sum = (e == null ? 0 : e.defaultResistance()) + (long) worn;
        for (final Model.Boon b : statuses) sum += b.resistances().getOrDefault(element, 0);
        if (!creature) return bounded(sum);
        for (final ResourceLocation t : c.types()) {
            final Defs.Type type = defs.types().get(t);
            if (type != null) sum += own(type.resistances(), element, c, host, instruments);
        }
        final Optional<Defs.Species> species = c.species().map(defs.species()::get);
        if (species.isPresent()) sum += own(species.get().resistances(), element, c, host, instruments);
        final Optional<Defs.Kind> kind = c.kind().map(defs.kinds()::get);
        if (kind.isPresent() && kind.get().immunities().containsKey(element)) sum = kind.get().immunities().get(element);
        if (settings.physicalElements().contains(element)) sum = Math.min(sum, settings.physicalCeiling());
        return bounded(sum);
    }

    /** One file's value for an element: 0 where it sets none, or where its quantity is not a number (counted). */
    private static int own(final Map<ResourceLocation, Amount> values, final ResourceLocation element, final Combatant c, final RuleHost host, final Instruments instruments) {
        final Amount a = values.get(element);
        if (a == null) return 0;
        final double raw = a.raw(host, () -> host.of(c));
        if (!Double.isFinite(raw)) {
            instruments.nonFinite();
            return 0;
        }
        return bounded((long) raw);                                                   // toward zero
    }

    /** Far past any value that means something, and small enough that the sums after it cannot overflow. */
    private static int bounded(final long v) {
        return (int) Math.max(-1_000_000, Math.min(1_000_000, v));
    }
}
