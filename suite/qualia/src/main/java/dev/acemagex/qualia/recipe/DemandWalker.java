package dev.acemagex.qualia.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds Qualia's ingredients in a recipe written as JSON (0.8.0), at any depth: a recipe viewer encodes each recipe
 * with its own serializer's codec and walks the result, so a demand is found in any recipe type (Create's flat sized
 * fluid form, Multiblocked2's inputs map, a list) without naming the mod that owns it. Pure: no game is needed.
 */
public final class DemandWalker {

    public static final String ITEM_TYPE = "qualia:quale";
    public static final String FLUID_TYPE = "qualia:fluid_quale";

    /** One ingredient found: whether it takes fluids, and its JSON object as written. */
    public record Found(boolean fluid, JsonObject json) {
    }

    private DemandWalker() {
    }

    public static List<Found> find(final JsonElement recipe) {
        final List<Found> out = new ArrayList<>();
        walk(recipe, out, 0);
        return out;
    }

    private static void walk(final JsonElement e, final List<Found> out, final int depth) {
        if (e == null || depth > 64) return;
        if (e.isJsonArray()) {
            for (final JsonElement x : (JsonArray) e) walk(x, out, depth + 1);
        } else if (e.isJsonObject()) {
            final JsonObject o = e.getAsJsonObject();
            final JsonElement type = o.get("type");
            if (type != null && type.isJsonPrimitive() && type.getAsJsonPrimitive().isString()) {
                final String t = type.getAsString();
                // An ingredient has require and its items or fluids: Heddle's qualia:quale quantity, inside a recipe's
                // rule, shares the type name and has neither (B-114).
                final boolean fluid = FLUID_TYPE.equals(t);
                if ((ITEM_TYPE.equals(t) || fluid) && o.has("require") && o.has(fluid ? "fluids" : "items")) {
                    out.add(new Found(fluid, o.deepCopy()));
                    return;
                }
            }
            for (final var entry : o.entrySet()) walk(entry.getValue(), out, depth + 1);
        }
    }
}
