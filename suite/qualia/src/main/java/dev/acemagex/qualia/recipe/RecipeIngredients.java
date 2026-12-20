package dev.acemagex.qualia.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;

/**
 * Builds the two ingredients from their parts (0.8.0), through the same codec a recipe file goes through, so code,
 * scripts and data cannot disagree. Every fault is an {@link IllegalArgumentException} naming it.
 */
public final class RecipeIngredients {

    private RecipeIngredients() {
    }

    public static Ingredient item(final List<String> items, final List<JsonObject> require) {
        final DataResult<QualeIngredient> r = QualeIngredient.CODEC.codec().parse(JsonOps.INSTANCE, json("items", items, require));
        return new Ingredient(r.getOrThrow(m -> new IllegalArgumentException("qualia:quale: " + m)));
    }

    public static FluidIngredient fluid(final List<String> fluids, final List<JsonObject> require) {
        final DataResult<QualeFluidIngredient> r = QualeFluidIngredient.CODEC.codec().parse(JsonOps.INSTANCE, json("fluids", fluids, require));
        return r.getOrThrow(m -> new IllegalArgumentException("qualia:fluid_quale: " + m));
    }

    private static JsonObject json(final String key, final List<String> members, final List<JsonObject> require) {
        final JsonObject o = new JsonObject();
        final JsonArray m = new JsonArray();
        for (final String s : members) m.add(new JsonPrimitive(s));
        o.add(key, m);
        final JsonArray r = new JsonArray();
        for (final JsonObject d : require) r.add(d.deepCopy());
        o.add("require", r);
        return o;
    }
}
