package dev.acemagex.nock.compat.emi.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.arrow.Arrows;
import dev.acemagex.nock.arrow.Fittings;
import dev.acemagex.nock.arrow.Made;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Effect;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Flight;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stick.NockBlocks;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

/**
 * Nock's pages in EMI, which finds this class through its annotation; nothing of Nock's names it, so without EMI it is never loaded. A page for each
 * step that no recipe file holds: carving, tillering, stringing and the arrows; and one for what each part of an arrow does. The counts are those of the
 * shipped files (a test compares them). A fault is logged and leaves EMI without these pages.
 */
@EmiEntrypoint
public final class NockEmiPlugin implements EmiPlugin {

    private static final Logger LOG = LogUtils.getLogger();
    /** The arrows of one sheaf, and how many it takes of each part. */
    static final int SHEAF = 4;
    static final int OF_EACH = 1;
    /**
     * EMI writes such a page for each thing that wears, whether or not it may be repaired. A longbow may not: the crafting grid refuses two of them, and the
     * grindstone uses one up for nothing. The anvil does join them, so its page stays.
     */
    static final List<ResourceLocation> REFUSED = Stream.of("crafting", "grindstone").map(where -> ResourceLocation.fromNamespaceAndPath("emi", "/" + where + "/repairing/nock/longbow")).toList();

    /**
     * One step of the making, before EMI has a page of it: what it uses up, what its page shows of that, what it is done with, and what comes of it, one
     * or several ways.
     */
    record Step(boolean arrows, String name, List<EmiIngredient> takes, List<EmiIngredient> shows, List<EmiIngredient> with, List<EmiStack> gives, String says) {
        /** The page shows what the step takes. */
        Step(final boolean arrows, final String name, final List<EmiIngredient> takes, final List<EmiIngredient> with, final List<EmiStack> gives, final String says) {
            this(arrows, name, takes, takes, with, gives, says);
        }
    }

    /** A test, which has no game, gives its own. */
    static Supplier<List<Step>> steps = NockEmiPlugin::steps;

    /** A tab under its own name. */
    private static final class Tab extends EmiRecipeCategory {

        private final Component name;

        private Tab(final String path, final EmiStack icon, final String name) {
            super(Nock.id(path), icon);
            this.name = Component.translatable(name);
        }

        @Override
        public Component getName() {
            return name;
        }
    }

    @Override
    public void register(final EmiRegistry registry) {
        try {
            REFUSED.forEach(registry::removeRecipes);
            final List<Step> all = steps.get();
            if (all.isEmpty()) return;
            final Tab bows = tab(registry, "bow_making", EmiStack.of(NockItems.LONGBOW.get()), "nock.emi.bow");
            final Tab arrows = tab(registry, "fletching", EmiStack.of(Arrows.ARROW.get()), "nock.emi.arrow");
            // the tab for bows has none: a stave is carved on the ground, and the pages of the other steps show the stick themselves
            registry.addWorkstation(arrows, EmiStack.of(Items.FLETCHING_TABLE));
            // a rough bow and a tillered one are one item: each leads to its own page
            registry.setDefaultComparison(NockItems.ROUGH_BOW.get(), Comparison.compareData(s -> {
                final Bow bow = s.get(NockItems.BOW.get());
                return bow != null && bow.tillered(Figures.PLACEHOLDER);
            }));
            // and so are a longbow and one without its string
            registry.setDefaultComparison(NockItems.LONGBOW.get(), Comparison.compareData(s -> s.get(NockItems.UNSTRUNG.get()) != null));
            for (final Step s : all) registry.addRecipe(new StepRecipe(s.arrows() ? arrows : bows, s));
            parts(registry, "head", "nock.emi.as_head", Fittings.ARE_HEADS, id -> Fittings.head(id).does());
            parts(registry, "wood", "nock.emi.as_wood", Fittings.ARE_WOODS, id -> Fittings.wood(id).does());
            parts(registry, "feathers", "nock.emi.as_feathers", Fittings.ARE_FEATHERS, id -> Fittings.feathers(id).does());
        } catch (final RuntimeException | LinkageError e) {
            LOG.error("Nock: its pages could not be given to EMI, which goes on without them", e);
        }
    }

    private static Tab tab(final EmiRegistry registry, final String path, final EmiStack icon, final String name) {
        final Tab tab = new Tab(path, icon, name);
        registry.addCategory(tab);
        return tab;
    }

