package dev.acemagex.qualia.compat.emi.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.carry.CarryLines;
import dev.acemagex.qualia.carry.CarryRule;
import dev.acemagex.qualia.carry.Selector;
import dev.acemagex.qualia.client.ClientConfig;
import dev.acemagex.qualia.display.LineStyle;
import dev.acemagex.qualia.display.Lines;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.recipe.Demand;
import dev.acemagex.qualia.recipe.RecipeIndex;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.slf4j.Logger;

/**
 * Qualia's EMI plugin (0.8.0), found by EMI through its {@link EmiEntrypoint} annotation in the mods' scan data; no
 * Qualia class names it, so without EMI it is never loaded, and a dedicated server never loads EMI. At each EMI reload
 * it builds the recipe index, adds one recipe decorator (a mark whose tooltip says what a recipe needs and keeps) and
 * one info page per graded item. Every call is guarded: a fault is logged and leaves EMI's own drawing as it is.
 * Off with {@code recipe_viewer = false} in {@code config/qualia-client.toml}.
 */
@EmiEntrypoint
public final class QualiaEmiPlugin implements EmiPlugin {

    private static final Logger LOG = LogUtils.getLogger();
    /** The mark's colour, as the demand lines' plain text. */
    private static final int MARK_COLOUR = 0xE0C060;

    /** Where the plugin finds the client's registries; replaced in the first-load test, which has no game. */
    static Supplier<HolderLookup.Provider> registries = QualiaEmiPlugin::clientRegistries;
    /** The recipes to index; the first-load test gives none, since it has no recipe manager. */
    static java.util.function.Function<EmiRegistry, Collection<RecipeHolder<?>>> recipesOf = r -> r.getRecipeManager().getRecipes();
    /** The carry rules a client holds; the first-load test gives none, since Qualia is not loaded there. */
    static Supplier<Map<ResourceLocation, CarryRule>> carry = () -> Qualia.clientCarry().all();
    /** How many decorators and pages the last register call added, for the first-load test. */
    static volatile int lastDecorators;
    static volatile int lastPages;

    @Override
    public void register(final EmiRegistry registry) {
        lastDecorators = 0;
        lastPages = 0;
        dev.acemagex.qualia.client.ViewerReport.hook = null;
        try {
            if (!ClientConfig.recipeViewer()) return;
            final Collection<RecipeHolder<?>> recipes = recipesOf.apply(registry);
            final RecipeIndex index = RecipeIndex.build(recipes, registries.get());
            registry.addRecipeDecorator((recipe, widgets) -> decorate(index, recipe, widgets));
            lastDecorators = 1;
            dev.acemagex.qualia.client.ViewerReport.hook = id -> report(index, id);
            for (final EmiRecipe page : pages(index, recipes, registry)) {
                registry.addRecipe(page);
                lastPages++;
            }
        } catch (final RuntimeException | LinkageError e) {
            LOG.error("Qualia: the EMI plugin could not register; EMI shows recipes as it does without Qualia", e);
        }
    }

