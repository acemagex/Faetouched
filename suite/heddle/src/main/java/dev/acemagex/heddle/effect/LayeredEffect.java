package dev.acemagex.heddle.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.effect.Reading.Refused;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * An effect file of format 2: layers for each moment of a spell ({@code moments}), or simply {@code layers}, played as one.
 * Read with no game. Internal.
 *
 * @param moments each moment's layers; empty for a plain effect
 * @param plain   a plain effect's layers; empty for a spell's
 */
public record LayeredEffect(Map<EffectMoment, List<EffectLayer>> moments, List<EffectLayer> plain) {

    public static final int FORMAT = 2;
    public static final int MAX_LAYERS = 16;

    private static final Set<String> KEYS = Set.of("format", "note", "moments", "layers");
    private static final Set<String> MOMENTS = Stream.of(EffectMoment.values()).map(EffectMoment::word).collect(Collectors.toUnmodifiableSet());

    /** Whether a file is meant as one of this format: it says so, or has what only this format has. */
    public static boolean meant(final JsonElement json) {
        return is(json) || json instanceof JsonObject o && (o.has("moments") || o.has("layers"));
    }

    /** Whether the fade follows a moment by itself: once for a spell, so after its linger where it has one, and else after its impact. */
    public boolean fadesAfter(final EffectMoment m) {
        return moments.containsKey(EffectMoment.FADE) && m == (moments.containsKey(EffectMoment.LINGER) ? EffectMoment.LINGER : EffectMoment.IMPACT);
    }

    /** Whether a file is of this format, and not the first. */
    public static boolean is(final JsonElement json) {
        return json instanceof JsonObject o && o.get("format") instanceof JsonPrimitive p && p.isNumber() && p.getAsInt() == FORMAT;
    }

    /**
     * The effect, or why not, in words for the file's author; never a throw.
     *
     * @param library the layer files by ID
     */
    public static DataResult<LayeredEffect> read(final JsonElement json, final Map<ResourceLocation, JsonElement> library) {
        try {
            return DataResult.success(readOrThrow(json, library));
        } catch (final Refused e) {
            return DataResult.error(e::getMessage);
        } catch (final RuntimeException e) {
            return DataResult.error(() -> "the file holds a value of the wrong type: " + e.getMessage());
        }
    }

    private static LayeredEffect readOrThrow(final JsonElement json, final Map<ResourceLocation, JsonElement> library) {
        final JsonObject o = Reading.object(json, "an effect file", KEYS);
        if (!is(json)) throw new Refused("a file with moments or layers says \"format\": " + FORMAT);
        if (o.has("note")) Reading.text(o.get("note"), "note");
        if (o.has("moments") == o.has("layers")) throw new Refused("an effect file has either moments (a spell's) or layers (anything else)");
        if (o.has("layers")) return new LayeredEffect(Map.of(), layers(o.get("layers"), "layers", library));
        final JsonObject m = Reading.object(o.get("moments"), "moments", MOMENTS);
        if (m.isEmpty()) throw new Refused("moments names at least one of " + String.join(", ", Stream.of(EffectMoment.values()).map(EffectMoment::word).toList()));
        final Map<EffectMoment, List<EffectLayer>> out = new EnumMap<>(EffectMoment.class);
        for (final EffectMoment moment : EffectMoment.values()) {
            if (m.has(moment.word())) out.put(moment, layers(m.get(moment.word()), moment.word(), library));
        }
        return new LayeredEffect(Collections.unmodifiableMap(out), List.of());
    }

    private static List<EffectLayer> layers(final JsonElement json, final String where, final Map<ResourceLocation, JsonElement> library) {
        if (!(json instanceof JsonArray a) || a.isEmpty() || a.size() > MAX_LAYERS) throw new Refused(where + " is a list of 1 to " + MAX_LAYERS + " layers");
        final List<EffectLayer> out = new ArrayList<>();
        for (int i = 0; i < a.size(); i++) {
            try {
                out.add(EffectLayer.read(a.get(i), library));
            } catch (final Refused e) {
                throw new Refused(where + ", layer " + (i + 1) + ": " + e.getMessage());
            }
        }
        return List.copyOf(out);
    }

    /** Every effect file and layer file of a set read together: what was read, and what was refused with its reason. */
    public record Library(Map<ResourceLocation, LayeredEffect> effects, Map<ResourceLocation, String> refused) {
        public static Library read(final Map<ResourceLocation, JsonElement> files, final Map<ResourceLocation, JsonElement> layers) {
            final Map<ResourceLocation, LayeredEffect> out = new TreeMap<>();
            final Map<ResourceLocation, String> bad = new TreeMap<>();
            files.forEach((id, json) -> {
                final DataResult<LayeredEffect> r = LayeredEffect.read(json, layers);
                r.result().ifPresent(e -> out.put(id, e));
                r.error().ifPresent(e -> bad.put(id, e.message()));
            });
            return new Library(Collections.unmodifiableMap(out), Collections.unmodifiableMap(bad));
        }
    }

    /** What a set of layers costs at its peak. */
    public record Cost(int layers, int sprites, double cover, int photon) {

        /** @param run how long the moment lasts, in ticks; below 1 for one that does not last by itself */
        public static Cost of(final List<EffectLayer> layers, final int run) {
            int sprites = 0;
            int photon = 0;
            double cover = 0;
            for (final EffectLayer l : layers) {
                sprites += l.peak(run);
                cover += l.cover(run);
                if (l.what() instanceof EffectLayer.What.Photon) photon++;
            }
            return new Cost(layers.size(), sprites, cover, photon);
        }

        public String line() {
            return String.format(java.util.Locale.ROOT, "%d layer%s, up to %d sprites, %.1f square blocks of blending%s", layers, layers == 1 ? "" : "s", sprites, cover,
                    photon == 0 ? "" : ", and " + photon + " Photon effect" + (photon == 1 ? "" : "s") + ", not counted");
        }
    }
}
