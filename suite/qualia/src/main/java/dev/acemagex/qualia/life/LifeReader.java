package dev.acemagex.qualia.life;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.carry.CarryReader;
import dev.acemagex.qualia.carry.CarryRule;
import dev.acemagex.qualia.carry.Through;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads one breeding or spawn file into a {@link LifeRule}, or refuses it with a message naming the file. Quale files
 * load first, so a rule is checked against the definitions of the same load. Needs no game: the registry and Heddle's
 * reader are handed in, so the plain Java tests run it.
 */
public final class LifeReader {

    /** The breeding file's format. */
    public static final DataFormat BREEDING_FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("qualia", "breeding"), 1).build();
    /** The spawn file's format. */
    public static final DataFormat SPAWN_FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("qualia", "spawn"), 1).build();
    /** The subjects a breeding rule names. */
    public static final String PARENT_A = "parent_a";
    public static final String PARENT_B = "parent_b";
    public static final String OFFSPRING = "offspring";
    public static final String PLAYER = "player";
    /** The subject a spawn rule names besides the player. */
    public static final String ENTITY = "entity";
    /** Vanilla's spawn types as data writes them (MobSpawnType, lower case). */
    public static final Set<String> SPAWN_TYPES = Set.of("natural", "chunk_generation", "spawner", "structure", "breeding", "mob_summoned", "jockey", "event",
            "conversion", "reinforcement", "triggered", "bucket", "spawn_egg", "command", "dispenser", "patrol", "trial_spawner");
    /** Spawn types refused: world generation, whose level is not a Level and may be off the server thread. */
    public static final Set<String> NOT_COVERED = Set.of("chunk_generation", "structure");
    public static final int DEFAULT_PLAYER_WITHIN = 128;
    public static final int MAX_PLAYER_WITHIN = 256;

    private static final Set<String> BREEDING_KEYS = Set.of(DataFormat.KEY, "entities", "inherit", "carry", "outcome");
    private static final Set<String> SPAWN_KEYS = Set.of(DataFormat.KEY, "entities", "spawn_types", "player_within", "outcome");
    private static final Set<String> ENTRY_KEYS = Set.of("quale", "from", "aggregate", "through", "value", "number", "to");
    private static final Set<String> PARENTS = Set.of(PARENT_A, PARENT_B);
    private static final Set<String> WRITTEN = Set.of(PARENT_A, PARENT_B, OFFSPRING);
    /** Rule-type namespaces whose types are known not to read a player unless "player" is named. */
    private static final Set<String> PLAIN = Set.of("heddle", "qualia", "minecraft");

    private final Function<ResourceLocation, Optional<Quale>> qualia;
    private final Predicate<ResourceLocation> entityTypes;
    private final Function<JsonElement, DataResult<Outcome>> outcomes;
    private final Function<JsonElement, DataResult<Quantity>> quantities;

    /**
     * @param qualia the declared qualia of this load
     * @param entityTypes whether an entity type ID is registered
     * @param outcomes Heddle's reader for outcomes
     * @param quantities Heddle's reader for quantities
     */
    public LifeReader(final Function<ResourceLocation, Optional<Quale>> qualia, final Predicate<ResourceLocation> entityTypes,
            final Function<JsonElement, DataResult<Outcome>> outcomes, final Function<JsonElement, DataResult<Quantity>> quantities) {
        this.qualia = qualia;
        this.entityTypes = entityTypes;
        this.outcomes = outcomes;
        this.quantities = quantities;
    }

    /** The file a rule's ID is read from, for messages. */
    public static ResourceLocation fileOf(final LifeRule.Kind kind, final ResourceLocation rule) {
        return ResourceLocation.fromNamespaceAndPath(rule.getNamespace(), kind.folder() + "/" + rule.getPath() + ".json");
    }

    /** Reads a rule; every refusal starts with the file's name. */
    public DataResult<LifeRule> read(final LifeRule.Kind kind, final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        DataResult<LifeRule> r;
        try {
            r = readInner(kind, id, file, element);
        } catch (final RuntimeException e) {
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> m.startsWith(file.toString()) ? m : file + ": " + m);
    }

    private DataResult<LifeRule> readInner(final LifeRule.Kind kind, final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        final String what = kind == LifeRule.Kind.BREEDING ? "a breeding file" : "a spawn file";
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> what + " holds one JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = (kind == LifeRule.Kind.BREEDING ? BREEDING_FORMAT : SPAWN_FORMAT).check(json, file);
        if (format.error().isPresent()) return format.map(v -> null);
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("qualia")) {
            return DataResult.error(() -> "a rule sits in a pack's or a mod's own namespace, not \"" + id.getNamespace() + "\"");
        }
        final Set<String> keys = kind == LifeRule.Kind.BREEDING ? BREEDING_KEYS : SPAWN_KEYS;
        for (final String key : json.keySet()) {
            if (!keys.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (" + what + " has " + String.join(", ", keys.stream().sorted().toList()) + ")");
        }

        // entities: IDs and #tags
        final JsonElement entitiesJson = json.get("entities");
        if (entitiesJson == null || !entitiesJson.isJsonArray() || entitiesJson.getAsJsonArray().isEmpty()) {
            return DataResult.error(() -> "\"entities\" is a list of one or more entity type IDs or #tags");
        }
        final Set<ResourceLocation> types = new LinkedHashSet<>();
        final Set<ResourceLocation> tags = new LinkedHashSet<>();
        int i = 0;
        for (final JsonElement e : entitiesJson.getAsJsonArray()) {
            final int at = i++;
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"entities\"[" + at + "] is an ID or a #tag, not " + e);
            final String text = e.getAsString();
            final boolean tag = text.startsWith("#");
            final String idText = tag ? text.substring(1) : text;
            final ResourceLocation rl = idText.contains(":") ? ResourceLocation.tryParse(idText) : null;
            if (rl == null) return DataResult.error(() -> "\"entities\"[" + at + "]: \"" + text + "\" is not an ID (namespace:path) or a #tag");
            if (tag) {
                tags.add(rl);
            } else {
                if (!entityTypes.test(rl)) return DataResult.error(() -> "\"entities\"[" + at + "]: no entity type " + rl + " is registered");
                types.add(rl);
            }
        }

        // the outcome
        Optional<Outcome> outcome = Optional.empty();
        boolean readsPlayer = false;
        final JsonElement outcomeJson = json.get("outcome");
        if (outcomeJson != null) {
            final DataResult<Outcome> o = outcomes.apply(outcomeJson);
            if (o.error().isPresent()) return o.<LifeRule>map(x -> null).mapError(m -> "\"outcome\": " + m);
            outcome = Optional.of(o.getOrThrow());
            readsPlayer = mayReadPlayer(outcomeJson);
        }

        if (kind == LifeRule.Kind.SPAWN) {
            if (outcome.isEmpty()) return DataResult.error(() -> "\"outcome\" is required: the Heddle outcome run at spawn");
            final Set<String> spawnTypes = new LinkedHashSet<>();
            final JsonElement st = json.get("spawn_types");
            if (st != null) {
                if (!st.isJsonArray() || st.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"spawn_types\" is a list of one or more spawn types");
                for (final JsonElement e : st.getAsJsonArray()) {
                    final String t = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
                    if (t == null || !SPAWN_TYPES.contains(t)) return DataResult.error(() -> "\"spawn_types\": " + e + " is not a spawn type (" + String.join(", ", SPAWN_TYPES.stream().sorted().toList()) + ")");
                    if (NOT_COVERED.contains(t)) {
                        return DataResult.error(() -> "\"spawn_types\": \"" + t + "\" is world generation, which spawn rules do not cover (the event's level is not a world a rule can run in, and may be off the server thread)");
                    }
                    spawnTypes.add(t);
                }
            }
            int within = DEFAULT_PLAYER_WITHIN;
            final JsonElement pw = json.get("player_within");
            if (pw != null) {
                if (!pw.isJsonPrimitive() || !pw.getAsJsonPrimitive().isNumber() || pw.getAsDouble() != Math.rint(pw.getAsDouble())
                        || pw.getAsDouble() < 1 || pw.getAsDouble() > MAX_PLAYER_WITHIN) {
                    return DataResult.error(() -> "\"player_within\" is a whole number of blocks from 1 to " + MAX_PLAYER_WITHIN + ", not " + pw);
                }
                within = pw.getAsInt();
            }
            return DataResult.success(new LifeRule(id, kind, types, tags, spawnTypes, within, List.of(), outcome, readsPlayer));
        }

        // breeding: inherit, then carry
        final List<LifeRule.Entry> entries = new ArrayList<>();
        final Set<ResourceLocation> seen = new HashSet<>();
        final JsonElement inheritJson = json.get("inherit");
        if (inheritJson != null) {
            if (!inheritJson.isJsonArray() || inheritJson.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"inherit\" is a list of one or more quale IDs");
            int k = 0;
            for (final JsonElement e : inheritJson.getAsJsonArray()) {
                final String at = "\"inherit\"[" + k++ + "]";
                final DataResult<Quale> q = quale(e);
                if (q.error().isPresent()) return q.<LifeRule>map(x -> null).mapError(m -> at + ": " + m);
                if (!seen.add(q.getOrThrow().id())) return DataResult.error(() -> at + ": " + q.getOrThrow().id() + " is written twice");
                entries.add(new LifeRule.Entry(q.getOrThrow(), List.of(PARENT_A, PARENT_B), Optional.empty(), CarryRule.Pick.EACH, Optional.empty(),
                        OptionalInt.empty(), Optional.empty(), List.of(OFFSPRING)));
            }
        }
        final JsonElement carryJson = json.get("carry");
        if (carryJson != null) {
            if (!carryJson.isJsonArray() || carryJson.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"carry\" is a list of one or more entries");
            int k = 0;
            for (final JsonElement e : carryJson.getAsJsonArray()) {
                final String at = "\"carry\"[" + k++ + "]";
                final DataResult<LifeRule.Entry> entry = entry(e);
                if (entry.error().isPresent()) return entry.<LifeRule>map(x -> null).mapError(m -> at + ": " + m);
                if (!seen.add(entry.getOrThrow().quale().id())) return DataResult.error(() -> at + ": " + entry.getOrThrow().quale().id() + " is written twice (by inherit or an earlier entry)");
                entries.add(entry.getOrThrow());
            }
        }
        if (entries.isEmpty() && outcome.isEmpty()) return DataResult.error(() -> "a breeding file has at least one of \"inherit\", \"carry\" and \"outcome\"");
        return DataResult.success(new LifeRule(id, kind, types, tags, Set.of(), 0, entries, outcome, readsPlayer));
    }

    /** A quale ID that is declared and sits on entities. */
    private DataResult<Quale> quale(final JsonElement e) {
        final ResourceLocation id = e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && e.getAsString().contains(":") ? ResourceLocation.tryParse(e.getAsString()) : null;
        if (id == null) return DataResult.error(() -> "a quale's ID (namespace:path), not " + e);
        final Optional<Quale> q = qualia.apply(id);
        if (q.isEmpty()) return DataResult.error(() -> "no quale " + id + " is declared");
        if (!q.get().carries(Carrier.ENTITY)) return DataResult.error(() -> id + " does not sit on entities (its carriers do not list \"entity\")");
        return DataResult.success(q.get());
    }

    private DataResult<LifeRule.Entry> entry(final JsonElement element) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        for (final String key : o.keySet()) {
            if (!ENTRY_KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (an entry has " + String.join(", ", ENTRY_KEYS.stream().sorted().toList()) + ")");
        }
        final DataResult<Quale> q = quale(o.get("quale"));
        if (q.error().isPresent()) return q.<LifeRule.Entry>map(x -> null).mapError(m -> "\"quale\": " + m);
        final Quale quale = q.getOrThrow();
        final Shape shape = quale.shape();
        final boolean hasFrom = o.has("from");
        final boolean hasValue = o.has("value");
        final boolean hasNumber = o.has("number");
        final int kinds = (hasFrom ? 1 : 0) + (hasValue ? 1 : 0) + (hasNumber ? 1 : 0);
        if (kinds != 1) return DataResult.error(() -> "an entry has one of \"from\", \"value\" and \"number\", not " + (kinds == 0 ? "none" : "several"));
        if (!hasFrom && o.has("aggregate")) return DataResult.error(() -> "\"aggregate\" goes with \"from\"");
        if (hasValue && o.has("through")) return DataResult.error(() -> "\"through\" does not go with \"value\"");

        final List<String> to = new ArrayList<>();
        final JsonElement toJson = o.get("to");
        if (toJson == null) {
            to.add(OFFSPRING);
        } else {
            final DataResult<List<String>> t = names(toJson, "to", WRITTEN);
            if (t.error().isPresent()) return t.map(x -> null);
            to.addAll(t.getOrThrow());
        }

        if (hasValue) {
            final DataResult<Integer> v = shape.parse(o.get("value"));
            if (v.error().isPresent()) return v.<LifeRule.Entry>map(x -> null).mapError(m -> "\"value\": " + m);
            return DataResult.success(new LifeRule.Entry(quale, List.of(), Optional.empty(), CarryRule.Pick.NONE, Optional.empty(),
                    OptionalInt.of(shape.land(v.getOrThrow())), Optional.empty(), to));
        }

        Optional<Through> through = Optional.empty();
        if (o.has("through")) {
            if (shape.fromNumber(shape.read(shape.min())).isEmpty()) return DataResult.error(() -> "\"through\": the shape " + shape.type() + " has no way back from a number");
            final DataResult<Through> t = Through.read(o.get("through"));
            if (t.error().isPresent()) return t.map(x -> null);
            through = Optional.of(t.getOrThrow());
        }

        if (hasNumber) {
            if (shape.fromNumber(shape.read(shape.min())).isEmpty()) return DataResult.error(() -> "\"number\": the shape " + shape.type() + " of " + quale.id() + " has no way back from a number");
            final DataResult<Quantity> n = quantities.apply(o.get("number"));
            if (n.error().isPresent()) return n.<LifeRule.Entry>map(x -> null).mapError(m -> "\"number\": " + m);
            return DataResult.success(new LifeRule.Entry(quale, List.of(), Optional.empty(), CarryRule.Pick.NONE, through, OptionalInt.empty(), Optional.of(n.getOrThrow()), to));
        }

        final DataResult<List<String>> from = names(o.get("from"), "from", PARENTS);
        if (from.error().isPresent()) return from.map(x -> null);

        // aggregate: every entity counts as amount 1, so weighted is mean and pick is pick_each
        Optional<Combining> combining = quale.combine();
        CarryRule.Pick pick = CarryRule.Pick.NONE;
        final JsonElement agg = o.get("aggregate");
        if (agg != null) {
            String rule;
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
                    if (!s.isJsonPrimitive() || !s.getAsJsonPrimitive().isNumber() || s.getAsDouble() != Math.rint(s.getAsDouble()) || s.getAsDouble() < 1 || s.getAsDouble() > Combining.MAX_SHARE) {
                        return DataResult.error(() -> "\"aggregate\": \"min_share\" is a whole percent from 1 to " + Combining.MAX_SHARE + ", not " + s);
                    }
                    share = s.getAsInt();
                }
            } else {
                return DataResult.error(() -> "\"aggregate\" is a rule's name, \"mean\", \"pick\", \"pick_each\", or {\"rule\": ..., \"min_share\": ...}");
            }
            final String name = rule;
            final int s = share;
            if (name.equals(CarryReader.PICK) || name.equals(CarryReader.PICK_EACH)) {
                if (s > 0) return DataResult.error(() -> "\"aggregate\": \"" + name + "\" takes no \"min_share\"");
                pick = CarryRule.Pick.EACH;
                combining = Optional.empty();
            } else {
                final String effective = name.equals(CarryReader.MEAN) ? Combines.WEIGHTED : name;
                if (!shape.combines().contains(effective)) return DataResult.error(() -> "\"aggregate\": the shape " + shape.type() + " allows " + shape.combines().stream().sorted().toList() + ", mean (where weighted is), pick and pick_each, not \"" + name + "\"");
                if (s > 0 && (name.equals(CarryReader.MEAN) || !shape.allowsMinShare(effective))) return DataResult.error(() -> "\"aggregate\": the rule \"" + name + "\" takes no \"min_share\"");
                combining = Optional.of(new Combining(effective, s));
            }
        }
        if (combining.isEmpty() && pick == CarryRule.Pick.NONE) {
            return DataResult.error(() -> quale.id() + " has no combine rule, so an entry that reads it from the parents must name an \"aggregate\"");
        }
        return DataResult.success(new LifeRule.Entry(quale, from.getOrThrow(), combining, pick, through, OptionalInt.empty(), Optional.empty(), to));
    }

    private static DataResult<List<String>> names(final JsonElement json, final String key, final Set<String> allowed) {
        if (json == null || !json.isJsonArray() || json.getAsJsonArray().isEmpty()) {
            return DataResult.error(() -> "\"" + key + "\" is a list of one or more of " + allowed.stream().sorted().toList());
        }
        final List<String> out = new ArrayList<>();
        final JsonArray a = json.getAsJsonArray();
        for (int i = 0; i < a.size(); i++) {
            final JsonElement e = a.get(i);
            final int at = i;
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString() || !allowed.contains(e.getAsString())) {
                return DataResult.error(() -> "\"" + key + "\"[" + at + "]: a breeding entry names subjects, one of " + allowed.stream().sorted().toList() + ", not " + e);
            }
            if (!out.contains(e.getAsString())) out.add(e.getAsString());
        }
        return DataResult.success(out);
    }

    /**
     * Whether an outcome as written may read a player: it names {@code "player"} anywhere, or uses a rule type outside
     * Heddle's, Qualia's and vanilla's namespaces (a script's type may read the context's actor).
     */
    public static boolean mayReadPlayer(final JsonElement json) {
        if (json == null) return false;
        if (json.isJsonPrimitive()) return json.getAsJsonPrimitive().isString() && json.getAsString().equals(PLAYER);
        if (json.isJsonArray()) {
            for (final JsonElement e : json.getAsJsonArray()) if (mayReadPlayer(e)) return true;
            return false;
        }
        if (json.isJsonObject()) {
            for (final var e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().equals("type") && e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isString()) {
                    final String t = e.getValue().getAsString().toLowerCase(Locale.ROOT);
                    final String ns = t.contains(":") ? t.substring(0, t.indexOf(':')) : "heddle";
                    if (!PLAIN.contains(ns)) return true;
                }
                if (mayReadPlayer(e.getValue())) return true;
            }
        }
        return false;
    }
}