    private static HolderLookup.Provider clientRegistries() {
        final var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null ? level.registryAccess() : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    /** For {@code /qualia look recipe <id>} (0.8.1): the index's entry, the mark's lines, and every EMI recipe backed by it. */
    static List<String> report(final RecipeIndex index, final ResourceLocation id) {
        final List<String> out = new ArrayList<>();
        final List<RecipeIndex.Entry> entries = index.forRecipe(id);
        out.add("index: " + (entries.isEmpty() ? "no demands" : entries.size() + " ingredient(s) with demands"));
        for (final RecipeIndex.Entry e : entries) {
            for (final Demand d : e.demands().list()) {
                out.add("  " + (e.fluid() ? "fluid " : "item ") + e.what().getString() + ": " + d.quale() + " " + d.test() + " " + d.written());
            }
        }
        out.add("mark: " + (lines(index, id).isEmpty() ? "none (no demands and no carry rule shown)" : "drawn"));
        out.add("slot bounds: " + (slotBoundsRead ? "read, so marks keep off slots" : "not read (no mark placed yet, or unavailable: the log says which), so marks go to the default spot"));
        final List<String> shown = new ArrayList<>();
        for (final EmiRecipe r : dev.emi.emi.api.EmiApi.getRecipeManager().getRecipes()) {
            try {
                final RecipeHolder<?> b = r.getBackingRecipe();
                if (b != null && b.id().equals(id)) shown.add(r.getId() + " in " + r.getCategory().getId());
            } catch (final RuntimeException e) {
                // a recipe whose backing lookup throws is not this one's concern
            }
        }
        out.add("EMI: " + (shown.isEmpty() ? "no recipe backed by it" : String.join("; ", shown)));
        return out;
    }

    // ---- the mark (D1, D2)

    private static void decorate(final RecipeIndex index, final EmiRecipe recipe, final WidgetHolder widgets) {
        try {
            final RecipeHolder<?> backing = recipe.getBackingRecipe();
            if (backing == null) return;
            final List<Component> lines = lines(index, backing.id());
            if (lines.isEmpty()) return;
            final int w = widgets.getWidth();
            final int h = widgets.getHeight();
            final int[] at = MarkPlace.find(w, h, slotBounds(widgets));
            widgets.addText(mark(), at[0] + 1, at[1], MARK_COLOUR, true);
            widgets.addTooltipText(lines, at[0], at[1], MarkPlace.W, MarkPlace.H);
        } catch (final RuntimeException | LinkageError e) {
            once("decorate", e);
        }
    }

    /**
     * The recipe's slots, as {x, y, width, height}, so the mark keeps off them (0.8.1: on a smithing recipe it sat on the
     * output slot, whose tooltip won). EMI calls decorators after the recipe's own widgets are added, and its holder is
     * the internal {@code WidgetGroup}, whose widget list is public; any other holder, or a fault, gives no slots, and the
     * mark goes to its first choice, the top-right corner. Tanks and JEMI's slots are {@code SlotWidget}s too.
     */
    static List<int[]> slotBounds(final WidgetHolder widgets) {
        final List<int[]> out = new ArrayList<>();
        try {
            if (widgets instanceof dev.emi.emi.screen.WidgetGroup group) {
                for (final dev.emi.emi.api.widget.Widget wd : group.widgets) {
                    if (wd instanceof dev.emi.emi.api.widget.SlotWidget) {
                        final dev.emi.emi.api.widget.Bounds b = wd.getBounds();
                        out.add(new int[] {b.x(), b.y(), b.width(), b.height()});
                    }
                }
                slotBoundsRead = true;
                return out;
            }
            slotBoundsUnavailable("EMI's recipe holder is " + widgets.getClass().getName() + ", not its WidgetGroup");
        } catch (final RuntimeException | LinkageError e) {
            slotBoundsUnavailable(e.toString());
        }
        return out;
    }

    /** Whether the last mark placed read the recipe's slots (for {@code /qualia look recipe}); false until one is placed. */
    static volatile boolean slotBoundsRead;

    /**
     * EMI's internals changed (a later EMI): the mark goes to its default spot, which may lie on a slot. Said once a
     * session in the log, so an update shows as a line, not as a silent overlap.
     */
    private static void slotBoundsUnavailable(final String why) {
        slotBoundsRead = false;
        if (LOGGED.add("slot bounds")) LOG.warn("Qualia: slot bounds unavailable, mark at the default spot ({})", why);
    }

    /** The character from the language file ({@code qualia.emi.mark}), a diamond by default. */
    static Component mark() {
        return Component.translatableWithFallback("qualia.emi.mark", String.valueOf((char) 0x25C6));
    }

    /** "Needs" and a line per demand, then "Keeps" and a line per carry entry, for one recipe. */
    static List<Component> lines(final RecipeIndex index, final ResourceLocation recipe) {
        final List<Component> out = new ArrayList<>();
        final QualeSet defs = Qualia.core().definitions().client();
        final List<RecipeIndex.Entry> demands = index.forRecipe(recipe);
        if (!demands.isEmpty()) {
            out.add(Component.translatableWithFallback("qualia.emi.needs", "Needs").withStyle(ChatFormatting.WHITE));
            for (final RecipeIndex.Entry e : demands) {
                for (final Demand d : e.demands().list()) {
                    final MutableComponent line = Component.empty();
                    line.append(Component.empty().withStyle(LineStyle.PLAIN).append(e.what()).append(Component.literal(": ")));
                    line.append(Lines.demand(defs.get(d.quale()), d.quale(), d.test(), d.written()));
                    out.add(line);
                }
            }
        }
        final Optional<CarryRule> rule = Optional.ofNullable(carry.get().get(recipe));
        if (CarryLines.shows(rule)) {
            out.add(Component.translatableWithFallback("qualia.emi.keeps", "Keeps").withStyle(ChatFormatting.WHITE));
            out.addAll(CarryLines.lines(rule.get()));
        }
        return out;
    }

    // ---- the info pages (D6)

    private static List<EmiRecipe> pages(final RecipeIndex index, final Collection<RecipeHolder<?>> recipes, final EmiRegistry registry) {
        final Map<ResourceLocation, CarryRule> rules = carry.get();
        if (index.all().isEmpty() && rules.isEmpty()) return List.of();
        final QualeSet defs = Qualia.core().definitions().client();
        final Map<ResourceLocation, RecipeHolder<?>> byId = new LinkedHashMap<>();
        for (final RecipeHolder<?> h : recipes) byId.put(h.id(), h);
        // item -> qualia tied to it, and per (item, quale) the recipes that keep it
        final Map<Item, Set<ResourceLocation>> qualia = new TreeMap<>((a, b) -> RecipeIndex.idOf(a).compareTo(RecipeIndex.idOf(b)));
        final Map<Item, Map<ResourceLocation, Set<ResourceLocation>>> kept = new LinkedHashMap<>();
        index.all().forEach((recipeId, entries) -> {
            for (final RecipeIndex.Entry e : entries) {
                for (final Item item : e.items()) for (final Demand d : e.demands().list()) qualia.computeIfAbsent(item, x -> new LinkedHashSet<>()).add(d.quale());
            }
        });
        final HolderLookup.Provider regs = registries.get();
        rules.forEach((target, rule) -> {
            final RecipeHolder<?> h = byId.get(target);
            if (h == null) return;   // a machine's or a process's rule: no recipe for EMI to show
            // an ID selector's own item, and the recipe's result for "*", slots and tags (B-114, Q6)
            final Optional<Item> result = resultItem(h, regs);
            for (final CarryRule.Entry e : rule.entries()) {
                for (final Item item : keptItems(e.to(), result, RecipeIndex::idOf,
                        (i, tag) -> i.builtInRegistryHolder().is(TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag)), BuiltInRegistries.ITEM::getOptional)) {
                    qualia.computeIfAbsent(item, x -> new LinkedHashSet<>()).add(e.quale().id());
                    kept.computeIfAbsent(item, x -> new LinkedHashMap<>()).computeIfAbsent(e.quale().id(), x -> new LinkedHashSet<>()).add(target);
                }
            }
        });
        final List<EmiRecipe> out = new ArrayList<>();
        qualia.forEach((item, ids) -> {
            final List<Component> text = new ArrayList<>();
            for (final ResourceLocation id : ids) {
                final Optional<Quale> q = defs.get(id);
                if (q.isEmpty()) continue;
                if (!text.isEmpty()) text.add(Component.empty());
                text.addAll(block(q.get(), kept.getOrDefault(item, Map.of()).getOrDefault(id, Set.of()), byId, regs));
            }
            if (text.isEmpty()) return;
            final ResourceLocation itemId = RecipeIndex.idOf(item);
            out.add(new EmiInfoRecipe(List.<EmiIngredient>of(EmiStack.of(item)), text,
                    ResourceLocation.fromNamespaceAndPath("qualia", "/info/" + itemId.getNamespace() + "/" + itemId.getPath())));
        });
        return out;
    }

