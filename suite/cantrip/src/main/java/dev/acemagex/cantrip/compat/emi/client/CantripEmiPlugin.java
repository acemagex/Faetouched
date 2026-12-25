package dev.acemagex.cantrip.compat.emi.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.client.ClientConfig;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CutGem;
import dev.acemagex.cantrip.station.PageItems;
import dev.acemagex.cantrip.station.Pages;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiRenderable;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiStack;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

/**
 * Cantrip's pages in EMI, which finds this class through its annotation; nothing of Cantrip's names it, so without EMI it is never
 * loaded. The server's values are here before EMI reloads: Heddle sends them ahead of the recipes EMI waits for. A fault is
 * logged and leaves EMI without Cantrip's pages.
 */
@EmiEntrypoint
public final class CantripEmiPlugin implements EmiPlugin {

    private static final Logger LOG = LogUtils.getLogger();

    /** What the server sent; the first-load test, which has no game, gives its own. */
    static Supplier<Pages.Sent> sent = () -> new Pages.Sent(CantripItems.sentParts(), CantripItems.sentPairs(), CantripItems.sentMaking());

    @Override
    public void register(final EmiRegistry registry) {
        try {
            if (!ClientConfig.recipeViewer()) return;
            final Pages.Sent s = sent.get();
            final List<Pages.Page> pages = Pages.all(s);
            if (pages.isEmpty()) return;
            final List<ItemStack> stations = PageItems.workstations();
            final EmiRecipeCategory cuts = tab("cuts", stations, Items.AMETHYST_SHARD);
            final EmiRecipeCategory staves = tab("staves", PageItems.staves(), Items.STICK);
            final EmiRecipeCategory glyphs = tab("glyphs", List.of(), Items.PAPER);
            // all made before EMI is told of any: a page that fails leaves no tabs and no half of the pages behind
            final List<PageRecipe> made = pages.stream().map(p -> new PageRecipe(p, s, switch (p.kind()) {
                case CUT -> cuts;
                case FRAME, WOOD, ENCHANTMENT -> staves;
                case GLYPH -> glyphs;
            })).toList();
            List.of(cuts, staves, glyphs).forEach(registry::addCategory);
            stations.forEach(w -> registry.addWorkstation(cuts, EmiStack.of(w)));
            cutsApart(registry, s);
            made.forEach(registry::addRecipe);
            LOG.info("Cantrip: {} pages for EMI", pages.size());
        } catch (final RuntimeException | LinkageError e) {
            LOG.error("Cantrip: its pages could not be given to EMI, which goes on without them", e);
        }
    }

    /** A tab with the pack's own item on it, or a plain one where the pack has none. */
    private static EmiRecipeCategory tab(final String path, final List<ItemStack> own, final Item plain) {
        final EmiRenderable icon = own.isEmpty() ? EmiStack.of(plain) : EmiStack.of(own.get(0));
        return new EmiRecipeCategory(Cantrip.id(path), icon);
    }

    /** Two gems of one item are two things to EMI when they are cut into two spells, whatever else is written on them: looking one up opens its own page. */
    private static void cutsApart(final EmiRegistry registry, final Pages.Sent s) {
        final Set<Item> seen = new HashSet<>();
        s.parts().gems().values().forEach(g -> BuiltInRegistries.ITEM.getOptional(g.cut()).filter(seen::add)
                .ifPresent(i -> registry.setDefaultComparison(i, Comparison.compareData(x -> Optional.ofNullable(x.get(CantripItems.CUT_GEM.get())).map(CutGem::spell)))));
    }
}