    /** What each thing that may be one part of an arrow does as that part: a page of EMI's own kind for all that do the same. The figures came from the server before EMI asks. */
    private static void parts(final EmiRegistry registry, final String part, final String says, final TagKey<Item> tag, final Function<ResourceLocation, List<Effect>> does) {
        final Stream<ResourceLocation> items = StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false).map(h -> BuiltInRegistries.ITEM.getKey(h.value()));
        alike(items, does).forEach((effects, ids) -> registry.addRecipe(new EmiInfoRecipe(
                ids.stream().<EmiIngredient>map(id -> EmiStack.of(BuiltInRegistries.ITEM.get(id))).toList(),
                Stream.concat(Stream.of(Component.translatable(says)), effects.stream().map(f -> Component.translatable(f.key(), f.percent() + "%"))).<Component>map(c -> c).toList(),
                Nock.id("/part/" + part + "/" + ids.getFirst().getNamespace() + "/" + ids.getFirst().getPath()))));
    }

    /** Those that do the same together, in the order they came. */
    static <T> Map<List<Effect>, List<T>> alike(final Stream<T> parts, final Function<T, List<Effect>> does) {
        return parts.collect(Collectors.groupingBy(does, LinkedHashMap::new, Collectors.toList()));
    }

    private static List<Step> steps() {
        final EmiIngredient knife = EmiIngredient.of(NockItems.SCRAPERS);
        final EmiStack stick = EmiStack.of(NockBlocks.TILLERING_STICK.get());
        final EmiStack rough = EmiStack.of(NockItems.ROUGH_BOW.get());
        final List<EmiStack> tillered = tillered();
        final ItemStack longbow = NockItems.longbow(new Shot(1, 0.95));
        return List.of(
                new Step(false, "rough_out", List.of(EmiStack.of(NockItems.BOW_STAVE.get())), List.of(knife), List.of(rough), "nock.emi.rough_out"),
                new Step(false, "tiller", List.of(rough), List.of(knife, stick), tillered, "nock.emi.tiller"),
                new Step(false, "string", List.of(EmiIngredient.of(tillered), EmiIngredient.of(NockItems.BOWSTRINGS)), List.of(each(tillered), EmiIngredient.of(NockItems.BOWSTRINGS)), List.of(stick),
                        Stream.of(0.95, 0.75, 0.45).map(trueness -> EmiStack.of(NockItems.longbow(new Shot(1, trueness)))).toList(), "nock.emi.string"),
                new Step(false, "string_again", List.of(EmiStack.of(LongbowItem.withoutString(longbow)), EmiIngredient.of(NockItems.BOWSTRINGS)), List.of(stick), List.of(EmiStack.of(longbow)), "nock.emi.string_again"),
                new Step(true, "arrow", Stream.of(Fittings.ARE_HEADS, Fittings.ARE_WOODS, Fittings.ARE_FEATHERS).map(tag -> EmiIngredient.of(tag, OF_EACH)).toList(), List.of(),
                        IntStream.rangeClosed(Flight.TRUE, Flight.CROOKED).mapToObj(NockEmiPlugin::sheaf).toList(), "nock.emi.fletch"));
    }

    /**
     * All of these in one slot, one after the other. EMI keeps stacks of one item apart only where they are told to be compared by all they hold. A page's
     * own lists have them plain: EMI looks a player's bow up in those, and it is like none of the examples.
     */
    static EmiIngredient each(final List<EmiStack> stacks) {
        return EmiIngredient.of(stacks.stream().map(s -> s.copy().comparison(Comparison.compareComponents())).toList());
    }

    /** Three bows that hold a full draw, each less true than the one before. */
    private static List<EmiStack> tillered() {
        final Figures f = Figures.PLACEHOLDER;
        return Stream.of(0.95, 0.75, 0.45).map(trueness -> NockItems.roughBow(bent(trueness, f))).map(EmiStack::of).toList();
    }

    /** A bow that bears a full draw and is no truer than this: two of its parts are left stiffer and stiffer, as a bowyer leaves them who stops too soon. */
    static Bow bent(final double trueness, final Figures f) {
        Bow bow = new Bow(Limbs.even(1), 0, 1);
        for (int k = 1; k <= 100 && bow.trueness(f) > trueness; k++) {
            final double stiff = 1 + k / 100.0;
            bow = new Bow(new Limbs(IntStream.range(0, Limbs.PARTS).mapToObj(i -> i == 1 || i == 6 ? stiff : 1.0).toList()), 0, 1);
        }
        return bow;
    }

    private static EmiStack sheaf(final int crooked) {
        final ItemStack stack = new ItemStack(Arrows.ARROW.get(), SHEAF);
        stack.set(Arrows.MADE.get(), new Made(BuiltInRegistries.ITEM.getKey(Items.FLINT), BuiltInRegistries.ITEM.getKey(Items.STICK), BuiltInRegistries.ITEM.getKey(Items.FEATHER), crooked));
        return EmiStack.of(stack);
    }
}
