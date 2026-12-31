package dev.acemagex.heddle.vanilla;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleWords;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.WeatherCheck;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.NumberProviders;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's two rule types over vanilla's loot machinery (suite/heddle/docs/rules-vanilla-bridge.md): the condition {@code predicate}
 * (a vanilla loot condition, inline or a predicate file named by its ID) and the quantity {@code loot_number} (a vanilla
 * number provider). Internal.
 */
public final class PredicateRules {

    private static final Logger LOG = LogUtils.getLogger();
    static final String PREDICATE = "predicate";
    static final String PROVIDER = "provider";

    private PredicateRules() {
    }

    /** Registers both types into the lookup's Java source, under Heddle's namespace. */
    public static void register(final TypeLookup lookup) {
        lookup.registerJava(RuleKind.CONDITION, Builtins.id("predicate"), (ConditionType) PredicateRules::predicate);
        lookup.registerJava(RuleKind.QUANTITY, Builtins.id("loot_number"), (QuantityType) PredicateRules::lootNumber);
    }

    /** JSON ops over the reader's registries; plain JSON ops for a reader without them (a test reader). */
    private static DynamicOps<JsonElement> ops(final RuleReader r) {
        try {
            return RegistryOps.create(JsonOps.INSTANCE, r.registries());
        } catch (final IllegalStateException noRegistries) {
            return JsonOps.INSTANCE;
        }
    }

    // ---------- predicate ----------

    static DataResult<Condition> predicate(final JsonObject s, final RuleReader r) {
        final JsonElement p = s.get(PREDICATE);
        if (p == null) return DataResult.error(() -> PREDICATE + ": missing (a vanilla loot condition as an object, or a predicate's ID)");
        if (p instanceof JsonPrimitive prim && prim.isString()) {
            final ResourceLocation id = ResourceLocation.tryParse(prim.getAsString());
            if (id == null) return DataResult.error(() -> PREDICATE + ": \"" + prim.getAsString() + "\" is not a valid predicate ID");
            return DataResult.success(new Predicate(s, null, id));
        }
        if (!p.isJsonObject()) return DataResult.error(() -> PREDICATE + ": an object (a vanilla loot condition) or a predicate's ID, not " + p);
        return LootItemCondition.DIRECT_CODEC.parse(ops(r), p)
                .mapError(m -> PREDICATE + ": " + m)
                .map(c -> new Predicate(s, c, null));
    }

    private static Component reason(final String key, final String fallback, final Object... args) {
        return Component.translatableWithFallback(key, fallback, args);
    }

    /** What a predicate refers to, found once per predicate and load (the server's reloadable registries, which a reload replaces). */
    private record Refs(Object load, LootItemCondition condition, Set<LootContextParam<?>> params) {
    }

    static final class Predicate implements Condition {
        /** Predicate IDs warned about as missing, with the load (the server's reloadable registries) they were missing from: once per ID per load. */
        private static final Map<ResourceLocation, Object> WARNED_MISSING = new ConcurrentHashMap<>();

        private final JsonElement source;
        @Nullable private final LootItemCondition inline;
        @Nullable private final ResourceLocation id;
        private final AtomicBoolean failedLogged = new AtomicBoolean();
        private volatile Refs refs;

        Predicate(final JsonElement source, @Nullable final LootItemCondition inline, @Nullable final ResourceLocation id) {
            this.source = source;
            this.inline = inline;
            this.id = id;
        }

        /** A predicate file by the translation {@code <namespace>.predicate.<path>.says}, else its name; written inline: the weather in words, any other by its type's name. */
        @Override
        public Component says() {
            if (id != null) return reason(id.getNamespace() + ".predicate." + id.getPath().replace('/', '.') + ".says", RuleWords.plain(id.getPath()));
            if (inline instanceof WeatherCheck w) {
                final Component rain = w.isRaining().map(on -> on ? reason("heddle.weather.rain", "it is raining") : reason("heddle.weather.no_rain", "it is not raining")).orElse(null);
                final Component thunder = w.isThundering().map(on -> on ? reason("heddle.weather.thunder", "it is thundering") : reason("heddle.weather.no_thunder", "it is not thundering")).orElse(null);
                if (rain != null && thunder != null) return reason("heddle.condition.all.says", "%s and %s", rain, thunder);
                if (rain != null || thunder != null) return rain != null ? rain : thunder;
            }
            final ResourceLocation type = BuiltInRegistries.LOOT_CONDITION_TYPE.getKey(inline.getType());
            return reason("heddle.condition.predicate.says", "the game's test \"%s\" holds", type == null ? "?" : RuleWords.plain(type.getPath()));
        }

