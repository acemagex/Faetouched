package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What a piece gives by what is on its own stack, besides what its file says of every such item: a dye that does the same on any
 * cloth, or how fine the cloth is. From {@code data/<namespace>/haftandhelm/trait/<path>.json}.
 *
 * @param name what a player reads of a piece that has it
 * @param places where on a tool the piece has to go; empty: anywhere
 * @param when asked of the piece's stack, and of nothing else
 * @param attributes as a piece's own, each asked of the same stack
 * @param pricks as a piece's own
 */
public record Trait(ResourceLocation id, String name, Set<String> places, Condition when, Map<ResourceLocation, Quantity> attributes, List<Against> against, Optional<Quantity> pricks,
        JsonObject source) {

    /** @param share as a piece's own */
    public record Against(DamageMatch what, Quantity share) { }

    public Trait {
        places = Set.copyOf(places);
        attributes = Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
        against = List.copyOf(against);
    }

    /** Whether a piece that goes there has it. */
    public boolean on(final String place, final RuleContext piece) {
        return (places.isEmpty() || places.contains(place)) && when.test(piece).passed();
    }
}
