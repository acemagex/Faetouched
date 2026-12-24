package dev.acemagex.cotter.grade;

import com.google.common.collect.MapMaker;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import dev.acemagex.cotter.Cotter;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/**
 * The ID a machine posts under, by the recipe object, which is all that Create hands on. An object is kept for as long as
 * something holds it: a mixer that ran while the data was loaded anew finishes with the old one.
 */
final class RecipeIds {

    /** Weak and by identity: a recipe has no equality of its own that holds. */
    private static final Map<Recipe<?>, Optional<ResourceLocation>> KNOWN = new MapMaker().weakKeys().makeMap();

    private RecipeIds() {
    }

    /** Empty for one the server did not load by itself, such as a single step of a sequenced assembly. */
    static Optional<ResourceLocation> of(final Level level, final Recipe<?> recipe) {
        final Optional<ResourceLocation> known = KNOWN.get(recipe);
        if (known != null) return known;
        for (final RecipeHolder<?> h : level.getRecipeManager().getRecipes()) KNOWN.put(h.value(), Optional.of(machine(h)));
        // what is not there now is looked for once only
        return KNOWN.computeIfAbsent(recipe, r -> Optional.empty());
    }

    /** Create's own kinds post nothing but through Cotter. The others are a hand's or a furnace's as well, and theirs is another ID. */
    private static ResourceLocation machine(final RecipeHolder<?> h) {
        return h.value() instanceof ProcessingRecipe<?, ?> ? h.id() : Cotter.id("machine/" + h.id().getNamespace() + "/" + h.id().getPath());
    }
}
