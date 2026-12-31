package dev.acemagex.heddle.rule;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Subject;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import org.jetbrains.annotations.Nullable;

/**
 * Heddle's {@link RuleReader}: reads {@code { "type": ... }} into bound rules, a bare number into a constant and
 * a bare array into a sequence. Holds the lookup and the registries settings are read against.
 */
public final class Reader implements RuleReader {

    /** The namespace a type with none belongs to. */
    public static final String DEFAULT_NAMESPACE = "heddle";
    /** Heddle's own setting on any condition: the reason given when it says no. Read by Heddle, never handed to a type. */
    public static final String REASON = "reason";
    /** Heddle's own setting on a condition or a quantity (0.36.0): the words it says itself with, a translation key or a text component. Never handed to a type. */
    public static final String SAYS = RuleReader.RESERVED_PREFIX + "says";
    /** Heddle's own setting on any rule: the named subject the rule (and every rule inside it) is focused on. Never handed to a type. */
    public static final String SUBJECT = "subject";

    private final TypeLookup lookup;
    @Nullable private final HolderLookup.Provider registries;
    private final Codec<Condition> conditionCodec;
    private final Codec<Quantity> quantityCodec;
    private final Codec<Outcome> outcomeCodec;

    /** The conditions and the quantity of Heddle's own that read the game's data packs. */
    static final ResourceLocation PREDICATE = ResourceLocation.fromNamespaceAndPath(DEFAULT_NAMESPACE, "predicate");
    private static final ResourceLocation LOOT_NUMBER = ResourceLocation.fromNamespaceAndPath(DEFAULT_NAMESPACE, "loot_number");

    /** Whether rules are read only to be put into words ({@link #forWords}). */
    private final boolean wordsOnly;

    /** {@code registries} may be null only in tests that read no settings naming registry entries. */
    public Reader(final TypeLookup lookup, @Nullable final HolderLookup.Provider registries) {
        this(lookup, registries, false);
    }

    private Reader(final TypeLookup lookup, @Nullable final HolderLookup.Provider registries, final boolean wordsOnly) {
        this.wordsOnly = wordsOnly;
        this.lookup = lookup;
        this.registries = registries;
        this.conditionCodec = ExtraCodecs.JSON.flatXmap(this::condition, r -> DataResult.success(r.source()));
        this.quantityCodec = ExtraCodecs.JSON.flatXmap(this::quantity, r -> DataResult.success(r.source()));
        this.outcomeCodec = ExtraCodecs.JSON.flatXmap(this::outcome, r -> DataResult.success(r.source()));
    }

    TypeLookup lookup() {
        return lookup;
    }

    /**
     * This reader for words alone (0.36.0). A client holds less than its server (no structures, no predicate files), so it
     * cannot read every rule that is sound there: a predicate, a loot number or another mod's type that is refused is then
     * named by its type instead. Heddle's other types read the same on both sides, so what they refuse is still refused.
     * Never test a rule read by it.
     */
    Reader forWords() {
        return new Reader(lookup, registries, true);
    }

    private DataResult<Void> first(final Bound<?> rule) {
        final boolean name = wordsOnly && (!DEFAULT_NAMESPACE.equals(rule.id.getNamespace()) || rule.id.equals(PREDICATE) || rule.id.equals(LOOT_NUMBER));
        return name ? rule.firstOrName() : rule.first();
    }

    /** A per-parse reader that records whether every rule read through it answers on a client (B-114, H8) and reads the stack alone (0.21.0). */
    Recording recording() {
        return new Recording();
    }

    /**
     * Per-parse wrapper handed to a type's {@code parse}: delegates every read to the enclosing {@link Reader} and
     * tracks whether every rule read through it (directly or through its codecs) answers on a client, and whether each reads
     * the stack alone. One instance per parse, so concurrent parses on worker threads never share state.
     */
    final class Recording implements RuleReader {
        private final AtomicBoolean allClient = new AtomicBoolean(true);
        private final AtomicBoolean allStack = new AtomicBoolean(true);

        boolean allAnswerOnClient() {
            return allClient.get();
        }

        boolean allReadStackAlone() {
            return allStack.get();
        }

        private void note(final boolean client, final boolean stack) {
            if (!client) allClient.set(false);
            if (!stack) allStack.set(false);
        }

        @Override
        public DataResult<Condition> condition(final JsonElement json) {
            final DataResult<Condition> r = Reader.this.condition(json);
            r.result().ifPresent(c -> note(c.answersOnClient(), c.readsStackAlone()));
            return r;
        }

        @Override
        public DataResult<Quantity> quantity(final JsonElement json) {
            final DataResult<Quantity> r = Reader.this.quantity(json);
            r.result().ifPresent(q -> note(q.answersOnClient(), q.readsStackAlone()));
            return r;
        }

