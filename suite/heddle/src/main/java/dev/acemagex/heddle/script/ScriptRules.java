package dev.acemagex.heddle.script;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The {@code Heddle} script binding (the KubeJS plugin adds it to server scripts): build a context with named subjects
 * and evaluate a rule read from data. Names nothing of KubeJS, so it is plain Java and tested as such.
 *
 * <p><b>When a rule may be read.</b> A pack maker reads rules at the top of a script file. On a dedicated server the
 * first load of the scripts runs before the server exists, and {@link HeddleApi#rules()} needs one; so with a server
 * running a reader reads at once (a bad rule throws there), and with none it hands back a rule that reads itself at its
 * first use, against the server then running. A deferred rule that does not read throws its path and message at its
 * first use and every use after: the script asked for that rule, so it never answers as a silent stand-in.
 */
public final class ScriptRules {

    private final Supplier<RuleReader> reader;
    private final BooleanSupplier ready;

    /** Acting on the world as a player (0.7.0): {@code Heddle.actions.breakBlock(...)} and the rest. */
    public final ScriptActions actions = new ScriptActions();

    /** The arbiter, read only (0.7.0): {@code Heddle.activities.list(player)}, {@code Heddle.activities.clock(player)}. */
    public final ScriptActivities activities = new ScriptActivities();

    /**
     * A player's {@code PlayerData} value by its ID, as plain script values (numbers, strings, booleans, arrays,
     * objects) through its saved form (0.7.0). Read only. Throws for an ID no PlayerData was registered under.
     */
    public Object playerData(final net.minecraft.world.entity.player.Player player, final net.minecraft.resources.ResourceLocation id) {
        final dev.acemagex.heddle.api.PlayerData<?> data = dev.acemagex.heddle.api.PlayerData.byId(id)
                .orElseThrow(() -> new IllegalArgumentException("Heddle.playerData: no PlayerData is registered as " + id));
        return PlainJson.plain(data.toJson(player));
    }

    /**
     * What this condition or quantity asks for, in plain words (0.36.0): {@code Heddle.says(rule)}, the text of
     * {@code rule.says()}.
     */
    public String says(final Object rule) {
        if (rule instanceof Condition c) return c.says().getString();
        if (rule instanceof Quantity q) return q.says().getString();
        throw new IllegalArgumentException("Heddle.says: a rule read by Heddle.condition or Heddle.quantity is needed, not " + rule);
    }

    /**
     * A condition for a Multiblocked2 recipe that asks this rule about the machine's block (0.36.0):
     * {@code recipe.addCondition(Heddle.recipeCondition({...}))}. A rule that does not read throws here when a server runs;
     * before that it is logged at its first use, and the recipe never runs. Throws without Multiblocked2.
     */
    public Object recipeCondition(final Object rule) {
        final JsonElement json = json(rule);
        if (ready.getAsBoolean()) read(json, RuleReader::condition);
        return RecipeConditions.make(json);
    }

    /** The binding scripts get: reads against the running server's registries. */
    public ScriptRules() {
        this(HeddleApi::rules, () -> ServerLifecycleHooks.getCurrentServer() != null);
    }

    /** For tests: a reader and a "can read now" test of their own. */
    ScriptRules(final Supplier<RuleReader> reader, final BooleanSupplier ready) {
        this.reader = reader;
        this.ready = ready;
    }

    /** True when a reader would read at once (a server is running); false while a script loads before it starts. */
    public boolean isReady() {
        return ready.getAsBoolean();
    }

    /** A context builder for this level: the Java builder ({@code .itemSubject(name, stack)}, {@code .seed(n)}, {@code .build()}). */
    public RuleContext.Builder context(final Level level) {
        return RuleContext.of(level);
    }

    /** An outputs builder ({@code .item(stack)}, {@code .item(name, stack)}, {@code .build()}). */
    public Outputs.Builder outputs() {
        return Outputs.builder();
    }

    public Condition condition(final Object rule) {
        final JsonElement json = json(rule);
        return ready.getAsBoolean() ? read(json, RuleReader::condition) : new LateCondition(json);
    }

    public Quantity quantity(final Object rule) {
        final JsonElement json = json(rule);
        return ready.getAsBoolean() ? read(json, RuleReader::quantity) : new LateQuantity(json);
    }

    public Outcome outcome(final Object rule) {
        final JsonElement json = json(rule);
        return ready.getAsBoolean() ? read(json, RuleReader::outcome) : new LateOutcome(json);
    }

    /** {@code true} or {@code false}. */
    public boolean test(final Condition rule, final RuleContext ctx) {
        return rule.test(ctx).passed();
    }

    /** The no's reason as text, or {@code null} for a yes. */
    @Nullable
    public String reason(final Condition rule, final RuleContext ctx) {
        final Verdict v = rule.test(ctx);
        return v.passed() ? null : v.reason().orElseThrow().getString();
    }

    public double value(final Quantity rule, final RuleContext ctx) {
        return rule.value(ctx);
    }

    /** Runs the outcome; returns the outputs it changed. */
    public Outputs apply(final Outcome rule, final RuleContext ctx, final Outputs outputs) {
        rule.apply(ctx, outputs);
        return outputs;
    }

    private <R> R read(final JsonElement json, final ReadFn<R> fn) {
        final DataResult<R> r = fn.read(reader.get(), json);
        if (r.error().isPresent()) throw new IllegalArgumentException("Heddle: the rule does not read: " + r.error().get().message() + " (" + json + ")");
        return r.result().orElseThrow();
    }

    private interface ReadFn<R> {
        DataResult<R> read(RuleReader reader, JsonElement json);
    }

    /** A rule read at its first use, for a script that read it before the server started. */
    private abstract class Late<R> {
        final JsonElement json;
        private volatile R rule;
        private volatile String error;

        Late(final JsonElement json) {
            this.json = json;
        }

        abstract DataResult<R> readWith(RuleReader reader);

        final R rule() {
            final R r = rule;
            if (r != null) return r;
            if (error != null) throw new IllegalArgumentException(error);
            synchronized (this) {
                if (rule != null) return rule;
                if (!ready.getAsBoolean()) {
                    throw new IllegalStateException("Heddle: this rule was read while the scripts loaded before the server started, and reads at its first use; no server is running yet");
                }
                final DataResult<R> made = readWith(reader.get());
                if (made.error().isPresent()) {
                    error = "Heddle: the rule does not read: " + made.error().get().message() + " (" + json + ")";
                    throw new IllegalArgumentException(error);
                }
                rule = made.result().orElseThrow();
                return rule;
            }
        }

        public final JsonElement source() {
            return json;
        }
    }

    private final class LateCondition extends Late<Condition> implements Condition {
        LateCondition(final JsonElement json) {
            super(json);
        }

        @Override
        DataResult<Condition> readWith(final RuleReader reader) {
            return reader.condition(json);
        }

        @Override
        public Verdict test(final RuleContext ctx) {
            return rule().test(ctx);
        }

        @Override
        public Component says() {
            return ready.getAsBoolean() ? rule().says() : Condition.super.says();
        }

        @Override
        public boolean answersOnClient() {
            // Late rules belong to server scripts read before the server starts (B-114, H8).
            return false;
        }
    }

    private final class LateQuantity extends Late<Quantity> implements Quantity {
        LateQuantity(final JsonElement json) {
            super(json);
        }

        @Override
        DataResult<Quantity> readWith(final RuleReader reader) {
            return reader.quantity(json);
        }

        @Override
        public double value(final RuleContext ctx) {
            return rule().value(ctx);
        }

        @Override
        public Component says() {
            return ready.getAsBoolean() ? rule().says() : Quantity.super.says();
        }

        @Override
        public Component saysValue(final double value) {
            return ready.getAsBoolean() ? rule().saysValue(value) : Quantity.super.saysValue(value);
        }

        @Override
        public boolean answersOnClient() {
            // Late rules belong to server scripts read before the server starts (B-114, H8).
            return false;
        }
    }

    private final class LateOutcome extends Late<Outcome> implements Outcome {
        LateOutcome(final JsonElement json) {
            super(json);
        }

        @Override
        DataResult<Outcome> readWith(final RuleReader reader) {
            return reader.outcome(json);
        }

        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            rule().apply(ctx, outputs);
        }

        @Override
        public boolean answersOnClient() {
            return false;
        }
    }

    // ---------- script values to JSON ----------

    /**
     * A script value as JSON: a JavaScript object arrives as a Java {@code Map}, an array as a {@code List} (or another
     * {@code Iterable}), a number as a {@code Number}, text as a {@code CharSequence}. A string at the top is JSON text.
     */
    static JsonElement json(final Object rule) {
        Objects.requireNonNull(rule, "Heddle: a rule is needed, not null");
        if (rule instanceof CharSequence text) {
            try {
                return JsonParser.parseString(text.toString());
            } catch (final RuntimeException e) {
                throw new IllegalArgumentException("Heddle: a rule given as text must be JSON: " + e.getMessage());
            }
        }
        return value(rule);
    }

    private static JsonElement value(@Nullable final Object v) {
        if (v == null) return JsonNull.INSTANCE;
        if (v instanceof JsonElement j) return j;
        if (v instanceof Boolean b) return new JsonPrimitive(b);
        if (v instanceof Number n) return number(n);
        if (v instanceof CharSequence s) return new JsonPrimitive(s.toString());
        if (v instanceof Map<?, ?> m) {
            final JsonObject o = new JsonObject();
            for (final Map.Entry<?, ?> e : m.entrySet()) o.add(String.valueOf(e.getKey()), value(e.getValue()));
            return o;
        }
        if (v instanceof Iterable<?> list) {
            final JsonArray a = new JsonArray();
            for (final Object x : list) a.add(value(x));
            return a;
        }
        if (v instanceof Object[] array) {
            final JsonArray a = new JsonArray();
            for (final Object x : array) a.add(value(x));
            return a;
        }
        throw new IllegalArgumentException("Heddle: a rule holds a value that is not JSON: " + v.getClass().getSimpleName() + " " + v);
    }

    /** Whole numbers as whole (a script's 70 arrives as 70.0, and some types read "70" but not "70.0"). */
    private static JsonPrimitive number(final Number n) {
        final double d = n.doubleValue();
        if (!Double.isFinite(d)) throw new IllegalArgumentException("Heddle: a rule holds a number that is not finite: " + n);
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return new JsonPrimitive(new BigDecimal((long) d));
        return new JsonPrimitive(BigDecimal.valueOf(d));
    }
}
