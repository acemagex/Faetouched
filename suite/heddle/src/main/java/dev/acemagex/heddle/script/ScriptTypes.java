package dev.acemagex.heddle.script;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * One load of the scripts' types: what {@code HeddleEvents.registerTypes} collects, made into a {@link TypeSource}
 * named {@value #SOURCE} that replaces the previous load's whole. Each script function is wrapped as a type whose rule
 * calls it inside a guard: a throw or a wrong kind of answer gives the stand-in (no, 0, nothing) and one error line per
 * kind and type for this load.
 */
public final class ScriptTypes {

    private static final Logger LOG = LogUtils.getLogger();
    public static final String SOURCE = "kubejs";

    private final Predicate<String> reservedNamespace;
    private final Map<ResourceLocation, ConditionType> conditions = new LinkedHashMap<>();
    private final Map<ResourceLocation, QuantityType> quantities = new LinkedHashMap<>();
    private final Map<ResourceLocation, OutcomeType> outcomes = new LinkedHashMap<>();
    private final Set<String> faults = ConcurrentHashMap.newKeySet();

    /** @param reservedNamespace true for a namespace a script may not use ({@code minecraft}, a loaded mod's ID) */
    public ScriptTypes(final Predicate<String> reservedNamespace) {
        this.reservedNamespace = reservedNamespace;
    }

    public void condition(final Object id, final ScriptFunctions.Condition fn) {
        final ResourceLocation rl = accept(RuleKind.CONDITION, id, fn, conditions);
        if (rl != null) conditions.put(rl, (settings, reader) -> DataResult.success(new ScriptCondition(rl, settings, fn)));
    }

    public void quantity(final Object id, final ScriptFunctions.Quantity fn) {
        final ResourceLocation rl = accept(RuleKind.QUANTITY, id, fn, quantities);
        if (rl != null) quantities.put(rl, (settings, reader) -> DataResult.success(new ScriptQuantity(rl, settings, fn)));
    }

    public void outcome(final Object id, final ScriptFunctions.Outcome fn) {
        final ResourceLocation rl = accept(RuleKind.OUTCOME, id, fn, outcomes);
        if (rl != null) outcomes.put(rl, (settings, reader) -> DataResult.success(new ScriptOutcome(rl, settings, fn)));
    }

    /** The source this load makes. */
    public TypeSource source() {
        return new TypeSource(SOURCE, conditions, quantities, outcomes);
    }

    public int size() {
        return conditions.size() + quantities.size() + outcomes.size();
    }

    /** How many (kind, type) faults this load has logged: one line each. */
    int faultsLogged() {
        return faults.size();
    }

    @Nullable
    private ResourceLocation accept(final RuleKind kind, final Object id, final Object fn, final Map<ResourceLocation, ?> already) {
        final ResourceLocation rl = ScriptIds.parse("script " + kind.word + " type", id, reservedNamespace);
        if (rl == null) return null;
        if (fn == null) {
            LOG.error("Heddle: script {} type {} refused: no function was given", kind.word, rl);
            return null;
        }
        if (already.containsKey(rl)) {
            LOG.warn("Heddle: script {} type {} refused: the scripts register it twice; the first stays", kind.word, rl);
            return null;
        }
        return rl;
    }

    private void fault(final RuleKind kind, final ResourceLocation id, final String what) {
        if (faults.add(kind.word + " " + id)) {
            LOG.error("Heddle: script {} type {} {}; it answers {} (logged once per type until the scripts reload)", kind.word, id, what,
                    switch (kind) {
                        case CONDITION -> "no";
                        case QUANTITY -> "0";
                        case OUTCOME -> "by stopping where it was";
                    });
        }
    }

    static String describe(@Nullable final Object o) {
        if (o == null) return "null";
        final String text = String.valueOf(o);
        return o.getClass().getSimpleName() + " " + (text.length() > 60 ? text.substring(0, 60) + "..." : text);
    }

    private static Component failed(final ResourceLocation id) {
        return Component.translatableWithFallback("heddle.script.failed", "The script type %s failed (see the log)", id.toString());
    }

    private final class ScriptCondition implements Condition {
        private final ResourceLocation id;
        private final JsonObject source;
        private final Map<String, Object> settings;
        private final ScriptFunctions.Condition fn;

        ScriptCondition(final ResourceLocation id, final JsonObject source, final ScriptFunctions.Condition fn) {
            this.id = id;
            this.source = source;
            this.settings = PlainJson.settings(source, RuleReader::reserved);
            this.fn = fn;
        }

        @Override
        public Verdict test(final RuleContext ctx) {
            final Object r;
            try {
                r = fn.test(ctx, settings);
            } catch (final VirtualMachineError e) {
                throw e;
            } catch (final Throwable t) {
                fault(RuleKind.CONDITION, id, "threw " + t);
                return Verdict.no(failed(id));
            }
            if (r instanceof Boolean b) {
                return b ? Verdict.yes() : Verdict.no(Component.translatableWithFallback("heddle.script.no", "%s says no", id.toString()));
            }
            fault(RuleKind.CONDITION, id, "returned " + describe(r) + ", not a boolean: return true or false (in JavaScript `a && b` gives a or b, not a boolean; write `!!(a && b)`)");
            return Verdict.no(failed(id));
        }

        @Override
        public JsonElement source() {
            return source;
        }
    }

    private final class ScriptQuantity implements Quantity {
        private final ResourceLocation id;
        private final JsonObject source;
        private final Map<String, Object> settings;
        private final ScriptFunctions.Quantity fn;

        ScriptQuantity(final ResourceLocation id, final JsonObject source, final ScriptFunctions.Quantity fn) {
            this.id = id;
            this.source = source;
            this.settings = PlainJson.settings(source, RuleReader::reserved);
            this.fn = fn;
        }

        @Override
        public double value(final RuleContext ctx) {
            final Object r;
            try {
                r = fn.value(ctx, settings);
            } catch (final VirtualMachineError e) {
                throw e;
            } catch (final Throwable t) {
                fault(RuleKind.QUANTITY, id, "threw " + t);
                return 0.0;
            }
            if (r instanceof Number n && Double.isFinite(n.doubleValue())) return n.doubleValue();
            fault(RuleKind.QUANTITY, id, "returned " + describe(r) + ": return a finite number");
            return 0.0;
        }

        @Override
        public JsonElement source() {
            return source;
        }
    }

    private final class ScriptOutcome implements Outcome {
        private final ResourceLocation id;
        private final JsonObject source;
        private final Map<String, Object> settings;
        private final ScriptFunctions.Outcome fn;

        ScriptOutcome(final ResourceLocation id, final JsonObject source, final ScriptFunctions.Outcome fn) {
            this.id = id;
            this.source = source;
            this.settings = PlainJson.settings(source, RuleReader::reserved);
            this.fn = fn;
        }

        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            try {
                fn.apply(ctx, outputs, settings);
            } catch (final VirtualMachineError e) {
                throw e;
            } catch (final Throwable t) {
                fault(RuleKind.OUTCOME, id, "threw " + t + " (the outputs keep whatever it changed before)");
            }
        }

        @Override
        public JsonElement source() {
            return source;
        }
    }
}