    /** One quale's block on a page: name, description, shape, bands, and the recipes that keep it. */
    static List<Component> block(final Quale q, final Set<ResourceLocation> keptBy, final Map<ResourceLocation, RecipeHolder<?>> byId, final HolderLookup.Provider regs) {
        final List<Component> out = new ArrayList<>();
        out.add(Lines.name(q));
        q.description().ifPresent(d -> out.add(Component.empty().withStyle(LineStyle.PLAIN).append(d)));
        out.add(Lines.shapeSummary(q));
        for (final var band : q.bands()) {
            final ChatFormatting colour = Lines.colour(band.band());
            final MutableComponent line = Component.empty().withStyle(colour);
            line.append(Component.translatableWithFallback("qualia.emi.band", "%s to %s", q.shape().display(q.id(), band.from()), q.shape().display(q.id(), band.to())));
            Lines.mark(band.band()).ifPresent(m -> line.append(Component.literal(m)));
            out.add(line);
        }
        out.add(Component.translatableWithFallback("qualia.tooltip.kept", "Kept only by the pack's own recipes").withStyle(LineStyle.PLAIN));
        for (final ResourceLocation r : keptBy) {
            final RecipeHolder<?> h = byId.get(r);
            Component result = Component.literal(r.toString());
            try {
                final ItemStack res = h.value().getResultItem(regs);
                if (!res.isEmpty()) result = Component.empty().append(res.getHoverName()).append(Component.literal(" (" + r + ")"));
            } catch (final RuntimeException ignored) {
                // a recipe whose result needs a grid to say: its ID alone
            }
            out.add(Component.literal("  ").append(result).withStyle(LineStyle.PLAIN));
        }
        return out;
    }

