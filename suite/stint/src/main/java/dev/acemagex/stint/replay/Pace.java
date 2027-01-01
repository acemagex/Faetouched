package dev.acemagex.stint.replay;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * A pace file ({@code data/<namespace>/stint/pace/<path>.json}, docs/acts-and-replay.md): how fast a worker does a kind of work. Pure.
 *
 * @param step     the step type it is for
 * @param sequence the one craft it is for; empty for all that have no file of their own
 * @param ticks    the ticks for each measure of work ({@link dev.acemagex.stint.api.Measure#work})
 * @param between  the ticks before each stroke
 */
public record Pace(ResourceLocation step, Optional<ResourceLocation> sequence, double ticks, int between) {

    public static final int FORMAT = 1;
    private static final double MOST = 1200;
    private static final Set<String> KEYS = Set.of("format", "step", "sequence", "ticks", "between");

    /** Of a kind of work with no file: an act each half second. */
    public static Pace plain(final ResourceLocation step) {
        return new Pace(step, Optional.empty(), 10, 10);
    }

    /** Reads a file. @throws IllegalArgumentException saying what is wrong, for a person */
    public static Pace read(final JsonElement json) {
        if (json == null || !json.isJsonObject()) throw new IllegalArgumentException("a pace file is an object");
        final JsonObject o = json.getAsJsonObject();
        for (final String k : o.keySet()) if (!KEYS.contains(k)) throw new IllegalArgumentException("a pace file has no key \"" + k + "\"");
        final double format = number(o, "format", 0, Double.MAX_VALUE);
        if (format != FORMAT) throw new IllegalArgumentException("format " + o.get("format") + " is not one this Stint reads (" + FORMAT + ")");
        final double between = o.has("between") ? number(o, "between", 0, MOST) : 0;
        if (between != Math.rint(between)) throw new IllegalArgumentException("\"between\" is a whole number of ticks");
        return new Pace(id(o, "step"), o.has("sequence") ? Optional.of(id(o, "sequence")) : Optional.empty(), number(o, "ticks", 0.05, MOST), (int) between);
    }

    private static double number(final JsonObject o, final String key, final double least, final double most) {
        final JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("\"" + key + "\" is a number, and required");
        final double v = e.getAsDouble();
        if (!(v >= least && v <= most)) throw new IllegalArgumentException("\"" + key + "\" is from " + least + " to " + most + ", not " + v);
        return v;
    }

    private static ResourceLocation id(final JsonObject o, final String key) {
        final JsonElement e = o.get(key);
        final ResourceLocation id = e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && e.getAsString().indexOf(':') > 0 ? ResourceLocation.tryParse(e.getAsString()) : null;
        if (id == null) throw new IllegalArgumentException("\"" + key + "\" is an ID with its namespace, not " + e);
        return id;
    }
}
