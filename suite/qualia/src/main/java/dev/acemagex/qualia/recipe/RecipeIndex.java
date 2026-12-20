package dev.acemagex.qualia.recipe;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.slf4j.Logger;

/**
 * Every recipe's demands (0.8.0; 0.8.1 reads item ingredients directly), with no recipe type named. Two sources, merged:
 * <ul>
 *   <li>the recipe's own {@code getIngredients()}: each Qualia item ingredient in it ({@link Ingredient#getCustomIngredient()}).
 *   This works for every recipe type and needs no encoding;</li>
 *   <li>the recipe encoded with its serializer's codec and walked for Qualia's ingredients ({@link DemandWalker}): the only
 *   way to find fluid demands, and item demands a type keeps outside {@code getIngredients()}.</li>
 * </ul>
 * A recipe that came over the network may not encode: vanilla's shaped pattern keeps its key and pattern only when it was
 * read from JSON, so every shaped recipe on a client refuses ("Cannot encode unpacked recipe"). Such a recipe still has its
 * item demands from the first source; the summary line counts it by recipe type ("not encoded"), since a fluid demand in
 * it would be missed. Built once per recipe viewer reload on the client, and by {@code /qualia recipe index} on a server,
 * which can pass the recipes through the network first ({@link #networkCopies}) to see what a client sees.
 */
public final class RecipeIndex {

    private static final Logger LOG = LogUtils.getLogger();

    /** One ingredient's demands: the name of what it takes (its first item or fluid, or a tag), the items it names, and the requirements. */
    public record Entry(Component what, List<Item> items, Demands demands, boolean fluid) {
    }

    private final Map<ResourceLocation, List<Entry>> byRecipe;
    private final long millis;
    private final Map<String, Integer> notEncoded;
    private final Map<String, Integer> failed;

    private RecipeIndex(final Map<ResourceLocation, List<Entry>> byRecipe, final long millis, final Map<String, Integer> notEncoded,
                        final Map<String, Integer> failed) {
        this.byRecipe = byRecipe;
        this.millis = millis;
        this.notEncoded = notEncoded;
        this.failed = failed;
    }

    /** Builds the index and logs its one summary line. */
    public static RecipeIndex build(final Collection<RecipeHolder<?>> recipes, final HolderLookup.Provider registries) {
        final RecipeIndex index = buildQuiet(recipes, registries);
        LOG.info("Qualia: {}", index.summary(recipes.size()));
        return index;
    }

