package dev.acemagex.qualia.quale;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Spelling;
import dev.acemagex.qualia.api.Band;
import dev.acemagex.qualia.api.BandRange;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.DeathRule;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.api.ShapeType;
import dev.acemagex.qualia.shape.Shapes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads one quale file into a {@link Quale}, or refuses it with a message naming the file. The one function the
 * reload listener, {@code /qualia check} and the client's copy of the synced definitions all go through.
 */
public final class QualeReader {

    /** The quale file's format. */
    public static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("qualia", "quale"), 1).build();
    /** Where quale files sit in a data pack: {@code data/<namespace>/qualia/quale/<path>.json}. */
    public static final String FOLDER = "qualia/quale";
    private static final Set<String> KEYS = Set.of(DataFormat.KEY, "shape", "default", "carriers", "combine", "name", "colour", "bands", "on_death", "description");
    /** Carry aggregates that pick one input's value: never a quale's combine (a merge has no random source and repeats at every pour). */
    private static final Set<String> PICKS = Set.of("pick", "pick_each");
    private static final Set<String> BAND_KEYS = Set.of("from", "to", "band");

    private final Shapes shapes;

    public QualeReader(final Shapes shapes) {
        this.shapes = shapes;
    }

    /** The file a quale ID is read from, for messages: {@code mypack:qualia/quale/cut.json}. */
    public static ResourceLocation fileOf(final ResourceLocation quale) {
        return ResourceLocation.fromNamespaceAndPath(quale.getNamespace(), FOLDER + "/" + quale.getPath() + ".json");
    }

    /**
     * Reads a quale. Every refusal starts with the file's name.
     *
     * @param id the quale's ID
     * @param file the file named in refusals
     */
    public DataResult<Quale> read(final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        DataResult<Quale> r;
        try {
            r = readInner(id, file, element);
        } catch (final RuntimeException e) {
            // a mod's shape that throws (in parse, combines, tests...) or breaks its own bounds refuses this file, never the whole load
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> m.startsWith(file.toString()) ? m : file + ": " + m);
    }

    private DataResult<Quale> readInner(final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> "a quale file holds one JSON object");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), KEYS);
        if (settled.error().isPresent()) return settled.map(v -> null);
        final JsonObject json = settled.getOrThrow();
        final DataResult<Integer> format = FORMAT.check(json, file);
        if (format.error().isPresent()) return format.map(v -> null);
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("qualia")) {
            return DataResult.error(() -> "a quale is declared in a pack's or a mod's own namespace, not \"" + id.getNamespace() + "\"");
        }
        for (final String key : json.keySet()) {
            if (!KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (a quale file has " + String.join(", ", KEYS.stream().sorted().toList()) + ")");
        }

        // shape
        final JsonElement shapeJson = json.get("shape");
        final JsonObject settings;
        if (shapeJson == null) return DataResult.error(() -> "\"shape\" is required");
        if (shapeJson.isJsonPrimitive() && shapeJson.getAsJsonPrimitive().isString()) {
            settings = new JsonObject();
            settings.addProperty("type", shapeJson.getAsString());
        } else if (shapeJson.isJsonObject()) {
            settings = shapeJson.getAsJsonObject().deepCopy();
        } else {
            return DataResult.error(() -> "\"shape\" is a shape type's name or an object with a \"type\"");
        }
        final JsonElement typeJson = settings.get("type");
        if (typeJson == null || !typeJson.isJsonPrimitive() || !typeJson.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"shape\" needs a \"type\"");
        final String typeText = typeJson.getAsString();
        final ResourceLocation type = ResourceLocation.tryParse(typeText.contains(":") ? typeText : "qualia:" + typeText);
        if (type == null) return DataResult.error(() -> "\"shape\": \"" + typeText + "\" is not a valid ID");
        final Optional<ShapeType> shapeType = shapes.get(type);
        if (shapeType.isEmpty()) return DataResult.error(() -> "\"shape\": no shape type " + type);
        final DataResult<Shape> shapeResult;
        try {
            shapeResult = shapeType.get().parse(settings);
        } catch (final RuntimeException e) {
            return DataResult.error(() -> "\"shape\": the shape type " + type + " failed: " + e);
        }
        if (shapeResult.error().isPresent()) return shapeResult.<Quale>map(x -> null).mapError(m -> "\"shape\": " + m);
        final Shape shape = shapeResult.getOrThrow();

        // carriers
        final JsonElement carriersJson = json.get("carriers");
        if (carriersJson == null || !carriersJson.isJsonArray() || carriersJson.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"carriers\" is a list naming at least one of item, fluid, gas, entity");
        final EnumSet<Carrier> carriers = EnumSet.noneOf(Carrier.class);
        for (final JsonElement e : carriersJson.getAsJsonArray()) {
            final Optional<Carrier> c = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? Carrier.byId(e.getAsString()) : Optional.empty();
            if (c.isEmpty()) return DataResult.error(() -> "\"carriers\": " + e + " is not item, fluid, gas or entity");
            if (!carriers.add(c.get())) return DataResult.error(() -> "\"carriers\": " + e + " is named twice");
        }

        // reserved names: Heddle's and Qualia's rule types read these keys as their own settings (B-114, H2)
        for (final String name : shape.tests()) {
            if (Shape.reserved(name)) return DataResult.error(() -> "\"shape\": the shape type " + type + " offers a test named \"" + name + "\", a reserved setting name");
        }
        for (final String name : shape.writes()) {
            if (Shape.reserved(name)) return DataResult.error(() -> "\"shape\": the shape type " + type + " offers a write mode named \"" + name + "\", a reserved setting name");
        }

        // combine: a rule's name, or { "rule": ..., "min_share": ... }
        Optional<Combining> combine = Optional.empty();
        final JsonElement combineJson = json.get("combine");
        if (combineJson != null) {
            final String rule;
            int share = 0;
            if (combineJson.isJsonPrimitive() && combineJson.getAsJsonPrimitive().isString()) {
                rule = combineJson.getAsString();
            } else if (combineJson.isJsonObject()) {
                final JsonObject o = combineJson.getAsJsonObject();
                for (final String key : o.keySet()) {
                    if (!key.equals("rule") && !key.equals("min_share")) return DataResult.error(() -> "\"combine\": unknown key \"" + key + "\" (rule, min_share)");
                }
                final JsonElement r = o.get("rule");
                if (r == null || !r.isJsonPrimitive() || !r.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"combine\": \"rule\" is required, a rule's name");
                rule = r.getAsString();
                final JsonElement s = o.get("min_share");
                if (s != null) {
                    if (!s.isJsonPrimitive() || !s.getAsJsonPrimitive().isNumber() || s.getAsDouble() != Math.rint(s.getAsDouble())
                            || s.getAsDouble() < 1 || s.getAsDouble() > Combining.MAX_SHARE) {
                        return DataResult.error(() -> "\"combine\": \"min_share\" is a whole percent from 1 to " + Combining.MAX_SHARE + ", not " + s);
                    }
                    share = s.getAsInt();
                }
            } else {
                return DataResult.error(() -> "\"combine\" is a rule's name or an object with \"rule\" and \"min_share\"");
            }
            if (PICKS.contains(rule)) {
                return DataResult.error(() -> "\"combine\": \"" + rule + "\" picks one input at random, so it is a carry rule's aggregate only, never a quale's combine (a merge has no random source and runs again at every pour, so two identical pours could give different tanks)");
            }
            if (!shape.combines().contains(rule)) return DataResult.error(() -> "\"combine\": the shape " + type + " allows " + shape.combines().stream().sorted().toList() + ", not \"" + rule + "\"");
            if (share > 0 && !shape.allowsMinShare(rule)) return DataResult.error(() -> "\"combine\": the rule \"" + rule + "\" takes no \"min_share\" (it already weighs the amounts)");
            combine = Optional.of(new Combining(rule, share));
        }
        if (combine.isEmpty() && (carriers.contains(Carrier.FLUID) || carriers.contains(Carrier.GAS))) {
            return DataResult.error(() -> "\"combine\" is required for a quale on fluids or gas (two amounts with different values must become one)");
        }
        if (carriers.contains(Carrier.GAS) && !combine.get().rule().equals(Combines.WEIGHTED) && !combine.get().hasShare()) {
            return DataResult.error(() -> "\"combine\": a quale on gas combines by \"weighted\" or by a rule with a \"min_share\" (without one, any trace in a tank or a cell would count in full)");
        }

        // default
        int defaultValue = shape.min();
        final JsonElement defaultJson = json.get("default");
        if (defaultJson != null) {
            final DataResult<Integer> d = shape.parse(defaultJson);
            if (d.error().isPresent()) return d.<Quale>map(x -> null).mapError(m -> "\"default\": the shape cannot store it: " + m);
            defaultValue = d.getOrThrow();
        }

        // name
        Component name = Component.translatable("quale." + id.getNamespace() + "." + id.getPath().replace('/', '.'));
        final JsonElement nameJson = json.get("name");
        if (nameJson != null) {
            if (nameJson.isJsonPrimitive() && nameJson.getAsJsonPrimitive().isString()) {
                name = Component.translatable(nameJson.getAsString());
            } else if (nameJson.isJsonObject()) {
                final DataResult<Component> c = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, nameJson);
                if (c.error().isPresent()) return c.<Quale>map(x -> null).mapError(m -> "\"name\": " + m);
                name = c.getOrThrow();
            } else {
                return DataResult.error(() -> "\"name\" is a translation key or a text component");
            }
        }

        // colour: optional (the author's call, 2026-12-02); it colours the name only
        Optional<TextColor> colour = Optional.empty();
        final JsonElement colourJson = json.get("colour");
        if (colourJson != null) {
            if (!colourJson.isJsonPrimitive() || !colourJson.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"colour\" is \"#RRGGBB\" or a named colour");
            final DataResult<TextColor> c = TextColor.parseColor(colourJson.getAsString());
            if (c.error().isPresent()) return c.<Quale>map(x -> null).mapError(m -> "\"colour\": " + m);
            colour = Optional.of(c.getOrThrow());
        }

        // bands
        final List<BandRange> bands = new ArrayList<>();
        final JsonElement bandsJson = json.get("bands");
        if (bandsJson != null && !shape.ordered()) {
            return DataResult.error(() -> "\"bands\" need an ordered shape (a range of an unordered value means nothing); the shape " + type + " is unordered");
        }
        if (bandsJson != null) {
            if (!bandsJson.isJsonArray()) return DataResult.error(() -> "\"bands\" is a list of ranges");
            int i = 0;
            for (final JsonElement e : bandsJson.getAsJsonArray()) {
                final int at = i++;
                if (!e.isJsonObject()) return DataResult.error(() -> "\"bands\"[" + at + "] is an object with from, to and band");
                final JsonObject b = e.getAsJsonObject();
                for (final String key : b.keySet()) {
                    if (!BAND_KEYS.contains(key)) return DataResult.error(() -> "\"bands\"[" + at + "]: unknown key \"" + key + "\"");
                }
                final JsonElement bandJson = b.get("band");
                final Optional<Band> band = bandJson != null && bandJson.isJsonPrimitive() && bandJson.getAsJsonPrimitive().isString() ? Band.byId(bandJson.getAsString()) : Optional.empty();
                if (band.isEmpty()) return DataResult.error(() -> "\"bands\"[" + at + "]: \"band\" is bad, middle or good");
                int from = shape.min();
                int to = shape.max();
                if (b.has("from")) {
                    final DataResult<Integer> f = shape.parse(b.get("from"));
                    if (f.error().isPresent()) return f.<Quale>map(x -> null).mapError(m -> "\"bands\"[" + at + "].from: " + m);
                    from = f.getOrThrow();
                }
                if (b.has("to")) {
                    final DataResult<Integer> t = shape.parse(b.get("to"));
                    if (t.error().isPresent()) return t.<Quale>map(x -> null).mapError(m -> "\"bands\"[" + at + "].to: " + m);
                    to = t.getOrThrow();
                }
                if (from > to) return DataResult.error(() -> "\"bands\"[" + at + "]: \"from\" is above \"to\"");
                final BandRange range = new BandRange(from, to, band.get());
                for (int j = 0; j < bands.size(); j++) {
                    if (bands.get(j).overlaps(range)) {
                        final int other = j;
                        return DataResult.error(() -> "\"bands\"[" + other + "] and \"bands\"[" + at + "] overlap");
                    }
                }
                bands.add(range);
            }
        }

        // on_death (0.4.0): what a player's death does to the value; only on a quale that sits on entities
        DeathRule onDeath = DeathRule.CLEAR;
        final JsonElement deathJson = json.get("on_death");
        if (deathJson != null) {
            if (!carriers.contains(Carrier.ENTITY)) {
                return DataResult.error(() -> "\"on_death\" is for a quale on entities (what a player's death does to its value); this quale does not list \"entity\"");
            }
            final DataResult<DeathRule> d = deathRule(deathJson);
            if (d.error().isPresent()) return d.map(x -> null);
            onDeath = d.getOrThrow();
        }

        // description (0.8.0): optional text for a recipe viewer's info page; a translation key or a text component, as name
        Optional<Component> description = Optional.empty();
        final JsonElement descriptionJson = json.get("description");
        if (descriptionJson != null) {
            if (descriptionJson.isJsonPrimitive() && descriptionJson.getAsJsonPrimitive().isString()) {
                description = Optional.of(Component.translatable(descriptionJson.getAsString()));
            } else if (descriptionJson.isJsonObject()) {
                final DataResult<Component> c = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, descriptionJson);
                if (c.error().isPresent()) return c.<Quale>map(x -> null).mapError(m -> "\"description\": " + m);
                description = Optional.of(c.getOrThrow());
            } else {
                return DataResult.error(() -> "\"description\" is a translation key or a text component");
            }
        }

        return DataResult.success(new Quale(id, shape, defaultValue, carriers, combine, name, colour, bands, onDeath, description, json));
    }

    /** {@code "clear"}, {@code "keep"}, or {@code {"keep": true|false, "then": <outcome>}}; the outcome is read as a rule by the server's loader. */
    public static DataResult<DeathRule> deathRule(final JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            return switch (json.getAsString()) {
                case "clear" -> DataResult.success(DeathRule.CLEAR);
                case "keep" -> DataResult.success(DeathRule.KEEP);
                default -> DataResult.error(() -> "\"on_death\" is \"clear\", \"keep\", or {\"keep\": true or false, \"then\": <outcome>}, not " + json);
            };
        }
        if (!json.isJsonObject()) return DataResult.error(() -> "\"on_death\" is \"clear\", \"keep\", or {\"keep\": true or false, \"then\": <outcome>}");
        final JsonObject o = json.getAsJsonObject();
        for (final String key : o.keySet()) {
            if (!key.equals("keep") && !key.equals("then")) return DataResult.error(() -> "\"on_death\": unknown key \"" + key + "\" (keep, then)");
        }
        final JsonElement keep = o.get("keep");
        if (keep == null || !keep.isJsonPrimitive() || !keep.getAsJsonPrimitive().isBoolean()) return DataResult.error(() -> "\"on_death\": \"keep\" is required, true or false");
        final JsonElement then = o.get("then");
        if (then == null) return DataResult.error(() -> "\"on_death\": \"then\" is required in the object form (a Heddle outcome); write \"keep\" or \"clear\" for none");
        return DataResult.success(new DeathRule(keep.getAsBoolean(), Optional.of(then)));
    }
}