    /**
     * The items a carry entry's "kept by" goes on (B-114, Q6), each once: an ID selector's own item (it names exactly
     * one, a byproduct or a result only a grid can say included); and the recipe's own result when {@code "*"}, a slot
     * or a tag holding it matches it. Before, "*" and slots were dropped and a tag marked every item in it. A fluid
     * selector marks no item.
     */
    static <I> List<I> keptItems(final List<Selector> to, final Optional<I> result, final java.util.function.Function<I, ResourceLocation> id,
            final java.util.function.BiPredicate<I, ResourceLocation> inTag, final java.util.function.Function<ResourceLocation, Optional<I>> named) {
        final List<I> out = new ArrayList<>();
        final java.util.function.Consumer<I> add = i -> {
            if (out.stream().noneMatch(o -> id.apply(o).equals(id.apply(i)))) out.add(i);
        };
        for (final Selector s : to) {
            if (s.match() == Selector.Match.SLOT) {
                result.ifPresent(add);   // a named output: in a recipe, its result
                continue;
            }
            if (s.kind() != dev.acemagex.qualia.api.Carrier.ITEM) continue;
            switch (s.match()) {
                case ID -> named.apply(s.id()).ifPresent(add);
                case ANY -> result.ifPresent(add);
                case TAG -> result.filter(r -> inTag.test(r, s.id())).ifPresent(add);
                default -> {
                }
            }
        }
        return out;
    }

    /** A recipe's result item, or empty when it has none to say (a result that needs a grid, or an empty one). */
    private static Optional<Item> resultItem(final RecipeHolder<?> h, final HolderLookup.Provider regs) {
        try {
            final ItemStack res = h.value().getResultItem(regs);
            return res.isEmpty() ? Optional.empty() : Optional.of(res.getItem());
        } catch (final RuntimeException e) {
            return Optional.empty();
        }
    }

    private static final Set<String> LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static void once(final String where, final Throwable e) {
        if (LOGGED.add(where)) LOG.error("Qualia: the EMI plugin failed in {}; EMI draws the recipe as it does without Qualia", where, e);
    }

}
