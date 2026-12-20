package dev.acemagex.cantrip.data;

import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.DamageFunction;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * The deepest weakness the files can reach [contract 2.13, "Broken"]: no floor holds a weakness and a break doubles it, so
 * a pack is told at each load how low one can go. For each creature the files describe and each element: its default, its
 * Types' and its Species' values, and every status that lowers it, each once; or its Kind's immunity in place of it all.
 * A value that is a quantity counts as 0, since only a living creature answers it.
 *
 * @param unbroken the lowest total, a whole percentage; {@code broken}: the same on a broken creature
 */
public record Deepest(String creature, ResourceLocation element, int unbroken, int broken) {

    /** The deepest of all, if any total can fall below 0. */
    public static Optional<Deepest> of(final Definitions d) {
        Deepest worst = null;
        final Map<String, Nature> all = new TreeMap<>(d.natures());
        all.put("any creature no file names", Nature.NONE);
        for (final Map.Entry<String, Nature> c : all.entrySet()) {
            for (final Defs.Element e : d.elements().values()) {
                final int r = lowest(d, c.getValue(), e);
                if (r < 0 && (worst == null || r < worst.unbroken())) worst = new Deepest(c.getKey(), e.id(), r, DamageFunction.broken(r));
            }
        }
        return Optional.ofNullable(worst);
    }

    private static int lowest(final Definitions d, final Nature n, final Defs.Element e) {
        final Integer immune = n.kind().map(d.kinds()::get).map(k -> k.immunities().get(e.id())).orElse(null);
        if (immune != null) return immune;
        int sum = e.defaultResistance();
        for (final ResourceLocation t : n.types()) sum += written(d.types().get(t).resistances().get(e.id()));
        sum += n.species().map(s -> written(d.species().get(s).resistances().get(e.id()))).orElse(0);
        for (final Defs.Status s : d.statuses().values()) sum += Math.min(0, s.boon().resistances().getOrDefault(e.id(), 0));
        return sum;
    }

    private static int written(final Amount a) {
        return a instanceof Amount.Const c ? (int) c.value() : 0;
    }

    @Override
    public String toString() {
        return element + " at " + unbroken + " on " + creature + ", " + broken + " once broken";
    }
}
