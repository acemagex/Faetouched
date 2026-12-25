package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.resources.ResourceLocation;

/**
 * Which pieces make which tool, from {@code data/<namespace>/haftandhelm/build/<path>.json}.
 *
 * @param of the shapes that fit at each place it needs, in the file's order; the piece at the first carries the tool's name
 * @param mayHave the same for places it can do without
 * @param makes an item of the mod's class with a tool file
 * @param components what else the made stack has
 */
public record Build(ResourceLocation id, Map<String, Set<String>> of, Map<String, Set<String>> mayHave, ResourceLocation makes, DataComponentPatch components, JsonObject source) {

    /** How a set of pieces stands to a build: all it needs, some of it, or something that is no part of it. */
    public enum Fit { WHOLE, BEGUN, NOT }

    public Build {
        of = Collections.unmodifiableMap(new LinkedHashMap<>(of));
        mayHave = Collections.unmodifiableMap(new LinkedHashMap<>(mayHave));
    }

    private Set<String> shapes(final String place) {
        return of.getOrDefault(place, mayHave.getOrDefault(place, Set.of()));
    }

    /** @param pieces the shape at each place that has one */
    public Fit fit(final Map<String, String> pieces) {
        if (!pieces.entrySet().stream().allMatch(e -> shapes(e.getKey()).contains(e.getValue()))) return Fit.NOT;
        return pieces.keySet().containsAll(of.keySet()) ? Fit.WHOLE : Fit.BEGUN;
    }

    /** Whether a piece of this shape fits at that place. */
    public boolean takes(final String place, final String shape) {
        return shapes(place).contains(shape);
    }

    /** The places it needs that have none of these pieces, in its order. */
    public List<String> lacks(final Map<String, String> pieces) {
        return of.keySet().stream().filter(place -> !pieces.containsKey(place)).toList();
    }

    /** Whether some set of pieces would be both this and that one. */
    boolean clashes(final Build other) {
        return Stream.concat(of.keySet().stream(), other.of.keySet().stream()).allMatch(place -> !Collections.disjoint(shapes(place), other.shapes(place)));
    }

    /** Its places in order: those it needs, then those it may have. */
    public List<String> places() {
        return Stream.concat(of.keySet().stream(), mayHave.keySet().stream()).toList();
    }
}
