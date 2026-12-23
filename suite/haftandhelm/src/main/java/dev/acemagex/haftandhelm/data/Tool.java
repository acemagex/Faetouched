package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * A layout: which items are made of which parts, from {@code data/<namespace>/haftandhelm/tool/<path>.json}.
 *
 * @param parts by the place each has on the tool ({@code edge}, {@code haft}), in the file's order
 * @param abilities the names of the item abilities it has (NeoForge's: {@code axe_strip}, {@code sword_sweep})
 */
public record Tool(ResourceLocation id, List<ResourceLocation> items, Map<String, Part> parts, Set<String> abilities, JsonObject source) {

    public Tool {
        items = List.copyOf(items);
        parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
        abilities = Set.copyOf(abilities);
    }
}