        @Override
        public Verdict test(final RuleContext ctx) {
            final LootContext lc = LootBridge.toLoot(ctx);
            if (lc == null) return Verdict.no(reason("heddle.condition.predicate.client", "Predicates are tested only on the server"));
            final HolderGetter.Provider resolver = lc.getResolver();
            // The loot context's resolver is a new object at every call (HolderLookup.Provider.asGetterLookup()); what only
            // a reload replaces is the server's reloadable registries holder, so the caches are keyed on that.
            final Object load = LootBridge.load(lc);
            final LootItemCondition c;
            if (inline != null) {
                c = inline;
            } else {
                c = resolver.get(Registries.PREDICATE, ResourceKey.create(Registries.PREDICATE, id)).map(Holder::value).orElse(null);
                if (c == null) {
                    if (WARNED_MISSING.put(id, load) != load) LOG.warn("Heddle: no predicate named {} (logged once per load): {}", id, source);
                    return Verdict.no(reason("heddle.condition.predicate.unknown", "No predicate named %s", id.toString()));
                }
            }
            if (!LootBridge.enter()) return LootBridge.tooDeep(source);
            final boolean held;
            try {
                final LootContext.VisitedEntry<LootItemCondition> entry = LootContext.createVisitedEntry(c);
                if (!lc.pushVisitedElement(entry)) {
                    held = false;
                } else {
                    try {
                        held = c.test(lc);
                    } finally {
                        lc.popVisitedElement(entry);
                    }
                }
            } catch (final RuntimeException e) {
                if (failedLogged.compareAndSet(false, true)) {
                    LOG.error("Heddle: the predicate rule {} failed and answers no (logged once for this rule): {}", source, e.toString(), e);
                }
                return Verdict.no(reason("heddle.condition.predicate.failed", "The predicate could not be tested"));
            } finally {
                LootBridge.exit();
            }
            if (held) return Verdict.yes();
            // Vanilla said no. Name what it refers to and was not supplied, if anything: a hint, not a proof.
            final StringJoiner missing = new StringJoiner(", ");
            final Set<LootContextParam<?>> supplied = LootBridge.supplied(lc);
            for (final LootContextParam<?> p : referenced(c, resolver, load)) if (!supplied.contains(p)) missing.add(LootBridge.name(p));
            if (missing.length() > 0) return Verdict.no(reason("heddle.condition.predicate.needs", "This needs %s, which is not here", missing.toString()));
            return Verdict.no(reason("heddle.condition.predicate", "The predicate does not hold"));
        }

        private Set<LootContextParam<?>> referenced(final LootItemCondition c, final HolderGetter.Provider resolver, final Object load) {
            final Refs known = refs;
            if (known != null && known.load() == load && known.condition() == c) return known.params();
            Set<LootContextParam<?>> params;
            try {
                params = Set.copyOf(LootBridge.referenced(c, resolver));
            } catch (final RuntimeException e) {
                params = Set.of();
            }
            refs = new Refs(load, c, params);
            return params;
        }

        @Override
        public JsonElement source() {
            return source;
        }
    }

    // ---------- loot_number ----------

    static DataResult<Quantity> lootNumber(final JsonObject s, final RuleReader r) {
        final JsonElement p = s.get(PROVIDER);
        if (p == null) return DataResult.error(() -> PROVIDER + ": missing (a vanilla number provider)");
        if (p.isJsonArray()) return DataResult.error(() -> PROVIDER + ": a number or an object (a vanilla number provider), not " + p);
        return NumberProviders.CODEC.parse(ops(r), p)
                .mapError(m -> PROVIDER + ": " + m)
                .map(n -> new LootNumber(s, n));
    }

    static final class LootNumber implements Quantity {
        private final JsonElement source;
        private final NumberProvider provider;
        private final AtomicBoolean failedLogged = new AtomicBoolean();

        LootNumber(final JsonElement source, final NumberProvider provider) {
            this.source = source;
            this.provider = provider;
        }

        @Override
        public Component says() {
            return reason("heddle.quantity.loot_number.says", "a number the game works out");
        }

        @Override
        public double value(final RuleContext ctx) {
            final LootContext lc = LootBridge.toLoot(ctx);
            if (lc == null) return 0.0;
            if (!LootBridge.enter()) {
                LootBridge.tooDeep(source);
                return 0.0;
            }
            try {
                return provider.getFloat(lc);
            } catch (final RuntimeException e) {
                if (failedLogged.compareAndSet(false, true)) {
                    LOG.error("Heddle: the loot_number rule {} failed and answers 0 (logged once for this rule): {}", source, e.toString(), e);
                }
                return 0.0;
            } finally {
                LootBridge.exit();
            }
        }

        @Override
        public JsonElement source() {
            return source;
        }
    }
}
