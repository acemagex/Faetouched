package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CutGem;
import dev.acemagex.cantrip.staff.WornCurios;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A raw gem made a cut one [contract 2.6]. A cut is final: another spell is another gem. */
public final class Cutting {

    private Cutting() {
    }

    /** The gem type a stack is, uncut. */
    public static Optional<Defs.Gem> type(final Definitions defs, final ItemStack raw) {
        return raw.isEmpty() ? Optional.empty() : defs.gems().values().stream().filter(g -> WornCurios.names(g.raw(), raw)).findFirst();
    }

    /** One of these raw gems cut into a spell, if it is one of its type's: the type's cut item, with all the raw one had on it. A
     *  new stack each time, which nobody else holds. */
    public static ItemStack cut(final Definitions defs, final ItemStack raw, final ResourceLocation spell) {
        final Optional<Defs.Gem> type = type(defs, raw);
        final Defs.Spell s = defs.spells().get(spell);
        if (type.isEmpty() || s == null || s.gem().filter(type.get().id()::equals).isEmpty()) return ItemStack.EMPTY;
        final ItemStack out = raw.transmuteCopy(BuiltInRegistries.ITEM.get(type.get().cut()), 1);
        out.set(CantripItems.CUT_GEM.get(), CutGem.of(spell));
        return out;
    }
}
