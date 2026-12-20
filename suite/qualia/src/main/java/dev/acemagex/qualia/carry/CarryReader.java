package dev.acemagex.qualia.carry;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.Subject;
import java.util.LinkedHashMap;
import java.util.Map;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads one carry file into a {@link CarryRule}, or refuses it with a message naming the file. The one function the
 * reload listener and {@code /qualia carry check} go through. Quale files load first, so a rule is checked against the
 * definitions of the same load.
 */
public final class CarryReader {

    /** The carry file's format. */
    public static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("qualia", "carry"), 1).build();
    /** Where carry files sit in a data pack: {@code data/<namespace>/qualia/carry/<path>.json}. */
    public static final String FOLDER = "qualia/carry";
    /** The aggregate that is {@code weighted} with every amount 1. */
    public static final String MEAN = "mean";
    /** The aggregates that take one input's value (0.4.0): by amount, and each input equally. */
    public static final String PICK = "pick";
    public static final String PICK_EACH = "pick_each";
    private static final Set<String> KEYS = Set.of(DataFormat.KEY, "target", "carry", "inputs");
    private static final Set<String> ENTRY_KEYS = Set.of("quale", "from", "aggregate", "through", "value", "to", "number");

    private final Function<ResourceLocation, Optional<Quale>> qualia;
    private final Predicate<Selector> known;
    private final Function<JsonElement, DataResult<Quantity>> quantities;

    /**
     * @param qualia the declared qualia of this load
     * @param known whether an ID selector names a registered item or fluid (tags and {@code *} are not asked)
     */
    public CarryReader(final Function<ResourceLocation, Optional<Quale>> qualia, final Predicate<Selector> known) {
        this(qualia, known, json -> DataResult.error(() -> "a \"number\" needs Heddle's rule reader, which this reader was not given"));
    }

    /** @param quantities reads a {@code number} entry's Heddle quantity (0.4.0) */
    public CarryReader(final Function<ResourceLocation, Optional<Quale>> qualia, final Predicate<Selector> known,
            final Function<JsonElement, DataResult<Quantity>> quantities) {
        this.qualia = qualia;
        this.known = known;
        this.quantities = quantities;
    }

    /** The file a carry rule's ID is read from, for messages: {@code mypack:qualia/carry/refine.json}. */
    public static ResourceLocation fileOf(final ResourceLocation rule) {
        return ResourceLocation.fromNamespaceAndPath(rule.getNamespace(), FOLDER + "/" + rule.getPath() + ".json");
    }

    /** Reads a carry rule; every refusal starts with the file's name. */
    public DataResult<CarryRule> read(final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        DataResult<CarryRule> r;
        try {
            r = readInner(id, file, element);
        } catch (final RuntimeException e) {
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> m.startsWith(file.toString()) ? m : file + ": " + m);
    }

    private DataResult<CarryRule> readInner(final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> "a carry file holds one JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = FORMAT.check(json, file);
        if (format.error().isPresent()) return format.map(v -> null);
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("qualia")) {
            return DataResult.error(() -> "a carry rule sits in a pack's or a mod's own namespace, not \"" + id.getNamespace() + "\"");
        }
        for (final String key : json.keySet()) {
            if (!KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (a carry file has " + String.join(", ", KEYS.stream().sorted().toList()) + ")");
        }
        final JsonElement targetJson = json.get("target");
        final ResourceLocation target = targetJson != null && targetJson.isJsonPrimitive() && targetJson.getAsJsonPrimitive().isString() && targetJson.getAsString().contains(":")
                ? ResourceLocation.tryParse(targetJson.getAsString()) : null;
        if (target == null) return DataResult.error(() -> "\"target\" is required: a recipe's or a process's ID (namespace:path)");
        final JsonElement carryJson = json.get("carry");
        if (carryJson == null || !carryJson.isJsonArray() || carryJson.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"carry\" is a list of one or more entries");

        // inputs (0.4.0): names for inputs, each a selector of an item or a fluid
        final Map<String, Selector> inputs = new LinkedHashMap<>();
        final JsonElement inputsJson = json.get("inputs");
        if (inputsJson != null) {
            if (!inputsJson.isJsonObject() || inputsJson.getAsJsonObject().isEmpty()) return DataResult.error(() -> "\"inputs\" is an object of names to selectors, with at least one name");
            for (final Map.Entry<String, JsonElement> n : inputsJson.getAsJsonObject().entrySet()) {
                final String name = n.getKey();
                if (!Subject.isValidName(name)) return DataResult.error(() -> "\"inputs\": \"" + name + "\" is not a name (1 to 64 of a-z, 0-9 and _)");
                final DataResult<Selector> s = Selector.read(n.getValue());
                if (s.error().isPresent()) return s.<CarryRule>map(x -> null).mapError(m -> "\"inputs\".\"" + name + "\": " + m);
                final Selector sel = s.getOrThrow();
                if (sel.match() == Selector.Match.SLOT) return DataResult.error(() -> "\"inputs\".\"" + name + "\": a slot selector names an output, not an input");
                if (sel.match() == Selector.Match.ID && !known.test(sel)) return DataResult.error(() -> "\"inputs\".\"" + name + "\": no " + sel.kind().id() + " " + sel.id() + " is registered");
                inputs.put(name, sel);
            }
        }

        final List<CarryRule.Entry> entries = new ArrayList<>();
        final Set<ResourceLocation> seen = new HashSet<>();
        int i = 0;
        for (final JsonElement e : carryJson.getAsJsonArray()) {
            final String at = "\"carry\"[" + i++ + "]";
            final DataResult<CarryRule.Entry> entry = entry(e);
            if (entry.error().isPresent()) return entry.<CarryRule>map(x -> null).mapError(m -> at + ": " + m);
            final Quale q = entry.getOrThrow().quale();
            if (!seen.add(q.id())) return DataResult.error(() -> at + ": " + q.id() + " is written by an earlier entry too (one entry per quale)");
            entries.add(entry.getOrThrow());
        }
        return DataResult.success(new CarryRule(id, target, inputs, entries));
    }

    private DataResult<CarryRule.Entry> entry(final JsonElement element) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        for (final String key : o.keySet()) {
            if (!ENTRY_KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (an entry has " + String.join(", ", ENTRY_KEYS.stream().sorted().toList()) + ")");
        }
        final JsonElement qualeJson = o.get("quale");
        final ResourceLocation qualeId = qualeJson != null && qualeJson.isJsonPrimitive() && qualeJson.getAsJsonPrimitive().isString() && qualeJson.getAsString().contains(":")
                ? ResourceLocation.tryParse(qualeJson.getAsString()) : null;
        if (qualeId == null) return DataResult.error(() -> "\"quale\" is required: a quale's ID");
        final Optional<Quale> found = qualia.apply(qualeId);
        if (found.isEmpty()) return DataResult.error(() -> "no quale " + qualeId + " is declared");
        final Quale quale = found.get();
        final Shape shape = quale.shape();

        final boolean hasFrom = o.has("from");
        final boolean hasValue = o.has("value");
        final boolean hasNumber = o.has("number");
        final int kinds = (hasFrom ? 1 : 0) + (hasValue ? 1 : 0) + (hasNumber ? 1 : 0);
        if (kinds != 1) {
            return DataResult.error(() -> "an entry has one of \"from\" (a value carried), \"value\" (a value set) and \"number\" (a value computed), not " + (kinds == 0 ? "none" : "several"));
        }
        if (hasValue && (o.has("aggregate") || o.has("through"))) return DataResult.error(() -> "\"aggregate\" and \"through\" go with \"from\", not with \"value\"");
        if (hasNumber && o.has("aggregate")) return DataResult.error(() -> "\"aggregate\" goes with \"from\", not with \"number\" (a formula reads its inputs by name)");

        final DataResult<List<Selector>> to = selectors(o.get("to"), "to", quale, true);
        if (to.error().isPresent()) return to.map(x -> null);

        if (hasValue) {
            final DataResult<Integer> v = shape.parse(o.get("value"));
            if (v.error().isPresent()) return v.<CarryRule.Entry>map(x -> null).mapError(m -> "\"value\": " + m);
            return DataResult.success(new CarryRule.Entry(quale, List.of(), Optional.empty(), false, Optional.empty(), OptionalInt.of(shape.land(v.getOrThrow())), to.getOrThrow()));
        }

        final Optional<Through> throughRead;
        if (o.has("through")) {
            if (shape.fromNumber(shape.read(shape.min())).isEmpty()) {
                return DataResult.error(() -> "\"through\": the shape " + shape.type() + " has no way back from a number, so a reading cannot be changed");
            }
            final DataResult<Through> t = Through.read(o.get("through"));
            if (t.error().isPresent()) return t.map(x -> null);
            throughRead = Optional.of(t.getOrThrow());
        } else {
            throughRead = Optional.empty();
        }

        if (hasNumber) {
            if (shape.fromNumber(shape.read(shape.min())).isEmpty()) {
                return DataResult.error(() -> "\"number\": the shape " + shape.type() + " of " + quale.id() + " has no way back from a number");
            }
            final DataResult<Quantity> n = quantities.apply(o.get("number"));
            if (n.error().isPresent()) return n.<CarryRule.Entry>map(x -> null).mapError(m -> "\"number\": " + m);
            return DataResult.success(new CarryRule.Entry(quale, List.of(), Optional.empty(), false, throughRead, OptionalInt.empty(), to.getOrThrow(),
                    CarryRule.Pick.NONE, Optional.of(n.getOrThrow())));
        }

        final DataResult<List<Selector>> from = selectors(o.get("from"), "from", quale, false);
        if (from.error().isPresent()) return from.map(x -> null);

        // aggregate: a combine the shape accepts (with an optional share), mean, or a pick; left out, the quale's own combine
        Optional<Combining> combining = quale.combine();
        boolean mean = false;
        CarryRule.Pick pick = CarryRule.Pick.NONE;
        final JsonElement agg = o.get("aggregate");
        if (agg != null) {
            final String rule;
            int share = 0;
            if (agg.isJsonPrimitive() && agg.getAsJsonPrimitive().isString()) {
                rule = agg.getAsString();
            } else if (agg.isJsonObject()) {
                final JsonObject a = agg.getAsJsonObject();
                for (final String key : a.keySet()) {
                    if (!key.equals("rule") && !key.equals("min_share")) return DataResult.error(() -> "\"aggregate\": unknown key \"" + key + "\" (rule, min_share)");
                }
                final JsonElement r = a.get("rule");
                if (r == null || !r.isJsonPrimitive() || !r.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"aggregate\": \"rule\" is required");
                rule = r.getAsString();
                final JsonElement s = a.get("min_share");
                if (s != null) {
                    if (!s.isJsonPrimitive() || !s.getAsJsonPrimitive().isNumber() || s.getAsDouble() != Math.rint(s.getAsDouble())
                            || s.getAsDouble() < 1 || s.getAsDouble() > Combining.MAX_SHARE) {
                        return DataResult.error(() -> "\"aggregate\": \"min_share\" is a whole percent from 1 to " + Combining.MAX_SHARE + ", not " + s);
                    }
                    share = s.getAsInt();
                }
            } else {
                return DataResult.error(() -> "\"aggregate\" is a rule's name, \"mean\", or {\"rule\": ..., \"min_share\": ...}");
            }
            if (rule.equals(PICK) || rule.equals(PICK_EACH)) {
                if (share > 0) return DataResult.error(() -> "\"aggregate\": \"" + rule + "\" takes no \"min_share\" (it takes one input's value whole)");
                pick = rule.equals(PICK) ? CarryRule.Pick.BY_AMOUNT : CarryRule.Pick.EACH;
                combining = Optional.empty();
            } else if (rule.equals(MEAN)) {
                if (share > 0) return DataResult.error(() -> "\"aggregate\": \"mean\" takes no \"min_share\" (it is weighted, with every amount 1)");
                if (!shape.combines().contains(Combines.WEIGHTED)) {
                    return DataResult.error(() -> "\"aggregate\": \"mean\" is \"weighted\" with every amount 1, which the shape " + shape.type() + " does not allow (it allows " + shape.combines().stream().sorted().toList() + ")");
                }
                combining = Optional.of(CarryRule.MEAN);
                mean = true;
            } else {
                if (!shape.combines().contains(rule)) return DataResult.error(() -> "\"aggregate\": the shape " + shape.type() + " allows " + shape.combines().stream().sorted().toList() + " (or mean, where weighted is allowed), not \"" + rule + "\"");
                final int s = share;
                if (s > 0 && !shape.allowsMinShare(rule)) return DataResult.error(() -> "\"aggregate\": the rule \"" + rule + "\" takes no \"min_share\"");
                combining = Optional.of(new Combining(rule, s));
            }
        }
        if (combining.isEmpty() && pick == CarryRule.Pick.NONE) {
            return DataResult.error(() -> quale.id() + " has no combine rule, so an entry that reads it must name an \"aggregate\" (one craft may hand over several units)");
        }
        return DataResult.success(new CarryRule.Entry(quale, from.getOrThrow(), combining, mean, throughRead, OptionalInt.empty(), to.getOrThrow(), pick, Optional.empty()));
    }

    private DataResult<List<Selector>> selectors(final JsonElement json, final String key, final Quale quale, final boolean slots) {
        if (json == null) return DataResult.error(() -> "\"" + key + "\" is required");
        if (!json.isJsonArray() || json.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"" + key + "\" is a list of one or more selectors");
        final List<Selector> out = new ArrayList<>();
        final JsonArray a = json.getAsJsonArray();
        for (int i = 0; i < a.size(); i++) {
            final int at = i;
            final DataResult<Selector> s = Selector.read(a.get(i));
            if (s.error().isPresent()) return s.<List<Selector>>map(x -> null).mapError(m -> "\"" + key + "\"[" + at + "]: " + m);
            final Selector sel = s.getOrThrow();
            if (sel.match() == Selector.Match.SLOT) {
                if (!slots) return DataResult.error(() -> "\"" + key + "\"[" + at + "]: a slot selector names an output, so it goes in \"to\"");
                out.add(sel);
                continue;
            }
            if (!quale.carries(sel.kind())) {
                return DataResult.error(() -> "\"" + key + "\"[" + at + "]: " + quale.id() + " does not sit on " + sel.kind().id() + "s, so " + sel + " can carry nothing");
            }
            if (sel.match() == Selector.Match.ID && !known.test(sel)) return DataResult.error(() -> "\"" + key + "\"[" + at + "]: no " + sel.kind().id() + " " + sel.id() + " is registered");
            out.add(sel);
        }
        return DataResult.success(out);
    }
}
