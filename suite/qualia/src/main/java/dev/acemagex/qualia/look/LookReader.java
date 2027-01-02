package dev.acemagex.qualia.look;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Spelling;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.effect.EffectFile;
import dev.acemagex.qualia.effect.EffectReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads a look file (suite/qualia/docs/look-tints.md). Twice: at a resource reload for its form alone ({@code bind} null:
 * keys, colours, render types, every number), and once the client's definitions are known, in full: the quale and each
 * {@code when} against its shape, the entity types against the registry, the particles with the connection's
 * registries. Needs no game. Internal.
 */
public final class LookReader {

    public static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("qualia", "look"), 1).build();
    /** Under {@code assets/<namespace>/}. */
    public static final String FOLDER = "qualia/look";

    private static final Set<String> FILE_KEYS = Set.of(DataFormat.KEY, "quale", "on", "tint", "overlays", "glow", "particles", "name", "fleece");
    private static final Set<String> LISTS = Set.of("tint", "overlays", "glow", "particles", "name", "fleece");
    private static final Set<String> TINT_KEYS = Set.of("when", "mode", "colour", "degrees");
    private static final Set<String> OVERLAY_KEYS = Set.of("when", "texture", "render");
    private static final Set<String> GLOW_KEYS = Set.of("when", "colour");
    private static final Set<String> FLEECE_KEYS = Set.of("when", "texture", "colourise", "thicker");
    private static final Set<String> SHIFTS = Set.of("paler", "lighter", "richer", "warmer");
    private static final Set<String> NAME_KEYS = Set.of("when", "text", "show");
    private static final Pattern COLOUR = Pattern.compile("#[0-9A-Fa-f]{6}");

    /**
     * What a full read checks against.
     *
     * @param qualia the client's declared qualia
     * @param entityTypes whether an entity type ID is registered
     * @param particles reads a particle as data writes it, with the connection's registries
     * @param texts reads a name's text component, with the connection's registries
     */
    public record Bind(Function<ResourceLocation, Optional<Quale>> qualia, Predicate<ResourceLocation> entityTypes,
            Function<JsonElement, DataResult<ParticleOptions>> particles, Function<JsonElement, DataResult<Component>> texts) {
    }

    /** A text component read with no registries: the form check's reader. */
    public static DataResult<Component> textForm(final JsonElement element) {
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, element);
    }

    private LookReader() {
    }

    /** The file a look file's ID is read from, for messages. */
    public static ResourceLocation fileOf(final ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), FOLDER + "/" + id.getPath() + ".json");
    }

    /** Reads a file; with {@code bind} null, its form only (the result's quale-dependent parts are then empty). Every refusal starts with the file's name. */
    public static DataResult<LookFile> read(final ResourceLocation id, final JsonElement element, @Nullable final Bind bind) {
        final ResourceLocation file = fileOf(id);
        DataResult<LookFile> r;
        try {
            r = readInner(id, file, element, bind);
        } catch (final RuntimeException e) {
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> m.startsWith(file.toString()) ? m : file + ": " + m);
    }

    private static DataResult<LookFile> readInner(final ResourceLocation id, final ResourceLocation file, final JsonElement element, @Nullable final Bind bind) {
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> "a look file holds one JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = FORMAT.check(json, file);
        if (format.error().isPresent()) return format.map(v -> null);
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("qualia")) {
            return DataResult.error(() -> "a look file sits in a pack's or a mod's own namespace, not \"" + id.getNamespace() + "\"");
        }
        final DataResult<Void> keys = keys(json, FILE_KEYS, "a look file");
        if (keys.error().isPresent()) return keys.map(v -> null);

        // on: entities only
        final JsonElement onJson = json.get("on");
        if (onJson == null || !onJson.isJsonObject()) return DataResult.error(() -> "\"on\" is {\"entities\": [...]} (an item's look is its model: suite/qualia/docs/look-overlays-and-items.md)");
        final DataResult<Void> onKeys = keys(onJson.getAsJsonObject(), Set.of("entities"), "\"on\"");
        if (onKeys.error().isPresent()) return onKeys.map(v -> null);
        final Set<ResourceLocation> types = new LinkedHashSet<>();
        final Set<ResourceLocation> tags = new LinkedHashSet<>();
        final DataResult<Void> named = names(onJson.getAsJsonObject().get("entities"), bind == null ? rl -> true : bind.entityTypes(), types, tags);
        if (named.error().isPresent()) return named.map(v -> null);

        // the quale
        final JsonElement qj = json.get("quale");
        final ResourceLocation qid = qj != null && qj.isJsonPrimitive() && qj.getAsJsonPrimitive().isString() && qj.getAsString().contains(":") ? ResourceLocation.tryParse(qj.getAsString()) : null;
        if (qid == null) return DataResult.error(() -> "\"quale\" is a quale's ID (namespace:path), not " + qj);
        final Quale quale;
        if (bind != null) {
            final Optional<Quale> declared = bind.qualia().apply(qid);
            if (declared.isEmpty()) return DataResult.error(() -> "\"quale\": no quale " + qid + " is declared");
            if (!declared.get().carries(Carrier.ENTITY)) return DataResult.error(() -> "\"quale\": " + qid + " does not sit on entities (its carriers do not list \"entity\")");
            quale = declared.get();
        } else {
            quale = null;
        }
        final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens = quale != null ? w -> EffectReader.when(w, quale) : LookReader::whenForm;

        boolean any = false;
        for (final String l : LISTS) any |= json.has(l);
        if (!any) return DataResult.error(() -> "a look file has at least one of \"tint\", \"overlays\", \"glow\", \"particles\", \"name\" and \"fleece\"");

        final List<LookFile.Tint> tints = new ArrayList<>();
        final DataResult<Void> t = list(json, "tint", (e, i) -> tint(e, whens).map(x -> {
            tints.add(x);
            return null;
        }));
        if (t.error().isPresent()) return t.map(v -> null);
        final List<LookFile.Overlay> overlays = new ArrayList<>();
        final DataResult<Void> o = list(json, "overlays", (e, i) -> overlay(e, whens).map(x -> {
            overlays.add(x);
            return null;
        }));
        if (o.error().isPresent()) return o.map(v -> null);
        final List<LookFile.Glow> glows = new ArrayList<>();
        final DataResult<Void> g = list(json, "glow", (e, i) -> glow(e, whens).map(x -> {
            glows.add(x);
            return null;
        }));
        if (g.error().isPresent()) return g.map(v -> null);
        final List<EffectFile.ParticleEntry> particles = new ArrayList<>();
        final Function<JsonElement, DataResult<ParticleOptions>> particleReader = bind != null ? bind.particles() : LookReader::particleForm;
        final DataResult<Void> p = list(json, "particles", (e, i) -> EffectReader.readParticle(e, i, particleReader, whens, false).map(x -> {
            particles.add(x);
            return null;
        }));
        if (p.error().isPresent()) return p.map(v -> null);
        final List<LookFile.Name> names = new ArrayList<>();
        final DataResult<Void> n = list(json, "name", (e, i) -> name(e, whens, bind != null ? bind.texts() : LookReader::textForm).map(x -> {
            names.add(x);
            return null;
        }));
        if (n.error().isPresent()) return n.map(v -> null);
        final List<LookFile.Fleece> fleeces = new ArrayList<>();
        final DataResult<Void> w = list(json, "fleece", (e, i) -> fleece(e, whens).map(x -> {
            fleeces.add(x);
            return null;
        }));
        if (w.error().isPresent()) return w.map(v -> null);
        return DataResult.success(new LookFile(id, qid, types, tags, tints, overlays, glows, bind == null ? List.of() : particles, names, fleeces));
    }

    // ---- entries

    private interface EntryReader {
        DataResult<Void> read(JsonElement e, int index);
    }

    private static DataResult<Void> list(final JsonObject json, final String key, final EntryReader reader) {
        final JsonElement l = json.get(key);
        if (l == null) return DataResult.success(null);
        if (!l.isJsonArray() || l.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"" + key + "\" is a list of one or more entries");
        final JsonArray arr = l.getAsJsonArray();
        for (int i = 0; i < arr.size(); i++) {
            final int at = i;
            final DataResult<Void> r = reader.read(arr.get(i), i);
            if (r.error().isPresent()) return r.mapError(m -> "\"" + key + "\"[" + at + "]: " + m);
        }
        return DataResult.success(null);
    }

    private static DataResult<LookFile.Tint> tint(final JsonElement element, final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), TINT_KEYS);
        if (settled.error().isPresent()) return settled.map(v -> null);
        final JsonObject o = settled.getOrThrow();
        // before the unknown-key check, so a 0.6 file gets the reason, not a bare "unknown key" (suite/qualia/docs/look-tints.md)
        if (o.has("by")) return DataResult.error(() -> "\"by\" is gone in 0.7.0: Qualia picks the route itself; remove it");
        final DataResult<Void> k = keys(o, TINT_KEYS, "a tint entry");
        if (k.error().isPresent()) return k.map(v -> null);
        final JsonElement given = o.get("mode");
        final JsonElement m = given != null && given.isJsonPrimitive() && given.getAsJsonPrimitive().isString() ? new JsonPrimitive(Spelling.word(given.getAsString(), Recolour.MODES)) : given;
        final DataResult<Recolour.Mode> mode = choice(m, "mode", Recolour.Mode.values(), Recolour.Mode.MULTIPLY, x -> x.id);
        if (mode.error().isPresent()) return mode.map(v -> null);
        final Recolour.Mode md = mode.getOrThrow();
        final JsonElement c = o.get("colour");
        int rgb = LookFile.NO_COLOUR;
        if (c == null) {
            if (md != Recolour.Mode.HUE_SHIFT) return DataResult.error(() -> "\"colour\" is required: \"#RRGGBB\"");
        } else {
            final DataResult<Integer> r = colour(c);
            if (r.error().isPresent()) return r.map(v -> null);
            rgb = r.getOrThrow();
        }
        int degrees = 0;
        final JsonElement d = o.get("degrees");
        if (md == Recolour.Mode.HUE_SHIFT) {
            final DataResult<Integer> dr = degrees(d);
            if (dr.error().isPresent()) return dr.map(v -> null);
            degrees = dr.getOrThrow();
        } else if (d != null) {
            return DataResult.error(() -> "\"degrees\" is for mode \"hue_shift\" only, not \"" + md.id + "\"");
        }
        final DataResult<Optional<EffectFile.When>> when = whens.apply(o.get("when"));
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new LookFile.Tint(when.getOrThrow(), rgb, md, degrees));
    }

    /** A {@code hue_shift}'s degrees: a whole number from -360 to 360, read modulo 360 into 0..359. */
    static DataResult<Integer> degrees(final JsonElement d) {
        if (d == null) return DataResult.error(() -> "\"degrees\" is required for mode \"hue_shift\": a whole number from -360 to 360");
        if (!d.isJsonPrimitive() || !d.getAsJsonPrimitive().isNumber()) return DataResult.error(() -> "\"degrees\" is a whole number from -360 to 360, not " + d);
        final double v = d.getAsDouble();
        if (v != Math.rint(v) || v < -360 || v > 360) return DataResult.error(() -> "\"degrees\" is a whole number from -360 to 360, not " + d);
        return DataResult.success(Math.floorMod((int) v, 360));
    }

    private static DataResult<LookFile.Overlay> overlay(final JsonElement element, final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        final DataResult<Void> k = keys(o, OVERLAY_KEYS, "an overlay entry");
        if (k.error().isPresent()) return k.map(v -> null);
        final DataResult<ResourceLocation> texture = texture(o.get("texture"));
        if (texture.error().isPresent()) return texture.map(v -> null);
        final DataResult<LookFile.Render> render = choice(o.get("render"), "render", LookFile.Render.values(), LookFile.Render.CUTOUT, r -> r.id);
        if (render.error().isPresent()) return render.map(v -> null);
        final DataResult<Optional<EffectFile.When>> when = whens.apply(o.get("when"));
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new LookFile.Overlay(when.getOrThrow(), texture.getOrThrow(), render.getOrThrow()));
    }

    private static DataResult<LookFile.Fleece> fleece(final JsonElement element, final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), FLEECE_KEYS);
        if (settled.error().isPresent()) return settled.map(v -> null);
        final JsonObject o = settled.getOrThrow();
        final DataResult<Void> k = keys(o, FLEECE_KEYS, "a fleece entry");
        if (k.error().isPresent()) return k.map(v -> null);
        if (!o.has("texture") && !o.has("colourise") && !o.has("thicker")) return DataResult.error(() -> "a fleece entry has at least one of \"texture\", \"colourise\" and \"thicker\"");
        final DataResult<Optional<ResourceLocation>> texture = o.has("texture") ? texture(o.get("texture")).map(Optional::of) : DataResult.success(Optional.empty());
        if (texture.error().isPresent()) return texture.map(v -> null);
        final DataResult<FleeceColour> colour = o.has("colourise") ? shift(o.get("colourise")) : DataResult.success(FleeceColour.SAME);
        if (colour.error().isPresent()) return colour.map(v -> null);
        final DataResult<Optional<EffectFile.When>> when = whens.apply(o.get("when"));
        if (when.error().isPresent()) return when.map(v -> null);
        float thicker = 0;
        final JsonElement by = o.get("thicker");
        if (by != null) {
            final double v = by.isJsonPrimitive() && by.getAsJsonPrimitive().isNumber() ? by.getAsDouble() : Double.NaN;
            if (!(v > 0 && v <= LookFile.Fleece.MOST_THICKER)) return DataResult.error(() -> "\"thicker\" is a number of pixels above 0 and at most 2, not " + by);
            thicker = (float) v;
        }
        return DataResult.success(new LookFile.Fleece(when.getOrThrow(), texture.getOrThrow(), colour.getOrThrow(), thicker));
    }

    /** A fleece entry's {@code colourise}: one or more of its four numbers. */
    private static DataResult<FleeceColour> shift(final JsonElement element) {
        if (!element.isJsonObject() || element.getAsJsonObject().size() == 0) return DataResult.error(() -> "\"colourise\" is an object with one or more of \"paler\", \"lighter\", \"richer\" and \"warmer\"");
        final JsonObject o = element.getAsJsonObject();
        final DataResult<Void> k = keys(o, SHIFTS, "\"colourise\"");
        if (k.error().isPresent()) return k.map(v -> null);
        final float[] by = new float[4];
        final String[] names = {"paler", "lighter", "richer", "warmer"};
        for (int i = 0; i < 4; i++) {
            final String name = names[i];
            final JsonElement e = o.get(name);
            if (e == null) continue;
            final double v = e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : Double.NaN;
            if (!(Math.abs(v) <= FleeceColour.MOST)) return DataResult.error(() -> "\"" + name + "\" is a number from -100 to 100, not " + e);
            by[i] = (float) v;
        }
        return DataResult.success(new FleeceColour(by[0], by[1], by[2], by[3]));
    }

    private static DataResult<LookFile.Glow> glow(final JsonElement element, final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), GLOW_KEYS);
        if (settled.error().isPresent()) return settled.map(v -> null);
        final JsonObject o = settled.getOrThrow();
        final DataResult<Void> k = keys(o, GLOW_KEYS, "a glow entry");
        if (k.error().isPresent()) return k.map(v -> null);
        OptionalInt rgb = OptionalInt.empty();
        if (o.has("colour")) {
            final DataResult<Integer> c = colour(o.get("colour"));
            if (c.error().isPresent()) return c.map(v -> null);
            rgb = OptionalInt.of(c.getOrThrow());
        }
        final DataResult<Optional<EffectFile.When>> when = whens.apply(o.get("when"));
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new LookFile.Glow(when.getOrThrow(), rgb));
    }

    private static DataResult<LookFile.Name> name(final JsonElement element, final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens,
            final Function<JsonElement, DataResult<Component>> texts) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        final DataResult<Void> k = keys(o, NAME_KEYS, "a name entry");
        if (k.error().isPresent()) return k.map(v -> null);
        final JsonElement tj = o.get("text");
        if (tj == null) return DataResult.error(() -> "\"text\" is required: a text component, such as {\"translate\": \"mypack.look.silver_cow\"}");
        final DataResult<Component> text = texts.apply(tj);
        if (text.error().isPresent()) return text.<LookFile.Name>map(v -> null).mapError(m -> "\"text\": " + m);
        final DataResult<LookFile.Show> show = choice(o.get("show"), "show", LookFile.Show.values(), LookFile.Show.LOOKED_AT, s -> s.id);
        if (show.error().isPresent()) return show.map(v -> null);
        final DataResult<Optional<EffectFile.When>> when = whens.apply(o.get("when"));
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new LookFile.Name(when.getOrThrow(), text.getOrThrow(), show.getOrThrow()));
    }

    // ---- parts

    /** A texture as the game draws it: its full path, ending in {@code .png}. */
    private static DataResult<ResourceLocation> texture(final JsonElement tx) {
        final ResourceLocation texture = tx != null && tx.isJsonPrimitive() && tx.getAsJsonPrimitive().isString() && tx.getAsString().contains(":") ? ResourceLocation.tryParse(tx.getAsString()) : null;
        if (texture == null) return DataResult.error(() -> "\"texture\" is a texture's full path (namespace:textures/entity/....png), not " + tx);
        if (!texture.getPath().endsWith(".png")) return DataResult.error(() -> "\"texture\" is a full path ending in .png, as the game draws it: " + texture);
        return DataResult.success(texture);
    }

    /** A colour as {@code "#RRGGBB"}, as 0xRRGGBB. */
    public static DataResult<Integer> colour(final JsonElement c) {
        if (c == null || !c.isJsonPrimitive() || !c.getAsJsonPrimitive().isString() || !COLOUR.matcher(c.getAsString()).matches()) {
            return DataResult.error(() -> "a colour is \"#RRGGBB\", six hex digits, not " + c);
        }
        return DataResult.success(Integer.parseInt(c.getAsString().substring(1), 16));
    }

    private static <E> DataResult<E> choice(final JsonElement j, final String key, final E[] values, final E fallback, final Function<E, String> id) {
        if (j == null) return DataResult.success(fallback);
        if (j.isJsonPrimitive() && j.getAsJsonPrimitive().isString()) {
            for (final E v : values) if (id.apply(v).equals(j.getAsString())) return DataResult.success(v);
        }
        final List<String> names = new ArrayList<>();
        for (final E v : values) names.add(id.apply(v));
        return DataResult.error(() -> "\"" + key + "\" is one of " + names + ", not " + j);
    }

    /** A {@code when} at the form check: one test with one value; the shape checks it once the quale is known. */
    private static DataResult<Optional<EffectFile.When>> whenForm(final JsonElement w) {
        if (w == null) return DataResult.success(Optional.empty());
        if (!w.isJsonObject() || w.getAsJsonObject().size() != 1) return DataResult.error(() -> "\"when\" is one test, such as {\"at_least\": 50}, not " + w);
        return DataResult.success(Optional.empty());
    }

    /** A particle at the form check: an ID or an object with a {@code type}; its options are read once registries exist. */
    private static DataResult<ParticleOptions> particleForm(final JsonElement j) {
        final JsonElement type = j.isJsonObject() ? j.getAsJsonObject().get("type") : j;
        if (type == null || !type.isJsonPrimitive() || !type.getAsJsonPrimitive().isString() || ResourceLocation.tryParse(type.getAsString()) == null) {
            return DataResult.error(() -> "a particle type's ID, or an object with its \"type\" and options, not " + j);
        }
        return DataResult.success(null);
    }

    private static DataResult<Void> keys(final JsonObject o, final Set<String> allowed, final String what) {
        for (final String key : o.keySet()) {
            if (!allowed.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (" + what + " has " + String.join(", ", allowed.stream().sorted().toList()) + ")");
        }
        return DataResult.success(null);
    }

    private static DataResult<Void> names(final JsonElement list, final Predicate<ResourceLocation> registered, final Set<ResourceLocation> ids, final Set<ResourceLocation> tags) {
        if (list == null || !list.isJsonArray() || list.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"on\": \"entities\" is a list of one or more entity type IDs or #tags");
        int i = 0;
        for (final JsonElement e : list.getAsJsonArray()) {
            final int at = i++;
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"on\": \"entities\"[" + at + "] is an ID or a #tag, not " + e);
            final String text = e.getAsString();
            final boolean tag = text.startsWith("#");
            final String idText = tag ? text.substring(1) : text;
            final ResourceLocation rl = idText.contains(":") ? ResourceLocation.tryParse(idText) : null;
            if (rl == null) return DataResult.error(() -> "\"on\": \"entities\"[" + at + "]: \"" + text + "\" is not an ID (namespace:path) or a #tag");
            if (tag) {
                tags.add(rl);
            } else {
                if (!registered.test(rl)) return DataResult.error(() -> "\"on\": \"entities\"[" + at + "]: no entity type " + rl + " is registered");
                ids.add(rl);
            }
        }
        return DataResult.success(null);
    }
}
