package dev.acemagex.heddle.vanilla;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.Heddle;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The loot condition {@code heddle:rule} and the loot function {@code heddle:outcome} (suite/heddle/docs/rules-vanilla-bridge.md):
 * the only two things Heddle registers in a vanilla registry. Internal.
 */
public final class HeddleLoot {

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile TypeLookup lookup;

    private static final DeferredRegister<LootItemConditionType> CONDITIONS = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, Heddle.MOD_ID);
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS = DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, Heddle.MOD_ID);

    static final DeferredHolder<LootItemConditionType, LootItemConditionType> RULE =
            CONDITIONS.register("rule", () -> new LootItemConditionType(RuleCondition.CODEC));
    static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<OutcomeFunction>> OUTCOME =
            FUNCTIONS.register("outcome", () -> new LootItemFunctionType<>(OutcomeFunction.CODEC));

    private HeddleLoot() {
    }

    /** Called once by Heddle's constructor. */
    public static void init(final IEventBus modBus, final TypeLookup types) {
        lookup = types;
        CONDITIONS.register(modBus);
        FUNCTIONS.register(modBus);
    }

    // ---------- a rule inside a loot table ----------

    /**
     * A rule written inside a loot table: read at once when the loot file is read with registries (vanilla's own loot
     * loading does, through a {@code RegistryOps} over a {@code HolderLookup.Provider}), else read at its first use
     * against the running server's registries. A rule read late that does not read answers as a stand-in and logs once.
     */
    static final class LootRule<R> {
        private final JsonElement json;
        private final BiFunction<RuleReader, JsonElement, DataResult<R>> read;
        @Nullable private volatile R rule;
        private final AtomicBoolean failed = new AtomicBoolean();

        private LootRule(final JsonElement json, final BiFunction<RuleReader, JsonElement, DataResult<R>> read, @Nullable final R rule) {
            this.json = json;
            this.read = read;
            this.rule = rule;
        }

        /** The rule, or null when it is a stand-in (it did not read when read late, or no server runs yet). */
        @Nullable
        R get() {
            final R r = rule;
            if (r != null || failed.get()) return r;
            final RuleReader reader;
            try {
                reader = HeddleApi.rules();
            } catch (final IllegalStateException noServer) {
                return null;
            }
            final DataResult<R> result = read.apply(reader, json);
            if (result.error().isPresent()) {
                if (failed.compareAndSet(false, true)) {
                    LOG.error("Heddle: a rule in a loot table does not read and answers as a stand-in: {}: {}", result.error().get().message(), json);
                }
                return null;
            }
            final R made = result.result().orElseThrow();
            rule = made;
            return made;
        }

        JsonElement json() {
            return json;
        }

        static <R> Codec<LootRule<R>> codec(final BiFunction<RuleReader, JsonElement, DataResult<R>> read) {
            return new Codec<>() {
                @Override
                public <T> DataResult<Pair<LootRule<R>, T>> decode(final DynamicOps<T> ops, final T input) {
                    final JsonElement json = ops.convertTo(JsonOps.INSTANCE, input);
                    final HolderLookup.Provider registries = registriesOf(ops);
                    if (registries == null || lookup == null) return DataResult.success(Pair.of(new LootRule<>(json, read, null), ops.empty()));
                    return read.apply(new Reader(lookup, registries), json).map(r -> Pair.of(new LootRule<>(json, read, r), ops.empty()));
                }

                @Override
                public <T> DataResult<T> encode(final LootRule<R> input, final DynamicOps<T> ops, final T prefix) {
                    return DataResult.success(JsonOps.INSTANCE.convertTo(ops, input.json()));
                }
            };
        }
    }

    /** The registries behind a {@code RegistryOps} made from a {@code HolderLookup.Provider} (both fields public in NeoForge), or null. */
    @Nullable
    static HolderLookup.Provider registriesOf(final DynamicOps<?> ops) {
        if (ops instanceof RegistryOps<?> r && r.lookupProvider instanceof RegistryOps.HolderLookupAdapter a) return a.lookupProvider;
        return null;
    }

    // ---------- the loot condition ----------

    record RuleCondition(LootRule<Condition> rule) implements LootItemCondition {
        static final MapCodec<RuleCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                LootRule.codec(RuleReader::condition).fieldOf("rule").forGetter(RuleCondition::rule)
        ).apply(i, RuleCondition::new));
        private static final AtomicBoolean THREW = new AtomicBoolean();

        @Override
        public LootItemConditionType getType() {
            return RULE.get();
        }

        @Override
        public boolean test(final LootContext lc) {
            final Condition c = rule.get();
            if (c == null) return false;
            if (!LootBridge.enter()) {
                LootBridge.tooDeep(rule.json());
                return false;
            }
            try {
                return c.test(LootBridge.fromLoot(lc, null)).passed();
            } catch (final RuntimeException e) {
                if (THREW.compareAndSet(false, true)) LOG.error("Heddle: a heddle:rule loot condition failed and answers no (logged once): {}", rule.json(), e);
                return false;
            } finally {
                LootBridge.exit();
            }
        }
    }

    // ---------- the loot function ----------

    static final class OutcomeFunction extends LootItemConditionalFunction {
        static final MapCodec<OutcomeFunction> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).and(
                LootRule.codec(RuleReader::outcome).fieldOf("outcome").forGetter(f -> f.outcome)
        ).apply(i, OutcomeFunction::new));
        private static final AtomicBoolean THREW = new AtomicBoolean();

        private final LootRule<Outcome> outcome;

        OutcomeFunction(final List<LootItemCondition> conditions, final LootRule<Outcome> outcome) {
            super(conditions);
            this.outcome = outcome;
        }

        @Override
        public LootItemFunctionType<OutcomeFunction> getType() {
            return OUTCOME.get();
        }

        @Override
        protected ItemStack run(final ItemStack stack, final LootContext lc) {
            final Outcome o = outcome.get();
            if (o == null) return stack;
            try {
                final Outputs out = Outputs.ofItems(List.of(stack));
                o.apply(LootBridge.fromLoot(lc, stack), out);
                return out.items().get(0);
            } catch (final RuntimeException e) {
                if (THREW.compareAndSet(false, true)) LOG.error("Heddle: a heddle:outcome loot function failed and leaves the stack as it was (logged once): {}", outcome.json(), e);
                return stack;
            }
        }
    }
}