    /** Builds the index without logging. */
    public static RecipeIndex buildQuiet(final Collection<RecipeHolder<?>> recipes, final HolderLookup.Provider registries) {
        final long start = System.nanoTime();
        final RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries);
        final Map<ResourceLocation, List<Entry>> out = new HashMap<>();
        final Map<String, Integer> notEncoded = new TreeMap<>();
        final Map<String, Integer> failed = new TreeMap<>();
        for (final RecipeHolder<?> h : recipes) {
            // every step for one recipe is guarded, so one recipe's fault costs only its own entry, and counts
            final String type = typeOf(h.value());
            try {
                final Set<QualeIngredient> items = new LinkedHashSet<>();
                final List<QualeFluidIngredient> fluids = new ArrayList<>();
                boolean lost = false;
                try {
                    for (final Ingredient i : h.value().getIngredients()) {
                        if (i != null && i.getCustomIngredient() instanceof QualeIngredient q) items.add(q);
                    }
                } catch (final RuntimeException e) {
                    lost = true;
                }
                final DataResult<JsonElement> json = encode(h.value(), ops);
                if (json.error().isPresent()) {
                    notEncoded.merge(type, 1, Integer::sum);
                } else {
                    for (final DemandWalker.Found f : DemandWalker.find(json.getOrThrow())) {
                        if (f.fluid()) {
                            final var i = QualeFluidIngredient.CODEC.codec().parse(JsonOps.INSTANCE, f.json()).result();
                            if (i.isPresent()) fluids.add(i.get());
                            else lost = true;
                        } else {
                            final var i = QualeIngredient.CODEC.codec().parse(JsonOps.INSTANCE, f.json()).result();
                            if (i.isPresent()) items.add(i.get());
                            else lost = true;
                        }
                    }
                }
                if (lost) failed.merge(type, 1, Integer::sum);
                if (items.isEmpty() && fluids.isEmpty()) continue;
                final List<Entry> entries = new ArrayList<>(items.size() + fluids.size());
                for (final QualeIngredient q : items) {
                    final List<Item> named = q.items().now().stream().map(x -> x.value()).toList();
                    entries.add(new Entry(itemName(q), named, q.require(), false));
                }
                for (final QualeFluidIngredient q : fluids) entries.add(new Entry(fluidName(q), List.of(), q.require(), true));
                out.put(h.id(), List.copyOf(entries));
            } catch (final RuntimeException e) {
                failed.merge(type, 1, Integer::sum);
            }
        }
        final long ms = (System.nanoTime() - start) / 1_000_000L;
        return new RecipeIndex(Map.copyOf(out), ms, notEncoded, failed);
    }

    /** The summary line, without the "Qualia: " prefix. */
    public String summary(final int recipes) {
        final int ne = notEncoded.values().stream().mapToInt(Integer::intValue).sum();
        final int f = failed.values().stream().mapToInt(Integer::intValue).sum();
        return "recipe index of " + recipes + " recipe(s) in " + millis + " ms; " + byRecipe.size() + " with demands; "
                + ne + " not encoded, so only their item ingredients were read" + (notEncoded.isEmpty() ? "" : " (by type: " + notEncoded + ")")
                + "; " + f + " could not be read" + (failed.isEmpty() ? "" : " (by type: " + failed + ")");
    }

    /**
     * Each recipe passed through the network codec and back, as a NeoForge client receives it (connection type NEOFORGE); a recipe that fails the trip is left
     * out and counted in {@code dropped}, keyed by its recipe ID.
     */
    public static List<RecipeHolder<?>> networkCopies(final Collection<RecipeHolder<?>> recipes, final RegistryAccess access,
                                                      final Map<ResourceLocation, String> dropped) {
        final List<RecipeHolder<?>> out = new ArrayList<>(recipes.size());
        for (final RecipeHolder<?> h : recipes) {
            final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            try {
                RecipeHolder.STREAM_CODEC.encode(buf, h);
                out.add(RecipeHolder.STREAM_CODEC.decode(buf));
            } catch (final RuntimeException e) {
                dropped.put(h.id(), String.valueOf(e.getMessage()));
            } finally {
                buf.release();
            }
        }
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static DataResult<JsonElement> encode(final Recipe<?> recipe, final RegistryOps<JsonElement> ops) {
        final MapCodec codec = recipe.getSerializer().codec();
        return codec.codec().encodeStart(ops, recipe);
    }

    private static String typeOf(final Recipe<?> recipe) {
        try {
            final ResourceLocation id = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            return id == null ? "unregistered" : id.toString();
        } catch (final RuntimeException e) {
            return "unknown";
        }
    }

    private static Component itemName(final QualeIngredient i) {
        return i.items().entries().get(0).map(tag -> (Component) Component.literal("#" + tag.location()),
                h -> h.value().getDescription());
    }

    private static Component fluidName(final QualeFluidIngredient i) {
        return i.fluids().entries().get(0).map(tag -> (Component) Component.literal("#" + tag.location()),
                h -> h.value().getFluidType().getDescription());
    }

    public List<Entry> forRecipe(final ResourceLocation id) {
        return byRecipe.getOrDefault(id, List.of());
    }

    public Map<ResourceLocation, List<Entry>> all() {
        return byRecipe;
    }

    public long millis() {
        return millis;
    }

    /** Recipes whose codec refused to encode them, by recipe type: only their item ingredients were read. */
    public Map<String, Integer> notEncoded() {
        return notEncoded;
    }

    /** Recipes a step of which threw or whose Qualia ingredient did not parse, by recipe type. */
    public Map<String, Integer> failed() {
        return failed;
    }

    /** For the info pages: items by registry ID, for a stable page ID. */
    public static ResourceLocation idOf(final Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }
}