        @Override
        public DataResult<Outcome> outcome(final JsonElement json) {
            final DataResult<Outcome> r = Reader.this.outcome(json);
            r.result().ifPresent(o -> note(o.answersOnClient(), false));
            return r;
        }

        @Override
        public HolderLookup.Provider registries() {
            return Reader.this.registries();
        }

        @Override
        public Codec<Condition> conditionCodec() {
            return ExtraCodecs.JSON.flatXmap(this::condition, r -> DataResult.success(r.source()));
        }

        @Override
        public Codec<Quantity> quantityCodec() {
            return ExtraCodecs.JSON.flatXmap(this::quantity, r -> DataResult.success(r.source()));
        }

        @Override
        public Codec<Outcome> outcomeCodec() {
            return ExtraCodecs.JSON.flatXmap(this::outcome, r -> DataResult.success(r.source()));
        }
    }

    @Override
    public HolderLookup.Provider registries() {
        if (registries == null) throw new IllegalStateException("this reader has no registries (a test reader)");
        return registries;
    }

    /** JSON ops bound to the registries when there are any. */
    public DynamicOps<JsonElement> ops() {
        return registries == null ? JsonOps.INSTANCE : RegistryOps.create(JsonOps.INSTANCE, registries);
    }

    @Override
    public DataResult<Condition> condition(final JsonElement json) {
        final DataResult<Typed> t = typed(json, "a condition");
        if (t.error().isPresent()) return DataResult.error(() -> t.error().get().message());
        final Typed typed = t.result().orElseThrow();
        Component reason = null;
        // read from the rule as written: the settings the type is handed no longer hold it (B-114, H2)
        final JsonElement r = typed.reason;
        if (r != null) {
            final DataResult<Component> parsed = reason(r);
            if (parsed.error().isPresent()) return DataResult.error(() -> REASON + ": " + parsed.error().get().message());
            reason = parsed.result().orElseThrow();
        }
        final DataResult<Optional<Component>> words = words(json);
        if (words.error().isPresent()) return DataResult.error(() -> words.error().get().message());
        final BoundRules.BoundCondition c = new BoundRules.BoundCondition(this, typed.id, typed.settings, json, reason, words.getOrThrow().orElse(null));
        final Component missingReason = reason;
        return first(c).map(v -> typed.subject == null ? c : new BoundRules.FocusedCondition(c, typed.subject, missingReason));
    }

