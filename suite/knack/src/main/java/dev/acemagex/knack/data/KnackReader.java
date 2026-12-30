package dev.acemagex.knack.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Spelling;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.CostSpec;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackSound;
import dev.acemagex.knack.api.SettingsRead;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads one knack file into a {@link KnackDefinition}, or refuses it with a message naming the knack. The one function
 * the loader and the client's copy of the synced definitions both go through (suite/knack/docs/knack-files.md).
 */
public final class KnackReader {

    public static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("knack", "knack"), 1).build();
    /** Where knack files sit in a data pack: {@code data/<namespace>/knack/knack/<path>.json}. */
    public static final String FOLDER = "knack/knack";
    static final List<String> KEYS = List.of("format", "behaviour", "name", "settings", "cost", "sounds", "cues", "on_activate");
    private static final Set<String> SOUND_KEYS = Set.of("sound", "volume", "pitch");
    private static final Set<String> COST_KEYS = Set.of("when", "amount");
    /** The rule types that name a knack, and mean this file's own when they name none. */
    static final Set<String> OWN_KNACK_TYPES = Set.of("knack:charge", "knack:running");

    private KnackReader() {
    }

    /** Reads a knack; every refusal starts with {@code knack <id>:}. */
    public static DataResult<KnackDefinition<?>> read(final ResourceLocation id, final JsonElement element, final ReadEnv env) {
        DataResult<KnackDefinition<?>> r;
        try {
            r = readInner(id, element, env);
        } catch (final RuntimeException e) {
            // a behaviour that throws refuses its file, never the whole load
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> "knack " + id + ": " + m);
    }

    /** Refused for the minecraft and knack namespaces, empty otherwise (choice A8). */
    static Optional<String> namespaceRefusal(final ResourceLocation id) {
        if (id.getNamespace().equals("minecraft")) return Optional.of("the minecraft namespace is the game's: use your pack's own");
        if (id.getNamespace().equals("knack")) return Optional.of("the knack namespace is Knack's: use your pack's own");
        return Optional.empty();
    }

    private static DataResult<KnackDefinition<?>> readInner(final ResourceLocation id, final JsonElement element, final ReadEnv env) {
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> "a knack file holds one JSON object");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), KEYS);
        if (settled.error().isPresent()) return DataResult.error(() -> settled.error().get().message());
        final JsonObject json = settled.getOrThrow();
        final DataResult<Integer> format = FORMAT.check(json, id);
        if (format.error().isPresent()) return DataResult.error(() -> withoutFile(format.error().get().message(), id));
        final Optional<String> ns = namespaceRefusal(id);
        if (ns.isPresent()) return DataResult.error(ns::get);
        for (final String key : json.keySet()) {
            if (!KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\": a knack file holds " + String.join(", ", KEYS));
        }
        final JsonElement b = json.get("behaviour");
        final String registered = env.behaviourIds().stream().map(ResourceLocation::toString).sorted().collect(Collectors.joining(", "));
        if (b == null) return DataResult.error(() -> "no \"behaviour\": name one of the registered behaviours (" + registered + ")");
        final ResourceLocation behaviourId = b.isJsonPrimitive() && b.getAsJsonPrimitive().isString() ? ResourceLocation.tryParse(b.getAsString()) : null;
        if (behaviourId == null) return DataResult.error(() -> "\"behaviour\" is a behaviour's ID, not " + b);
        final Optional<KnackBehaviour<?>> behaviour = env.behaviours().apply(behaviourId);
        if (behaviour.isEmpty()) return DataResult.error(() -> "behaviour " + behaviourId + " is not registered (registered: " + registered + ")");
        return build(id, json, behaviourId, behaviour.get(), env);
    }

    private static <S> DataResult<KnackDefinition<?>> build(final ResourceLocation id, final JsonObject json, final ResourceLocation behaviourId,
            final KnackBehaviour<S> behaviour, final ReadEnv env) {
        final BehaviourSpec spec = env.specs().apply(behaviourId).orElseGet(behaviour::spec);

        // settings
        final JsonElement settingsJson = json.get("settings");
        if (settingsJson != null && !settingsJson.isJsonObject()) return DataResult.error(() -> "settings: an object, not " + settingsJson);
        final JsonObject settingsObject = settingsJson == null ? new JsonObject() : settingsJson.getAsJsonObject().deepCopy();
        final DataResult<S> settings = behaviour.settings(new SettingsRead(id, settingsObject, env.rules(), env.side()));
        if (settings == null) return DataResult.error(() -> "settings: " + behaviourId + " answered nothing");
        if (settings.error().isPresent()) return DataResult.error(() -> "settings: " + settings.error().get().message());

        // name
        final DataResult<Component> name = name(id, json.get("name"), env);
        if (name.error().isPresent()) return DataResult.error(() -> name.error().get().message());

        // cost
        final DataResult<List<CostSpec>> costs = costs(id, json.get("cost"), behaviourId, spec, env);
        if (costs.error().isPresent()) return DataResult.error(() -> costs.error().get().message());

        // sounds
        final DataResult<Map<String, KnackSound>> sounds = sounds(json.get("sounds"), behaviourId, spec, env);
        if (sounds.error().isPresent()) return DataResult.error(() -> sounds.error().get().message());

        // cues
        final DataResult<Map<String, Integer>> cues = cues(json.get("cues"), behaviourId, spec);
        if (cues.error().isPresent()) return DataResult.error(() -> cues.error().get().message());

        // on_activate: server only (a client is sent none)
        Optional<Outcome> onActivate = Optional.empty();
        final JsonElement act = json.get("on_activate");
        if (act != null) {
            if (spec.activation() == ActivationKind.NONE) return DataResult.error(() -> "on_activate: " + behaviourId + " is never activated");
            if (!env.client()) {
                final DataResult<Outcome> o = env.rules().outcome(withOwnKnack(act, id));
                if (o.error().isPresent()) return DataResult.error(() -> "on_activate: " + o.error().get().message());
                onActivate = Optional.of(o.getOrThrow());
            }
        }
        return DataResult.success(new KnackDefinition<>(id, behaviourId, behaviour, settings.getOrThrow(), name.getOrThrow(), costs.getOrThrow(),
                sounds.getOrThrow(), cues.getOrThrow(), onActivate, json));
    }

    /** Heddle's DataFormat starts its message with the file; the reader names the knack itself, so it is dropped. */
    static String withoutFile(final String message, final ResourceLocation id) {
        final String head = id + ": ";
        return message.startsWith(head) ? message.substring(head.length()) : message;
    }

    /** The default translation key: {@code knack.<namespace>.<path>}, each {@code /} turned into {@code .}. */
    public static String defaultKey(final ResourceLocation id) {
        return "knack." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    private static DataResult<Component> name(final ResourceLocation id, final JsonElement n, final ReadEnv env) {
        if (n == null) return DataResult.success(Component.translatable(defaultKey(id)));
        if (n.isJsonPrimitive() && n.getAsJsonPrimitive().isString()) {
            if (n.getAsString().isEmpty()) return DataResult.error(() -> "name: an empty translation key (leave \"name\" out for knack.<namespace>.<path>)");
            return DataResult.success(Component.translatable(n.getAsString()));
        }
        if (n.isJsonObject()) {
            return ComponentSerialization.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, env.rules().registries()), n)
                    .mapError(m -> "name: " + m);
        }
        return DataResult.error(() -> "name: a translation key or a text component, not " + n);
    }

    private static DataResult<List<CostSpec>> costs(final ResourceLocation id, final JsonElement c, final ResourceLocation behaviourId,
            final BehaviourSpec spec, final ReadEnv env) {
        if (c == null) return DataResult.success(List.of());
        final List<JsonElement> entries = new ArrayList<>();
        if (c.isJsonObject()) entries.add(c);
        else if (c.isJsonArray() && c.getAsJsonArray().isEmpty()) return DataResult.error(() -> "cost: an empty list (leave \"cost\" out for no cost)");
        else if (c.isJsonArray()) c.getAsJsonArray().forEach(entries::add);
        else return DataResult.error(() -> "cost: an object { \"when\", \"amount\" } or a list of them, not " + c);
        final EnumSet<CostWhen> seen = EnumSet.noneOf(CostWhen.class);
        final List<CostSpec> out = new ArrayList<>();
        for (final JsonElement e : entries) {
            if (!e.isJsonObject()) return DataResult.error(() -> "cost: each cost is an object { \"when\", \"amount\" }, not " + e);
            final JsonObject o = e.getAsJsonObject();
            for (final String key : o.keySet()) {
                if (!COST_KEYS.contains(key)) return DataResult.error(() -> "cost: unknown key \"" + key + "\": a cost holds when, amount");
            }
            final JsonElement w = o.get("when");
            final Optional<CostWhen> when = w != null && w.isJsonPrimitive() && w.getAsJsonPrimitive().isString() ? CostWhen.byId(w.getAsString()) : Optional.empty();
            if (when.isEmpty()) return DataResult.error(() -> "cost: \"when\" is activation or block, not " + w);
            if (!spec.costs().contains(when.get())) {
                return DataResult.error(() -> "cost: " + behaviourId + " is " + costedWords(spec.costs()) + ", not " + words(when.get()));
            }
            if (!seen.add(when.get())) return DataResult.error(() -> "cost: two costs " + words(when.get()) + ": a knack has at most one cost for each \"when\"");
            final JsonElement amount = o.get("amount");
            final Quantity q;
            if (env.client()) {
                q = ZeroQuantity.INSTANCE; // sent without its amount: the server alone evaluates a cost
            } else {
                if (amount == null) return DataResult.error(() -> "cost: no \"amount\" (a number or a Heddle quantity)");
                final DataResult<Quantity> read = env.rules().quantity(withOwnKnack(amount, id));
                if (read.error().isPresent()) return DataResult.error(() -> "cost.amount: " + read.error().get().message());
                q = read.getOrThrow();
            }
            out.add(new CostSpec(when.get(), q));
        }
        return DataResult.success(out);
    }

    private static String words(final CostWhen w) {
        return switch (w) {
            case ACTIVATION -> "on activation";
            case BLOCK -> "per block";
        };
    }

    private static String costedWords(final Set<CostWhen> costs) {
        if (costs.isEmpty()) return "never costed";
        final List<String> parts = new ArrayList<>();
        for (final CostWhen w : CostWhen.values()) if (costs.contains(w)) parts.add(words(w));
        return "costed " + String.join(" and ", parts) + (costs.size() == 1 ? " only" : "");
    }

    /**
     * A copy of a rule's JSON in which every {@code knack:charge} and {@code knack:running} object that names no knack
     * names this file's: the key survives Heddle's re-resolves, since a bound rule keeps the JSON it was handed.
     */
    public static JsonElement withOwnKnack(final JsonElement json, final ResourceLocation knack) {
        if (json.isJsonArray()) {
            final com.google.gson.JsonArray a = new com.google.gson.JsonArray();
            json.getAsJsonArray().forEach(e -> a.add(withOwnKnack(e, knack)));
            return a;
        }
        if (!json.isJsonObject()) return json.deepCopy();
        final JsonObject o = new JsonObject();
        for (final Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) o.add(e.getKey(), withOwnKnack(e.getValue(), knack));
        final JsonElement type = o.get("type");
        if (type != null && type.isJsonPrimitive() && OWN_KNACK_TYPES.contains(type.getAsString()) && !o.has("knack")) {
            o.addProperty("knack", knack.toString());
        }
        return o;
    }

    private static DataResult<Map<String, KnackSound>> sounds(final JsonElement s, final ResourceLocation behaviourId, final BehaviourSpec spec,
            final ReadEnv env) {
        final Map<String, KnackSound> out = new LinkedHashMap<>();
        if (s == null) return DataResult.success(out);
        if (!s.isJsonObject()) return DataResult.error(() -> "sounds: an object of named sounds, not " + s);
        for (final Map.Entry<String, JsonElement> e : s.getAsJsonObject().entrySet()) {
            final String key = e.getKey();
            if (!spec.sounds().contains(key)) {
                return DataResult.error(() -> "sounds: \"" + key + "\" is not a sound of " + behaviourId + " (it names " + named(spec.sounds()) + ")");
            }
            final JsonElement v = e.getValue();
            final JsonElement idJson;
            float volume = 1;
            float pitch = 1;
            if (v.isJsonObject()) {
                final JsonObject o = v.getAsJsonObject();
                for (final String k : o.keySet()) {
                    if (!SOUND_KEYS.contains(k)) return DataResult.error(() -> "sounds." + key + ": unknown key \"" + k + "\": a sound holds sound, volume, pitch");
                }
                idJson = o.get("sound");
                final DataResult<Float> vol = number(o.get("volume"), 1, 0, 4, "sounds." + key + ".volume");
                if (vol.error().isPresent()) return DataResult.error(() -> vol.error().get().message());
                final DataResult<Float> pit = number(o.get("pitch"), 1, 0.5f, 2, "sounds." + key + ".pitch");
                if (pit.error().isPresent()) return DataResult.error(() -> pit.error().get().message());
                volume = vol.getOrThrow();
                pitch = pit.getOrThrow();
            } else {
                idJson = v;
            }
            final ResourceLocation sound = idJson != null && idJson.isJsonPrimitive() && idJson.getAsJsonPrimitive().isString() ? ResourceLocation.tryParse(idJson.getAsString()) : null;
            if (sound == null) return DataResult.error(() -> "sounds." + key + ": a sound event ID or { \"sound\": <id>, \"volume\", \"pitch\" }, not " + v);
            if (!env.soundExists().test(sound)) return DataResult.error(() -> "sounds." + key + ": no sound event " + sound);
            out.put(key, new KnackSound(sound, volume, pitch));
        }
        return DataResult.success(out);
    }

    private static DataResult<Float> number(final JsonElement e, final float dflt, final float min, final float max, final String where) {
        if (e == null) return DataResult.success(dflt);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return DataResult.error(() -> where + ": a number from " + min + " to " + max + ", not " + e);
        final float f = e.getAsFloat();
        if (!(f >= min && f <= max)) return DataResult.error(() -> where + ": from " + min + " to " + max + ", not " + f);
        return DataResult.success(f);
    }

    private static DataResult<Map<String, Integer>> cues(final JsonElement c, final ResourceLocation behaviourId, final BehaviourSpec spec) {
        final Map<String, Integer> out = new LinkedHashMap<>();
        if (c == null) return DataResult.success(out);
        if (!c.isJsonObject()) return DataResult.error(() -> "cues: an object of named colours, not " + c);
        for (final Map.Entry<String, JsonElement> e : c.getAsJsonObject().entrySet()) {
            final String key = e.getKey();
            if (!spec.cues().contains(key)) {
                return DataResult.error(() -> "cues: \"" + key + "\" is not a cue of " + behaviourId + " (it names " + named(spec.cues()) + ")");
            }
            final Optional<Integer> colour = e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isString() ? colour(e.getValue().getAsString()) : Optional.empty();
            if (colour.isEmpty()) return DataResult.error(() -> "cues." + key + ": " + e.getValue() + " is not #RRGGBB or #AARRGGBB");
            out.put(key, colour.get());
        }
        return DataResult.success(out);
    }

    /** {@code #RRGGBB} (opaque) or {@code #AARRGGBB} as ARGB. */
    public static Optional<Integer> colour(final String text) {
        if (!text.matches("#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})")) return Optional.empty();
        final long v = Long.parseLong(text.substring(1), 16);
        return Optional.of(text.length() == 7 ? (int) (0xFF000000L | v) : (int) v);
    }

    private static String named(final Set<String> keys) {
        return keys.isEmpty() ? "none" : keys.stream().sorted().collect(Collectors.joining(", "));
    }

    /** The cost a client reads: the server alone evaluates a cost, so a client's amount is a constant 0. */
    static final class ZeroQuantity implements Quantity {
        static final ZeroQuantity INSTANCE = new ZeroQuantity();

        @Override
        public double value(final RuleContext ctx) {
            return 0;
        }

        @Override
        public JsonElement source() {
            return new JsonPrimitive(0);
        }

        @Override
        public boolean answersOnClient() {
            return true;
        }

        @Override
        public String toString() {
            return "0 (a client's copy of a cost)";
        }
    }
}