    @Override
    public DataResult<Quantity> quantity(final JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            final double d = json.getAsDouble();
            if (!Double.isFinite(d)) return DataResult.error(() -> "a number must be finite, not " + json);
            return DataResult.success(new BoundRules.Constant(d, json));
        }
        final DataResult<Typed> t = typed(json, "a " + RuleKind.QUANTITY.word + " (an object with a \"type\", or a number)");
        if (t.error().isPresent()) return DataResult.error(() -> t.error().get().message());
        final Typed typed = t.result().orElseThrow();
        final DataResult<Optional<Component>> words = words(json);
        if (words.error().isPresent()) return DataResult.error(() -> words.error().get().message());
        final BoundRules.BoundQuantity q = new BoundRules.BoundQuantity(this, typed.id, typed.settings, json, words.getOrThrow().orElse(null));
        return first(q).map(v -> typed.subject == null ? q : new BoundRules.FocusedQuantity(q, typed.subject));
    }

    @Override
    public DataResult<Outcome> outcome(final JsonElement json) {
        if (json != null && json.isJsonArray()) {
            final JsonObject settings = new JsonObject();
            settings.addProperty("type", DEFAULT_NAMESPACE + ":sequence");
            settings.add("outcomes", json.getAsJsonArray());
            final BoundRules.BoundOutcome o = new BoundRules.BoundOutcome(this, ResourceLocation.fromNamespaceAndPath(DEFAULT_NAMESPACE, "sequence"), settings, json);
            return o.first().map(v -> o);
        }
        final DataResult<Typed> t = typed(json, "an outcome (an object with a \"type\", or a list of outcomes)");
        if (t.error().isPresent()) return DataResult.error(() -> t.error().get().message());
        final Typed typed = t.result().orElseThrow();
        final BoundRules.BoundOutcome o = new BoundRules.BoundOutcome(this, typed.id, typed.settings, json);
        return o.first().map(v -> typed.subject == null ? o : new BoundRules.FocusedOutcome(o, typed.subject));
    }

    @Override
    public Codec<Condition> conditionCodec() {
        return conditionCodec;
    }

    @Override
    public Codec<Quantity> quantityCodec() {
        return quantityCodec;
    }

    @Override
    public Codec<Outcome> outcomeCodec() {
        return outcomeCodec;
    }

    /** The rule's own words ({@value #SAYS}), if it was given any. */
    private DataResult<Optional<Component>> words(final JsonElement rule) {
        final JsonElement w = rule.getAsJsonObject().get(SAYS);
        return w == null ? DataResult.success(Optional.empty()) : at(SAYS, reason(w)).map(Optional::of);
    }

    /** A translation key (shown as it is when no translation exists) or a text component written as JSON. */
    public DataResult<Component> reason(final JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) return DataResult.success(Component.translatable(json.getAsString()));
        return ComponentSerialization.CODEC.parse(ops(), json);
    }

    /**
     * A rule's type, the settings its type is handed (a copy without Heddle's own keys but {@code type}: B-114, H2), the
     * subject it is focused on, if any, and its {@value #REASON} as written, if any.
     */
    private record Typed(ResourceLocation id, JsonObject settings, @Nullable String subject, @Nullable JsonElement reason) {
    }

    private static DataResult<Typed> typed(@Nullable final JsonElement json, final String what) {
        if (json == null || !json.isJsonObject()) return DataResult.error(() -> "expected " + what + ", not " + json);
        final JsonObject o = json.getAsJsonObject();
        final JsonElement type = o.get("type");
        if (type == null || !type.isJsonPrimitive() || !type.getAsJsonPrimitive().isString()) return DataResult.error(() -> "no \"type\" (a string naming the rule's type)");
        final DataResult<ResourceLocation> id = typeId(type.getAsString());
        if (id.error().isPresent()) return id.map(i -> null);
        final JsonElement s = o.get(SUBJECT);
        if (s != null && (!s.isJsonPrimitive() || !s.getAsJsonPrimitive().isString() || !Subject.isValidName(s.getAsString()))) {
            return DataResult.error(() -> SUBJECT + ": a subject's name, 1 to 64 characters of a-z, 0-9 and _, not " + s);
        }
        final String subject = s == null ? null : s.getAsString();
        final JsonElement reason = o.get(REASON);
        // The type never sees Heddle's keys: a type may read unknown keys as its own (Qualia's quale_is reads one as its test).
        final JsonObject settings = settingsOf(o);
        return id.map(i -> new Typed(i, settings, subject, reason));
    }

    /**
     * Since 0.6.0 (B-114, H2): what a type is handed, a copy of the rule's settings without the keys Heddle owns
     * ({@link RuleReader#reserved}) except {@code type}. The rule as written is never changed.
     */
    static JsonObject settingsOf(final JsonObject rule) {
        final JsonObject settings = new JsonObject();
        for (final Map.Entry<String, JsonElement> e : rule.entrySet()) {
            final String key = e.getKey();
            if (key.equals("type") || !RuleReader.reserved(key)) settings.add(key, e.getValue().deepCopy());
        }
        return settings;
    }

    /** A type ID; with no namespace it is Heddle's own. */
    public static DataResult<ResourceLocation> typeId(final String text) {
        final ResourceLocation id = text.indexOf(':') >= 0 ? ResourceLocation.tryParse(text) : ResourceLocation.tryBuild(DEFAULT_NAMESPACE, text);
        return id == null ? DataResult.error(() -> "\"" + text + "\" is not a valid type ID") : DataResult.success(id);
    }

    // ---------- helpers for types reading their settings ----------

    /** A required list setting. */
    public static DataResult<JsonArray> array(final JsonObject settings, final String key) {
        final JsonElement e = settings.get(key);
        if (e == null) return DataResult.error(() -> key + ": missing (a list)");
        if (!e.isJsonArray()) return DataResult.error(() -> key + ": expected a list, not " + e);
        return DataResult.success(e.getAsJsonArray());
    }

    /** A required setting of any kind. */
    public static DataResult<JsonElement> required(final JsonObject settings, final String key) {
        final JsonElement e = settings.get(key);
        return e == null ? DataResult.error(() -> key + ": missing") : DataResult.success(e);
    }

    /** A required string setting. */
    public static DataResult<String> string(final JsonObject settings, final String key) {
        final JsonElement e = settings.get(key);
        if (e == null) return DataResult.error(() -> key + ": missing (a string)");
        if (!(e instanceof JsonPrimitive p) || !p.isString()) return DataResult.error(() -> key + ": expected a string, not " + e);
        return DataResult.success(p.getAsString());
    }

    /** Prefixes an error message with where it was found. */
    public static <T> DataResult<T> at(final String where, final DataResult<T> r) {
        return r.mapError(m -> where + ": " + m);
    }
}
