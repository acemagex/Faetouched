package dev.acemagex.heddle.rule;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import dev.acemagex.heddle.api.RuleWords;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Heddle's own rule types, all in {@code heddle:}: the joining types the contract names ({@code all}, {@code any},
 * {@code not}; {@code constant}, {@code sum}, {@code product}, {@code clamp}, {@code curve}; {@code sequence}),
 * plus {@code compare} (a number to a condition) and {@code score} (the context's score as a number).
 */
public final class Builtins {

    private Builtins() {
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(Reader.DEFAULT_NAMESPACE, path);
    }

    /** A condition type whose own work can answer on a client; nested rules' answers are still folded in by Heddle (B-114, H8). */
    static ConditionType clientCondition(final ConditionType parse) {
        return new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject settings, final RuleReader reader) {
                return parse.parse(settings, reader);
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }
        };
    }

    /** A quantity type whose own work can answer on a client; nested rules' answers are still folded in by Heddle (B-114, H8). */
    static QuantityType clientQuantity(final QuantityType parse) {
        return new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
                return parse.parse(settings, reader);
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }
        };
    }

    /** {@link #clientCondition}, of a type whose own work reads at most the item stack (0.21.0); nested rules are folded in the same way. */
    static ConditionType stackCondition(final ConditionType parse) {
        return new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject settings, final RuleReader reader) {
                return parse.parse(settings, reader);
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }

            @Override
            public boolean readsStackAlone(final JsonObject settings) {
                return true;
            }
        };
    }

    /** {@link #clientQuantity}, of a type whose own work reads at most the item stack (0.21.0); nested rules are folded in the same way. */
    static QuantityType stackQuantity(final QuantityType parse) {
        return new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
                return parse.parse(settings, reader);
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }

            @Override
            public boolean readsStackAlone(final JsonObject settings) {
                return true;
            }
        };
    }

    /** Registers every built-in type into the lookup's Java source. */
    public static void register(final TypeLookup lookup) {
        lookup.registerJava(RuleKind.CONDITION, id("all"), stackCondition(Builtins::all));
        lookup.registerJava(RuleKind.CONDITION, id("any"), stackCondition(Builtins::any));
        lookup.registerJava(RuleKind.CONDITION, id("not"), stackCondition(Builtins::not));
        lookup.registerJava(RuleKind.CONDITION, id("compare"), stackCondition(Builtins::compare));
        lookup.registerJava(RuleKind.QUANTITY, id("constant"), stackQuantity(Builtins::constant));
        lookup.registerJava(RuleKind.QUANTITY, id("sum"), stackQuantity(Builtins::sum));
        lookup.registerJava(RuleKind.QUANTITY, id("product"), stackQuantity(Builtins::product));
        lookup.registerJava(RuleKind.QUANTITY, id("clamp"), stackQuantity(Builtins::clamp));
        lookup.registerJava(RuleKind.QUANTITY, id("curve"), stackQuantity(Builtins::curve));
        lookup.registerJava(RuleKind.QUANTITY, id("score"), clientQuantity(Builtins::score));
        // 0.9.0 (H1): a named number of the context's target
        lookup.registerJava(RuleKind.QUANTITY, id("target_number"), clientQuantity(Builtins::targetNumber));
        lookup.registerJava(RuleKind.OUTCOME, id("sequence"), (OutcomeType) Builtins::sequence);
        lookup.registerJava(RuleKind.CONDITION, id("chance"), (ConditionType) Builtins::chance);
        lookup.registerJava(RuleKind.OUTCOME, id("if"), (OutcomeType) Builtins::ifThen);
        lookup.registerJava(RuleKind.QUANTITY, id("min"), stackQuantity((s, r) -> extreme(s, r, true)));
        lookup.registerJava(RuleKind.QUANTITY, id("max"), stackQuantity((s, r) -> extreme(s, r, false)));
        lookup.registerJava(RuleKind.QUANTITY, id("difference"), stackQuantity(Builtins::difference));
        lookup.registerJava(RuleKind.QUANTITY, id("quotient"), stackQuantity(Builtins::quotient));
        lookup.registerJava(RuleKind.QUANTITY, id("round"), stackQuantity(Builtins::round));
        lookup.registerJava(RuleKind.QUANTITY, id("random"), (QuantityType) Builtins::random);
        lookup.registerJava(RuleKind.QUANTITY, id("if"), stackQuantity(Builtins::ifValue));
        lookup.registerJava(RuleKind.OUTCOME, id("pick"), (OutcomeType) Builtins::pick);
        // 0.5.0, the author's call: light, time_of_day, moon_phase, health, fluid_is
        WorldRules.register(lookup);
    }

    // ---------- 0.4.0: arithmetic, random, if as a quantity, pick ----------

    /** {@code min} / {@code max}: the smallest or largest of one or more quantities. */
    private static DataResult<Quantity> extreme(final JsonObject s, final RuleReader r, final boolean smallest) {
        return list(s, "values", r::quantity).flatMap(qs -> {
            if (qs.isEmpty()) return DataResult.error(() -> "values: needs one quantity or more");
            return DataResult.success(new Rule.Num(s, ctx -> {
                double best = qs.get(0).value(ctx);
                for (int i = 1; i < qs.size(); i++) {
                    final double v = qs.get(i).value(ctx);
                    best = smallest ? Math.min(best, v) : Math.max(best, v);
                }
                return best;
            }).says(() -> smallest ? say("heddle.quantity.min.says", "the lowest of %s", quantities(qs, ", ")) : say("heddle.quantity.max.says", "the highest of %s", quantities(qs, ", ")))
                    .values(qs.get(0)::saysValue));
        });
    }

    private static DataResult<Quantity> difference(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> left = Reader.required(s, "left").flatMap(j -> Reader.at("left", r.quantity(j)));
        final DataResult<Quantity> right = Reader.required(s, "right").flatMap(j -> Reader.at("right", r.quantity(j)));
        return left.flatMap(l -> right.map(rt -> new Rule.Num(s, ctx -> l.value(ctx) - rt.value(ctx))
                .says(() -> say("heddle.quantity.difference.says", "(%s - %s)", l.says(), rt.says()))));
    }

    /** The dividend over the divisor; the fallback (0 by default) when the divisor is 0 or the result is not finite. */
    private static DataResult<Quantity> quotient(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> dividend = Reader.required(s, "dividend").flatMap(j -> Reader.at("dividend", r.quantity(j)));
        final DataResult<Quantity> divisor = Reader.required(s, "divisor").flatMap(j -> Reader.at("divisor", r.quantity(j)));
        final DataResult<Quantity> fallback = s.has("fallback") ? Reader.at("fallback", r.quantity(s.get("fallback"))) : DataResult.success(null);
        return dividend.flatMap(a -> divisor.flatMap(b -> fallback.map(f -> new Rule.Num(s, ctx -> {
            // the dividend first, always, so random rules inside draw in the written order
            final double n = a.value(ctx);
            final double d = b.value(ctx);
            final double q = d == 0.0 ? Double.NaN : n / d;
            if (Double.isFinite(q)) return q;
            return f == null ? 0.0 : f.value(ctx);
        }).says(() -> say("heddle.quantity.quotient.says", "(%s / %s)", a.says(), b.says())))));
    }

    /** Rounding modes of {@code round}. Halves round up, towards plus infinity, in {@code nearest}. */
    enum RoundMode {
        DOWN, UP, NEAREST;

        double apply(final double x) {
            return switch (this) {
                case DOWN -> Math.floor(x);
                case UP -> Math.ceil(x);
                case NEAREST -> nearest(x);
            };
        }
    }

    /**
     * To the nearest whole number, halves up, exactly: {@code Math.floor(x + 0.5)} is off by one for 0.49999999999999994
     * and for odd numbers above 2^52 (the fifth review of B-099).
     */
    static double nearest(final double x) {
        final double f = Math.floor(x);
        return x - f >= 0.5 ? f + 1.0 : f;
    }

    private static DataResult<Quantity> round(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> value = Reader.required(s, "value").flatMap(j -> Reader.at("value", r.quantity(j)));
        RoundMode mode = RoundMode.NEAREST;
        final JsonElement m = s.get("mode");
        if (m != null) {
            final String text = m.isJsonPrimitive() && m.getAsJsonPrimitive().isString() ? m.getAsString() : "";
            switch (text) {
                case "down" -> mode = RoundMode.DOWN;
                case "up" -> mode = RoundMode.UP;
                case "nearest" -> mode = RoundMode.NEAREST;
                default -> {
                    return DataResult.error(() -> "mode: down, up or nearest, not " + m);
                }
            }
        }
        final JsonElement st = s.get("step");
        if (st != null && !(isNumber(st) && st.getAsDouble() > 0.0)) return DataResult.error(() -> "step: a number above 0, not " + st);
        final double step = st == null ? 1.0 : st.getAsDouble();
        final RoundMode chosen = mode;
        return value.map(v -> like(new Rule.Num(s, ctx -> chosen.apply(v.value(ctx) / step) * step).says(() -> switch (chosen) {
            case DOWN -> say("heddle.quantity.round.says.down", "(%s, rounded down)", v.says());
            case UP -> say("heddle.quantity.round.says.up", "(%s, rounded up)", v.says());
            case NEAREST -> say("heddle.quantity.round.says", "(%s, rounded)", v.says());
        }), v));
    }

    /**
     * A uniform random number from the context's source, exactly one draw: not whole, from {@code min} up to but not
     * including {@code max}; whole, a whole number from {@code min} to {@code max}, both included. Crossed bounds answer
     * {@code min}; a whole random with no whole number between its bounds answers {@code min} rounded to the nearest.
     */
    private static DataResult<Quantity> random(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> min = s.has("min") ? Reader.at("min", r.quantity(s.get("min"))) : DataResult.success(null);
        final DataResult<Quantity> max = s.has("max") ? Reader.at("max", r.quantity(s.get("max"))) : DataResult.success(null);
        final JsonElement w = s.get("whole");
        if (w != null && !(w.isJsonPrimitive() && w.getAsJsonPrimitive().isBoolean())) return DataResult.error(() -> "whole: true or false, not " + w);
        final boolean whole = w != null && w.getAsBoolean();
        return min.flatMap(lo -> max.map(hi -> new Rule.Num(s, ctx -> {
            final double draw = ctx.random().nextDouble();
            final double a = lo == null ? 0.0 : lo.value(ctx);
            final double b = hi == null ? 1.0 : hi.value(ctx);
            return randomBetween(draw, a, b, whole);
        }).says(() -> say("heddle.quantity.random.says", "a random number from %s to %s", lo == null ? RuleWords.number(0.0) : lo.says(), hi == null ? RuleWords.number(1.0) : hi.says()))));
    }

    /** The answer of {@code random} for one draw in [0, 1). */
    static double randomBetween(final double draw, final double a, final double b, final boolean whole) {
        // (1 - draw) * a + draw * b, not a + draw * (b - a): b - a overflows for bounds near the largest doubles
        // equal bounds answer min exactly ((1 - draw) * a + draw * a can be one ulp off: the sixth review)
        if (!whole) return a >= b ? a : (1.0 - draw) * a + draw * b;
        final double first = Math.ceil(a);
        final double last = Math.floor(b);
        if (!(first <= last)) return nearest(a);
        final double count = last - first + 1.0;
        return Math.min(last, first + Math.floor(draw * count));
    }

    /** A quantity: {@code then} when the condition holds, else {@code else} (0); only the branch taken is evaluated. */
    private static DataResult<Quantity> ifValue(final JsonObject s, final RuleReader r) {
        final DataResult<Condition> condition = Reader.required(s, "condition").flatMap(j -> Reader.at("condition", r.condition(j)));
        final DataResult<Quantity> then = Reader.required(s, "then").flatMap(j -> Reader.at("then", r.quantity(j)));
        final DataResult<Quantity> otherwise = s.has("else") ? Reader.at("else", r.quantity(s.get("else"))) : DataResult.success(null);
        return condition.flatMap(c -> then.flatMap(t -> otherwise.map(e -> like(new Rule.Num(s, ctx -> {
            if (c.test(ctx).passed()) return t.value(ctx);
            return e == null ? 0.0 : e.value(ctx);
        }).says(() -> say("heddle.quantity.if.says", "(%s if %s, else %s)", t.says(), c.says(), e == null ? RuleWords.number(0.0) : e.says())), t))));
    }

    private record Option(Quantity weight, Outcome outcome) {
    }

    /**
     * Runs exactly one option's outcome, chosen by weight: one draw first, whatever the weights; a weight of 0 or below
     * (or NaN) is never chosen; when every weight is 0 nothing runs.
     */
    private static DataResult<Outcome> pick(final JsonObject s, final RuleReader r) {
        return Reader.array(s, "options").flatMap(a -> {
            if (a.isEmpty()) return DataResult.error(() -> "options: needs one option or more");
            final List<Option> options = new ArrayList<>(a.size());
            for (int i = 0; i < a.size(); i++) {
                final String where = "options[" + i + "]";
                final JsonElement e = a.get(i);
                if (!e.isJsonObject()) return DataResult.error(() -> where + ": expected {\"weight\": ..., \"outcome\": ...}, not " + e);
                final JsonObject o = e.getAsJsonObject();
                final DataResult<Quantity> weight = Reader.at(where, Reader.required(o, "weight").flatMap(j -> Reader.at("weight", r.quantity(j))));
                if (weight.error().isPresent()) return DataResult.error(() -> weight.error().get().message());
                final DataResult<Outcome> outcome = Reader.at(where, Reader.required(o, "outcome").flatMap(j -> Reader.at("outcome", r.outcome(j))));
                if (outcome.error().isPresent()) return DataResult.error(() -> outcome.error().get().message());
                options.add(new Option(weight.getOrThrow(), outcome.getOrThrow()));
            }
            final List<Option> fixed = List.copyOf(options);
            return DataResult.success(new Rule.Out(s, (ctx, out) -> {
                final double draw = ctx.random().nextDouble();
                final double[] weights = new double[fixed.size()];
                double largest = 0.0;
                for (int i = 0; i < weights.length; i++) {
                    final double w = fixed.get(i).weight().value(ctx);
                    weights[i] = w > 0.0 && Double.isFinite(w) ? w : 0.0;
                    largest = Math.max(largest, weights[i]);
                }
                // Scaled by the largest weight, so finite weights never add up to infinity (two of 1e308 would:
                // the fourth review of B-099); the shares, and so the choice, are the same.
                double total = 0.0;
                if (largest > 0.0) {
                    for (int i = 0; i < weights.length; i++) {
                        weights[i] /= largest;
                        total += weights[i];
                    }
                }
                final int chosen = choose(draw, weights, total);
                if (chosen >= 0) fixed.get(chosen).outcome().apply(ctx, out);
            }));
        });
    }

    /** The option whose share of the total holds {@code draw * total}; -1 when the total is 0. */
    static int choose(final double draw, final double[] weights, final double total) {
        if (!(total > 0.0) || !Double.isFinite(total)) return -1;
        final double target = draw * total;
        double run = 0.0;
        int last = -1;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] <= 0.0) continue;
            run += weights[i];
            last = i;
            if (target < run) return i;
        }
        return last;
    }

    // ---------- 0.4.0: chance and if ----------

    /**
     * Yes with a probability: draws exactly one number from the context's random source, whatever the probability, so the
     * draws a tree makes never depend on the values its probabilities take. The probability is held between 0 and 1;
     * NaN counts as 0.
     */
    private static DataResult<Condition> chance(final JsonObject s, final RuleReader r) {
        return Reader.required(s, "probability").flatMap(j -> Reader.at("probability", r.quantity(j))).map(p -> new Rule.Cond(s, ctx -> {
            final double draw = ctx.random().nextDouble();
            final double v = p.value(ctx);
            final double chance = Double.isNaN(v) ? 0.0 : Math.max(0.0, Math.min(1.0, v));
            return Verdict.of(draw < chance, Component.translatableWithFallback("heddle.condition.chance", "Not this time (a %s chance)", percent(chance)));
        }).says(() -> p instanceof BoundRules.Constant k ? say("heddle.condition.chance.says", "a %s chance", RuleWords.percent(Math.max(0.0, Math.min(1.0, k.value()))))
                : say("heddle.condition.chance.says.of", "a chance of %s", p.says())));
    }

    /** Runs {@code then} when the condition holds, else {@code else} (or nothing), with the same context and outputs. */
    private static DataResult<Outcome> ifThen(final JsonObject s, final RuleReader r) {
        final DataResult<Condition> condition = Reader.required(s, "condition").flatMap(j -> Reader.at("condition", r.condition(j)));
        final DataResult<Outcome> then = Reader.required(s, "then").flatMap(j -> Reader.at("then", r.outcome(j)));
        final DataResult<Outcome> otherwise = s.has("else") ? Reader.at("else", r.outcome(s.get("else"))) : DataResult.success(null);
        return condition.flatMap(c -> then.flatMap(t -> otherwise.map(e -> new Rule.Out(s, (ctx, out) -> {
            if (c.test(ctx).passed()) t.apply(ctx, out);
            else if (e != null) e.apply(ctx, out);
        }))));
    }

    /** A probability as players read it: 0.1 as "10%". */
    static String percent(final double p) {
        return number(Math.round(p * 10000.0) / 100.0) + "%";
    }

    // ---------- conditions ----------

    private static DataResult<Condition> all(final JsonObject s, final RuleReader r) {
        return list(s, "conditions", r::condition).map(cs -> new Rule.Cond(s, ctx -> {
            for (final Condition c : cs) {
                final Verdict v = c.test(ctx);
                if (!v.passed()) return v;
            }
            return Verdict.yes();
        }).says(() -> cs.isEmpty() ? say("heddle.condition.all.says.empty", "nothing") : conditions(cs, "heddle.condition.all.says", "%s and %s")));
    }

    private static DataResult<Condition> any(final JsonObject s, final RuleReader r) {
        return list(s, "conditions", r::condition).map(cs -> new Rule.Cond(s, ctx -> {
            Verdict first = null;
            for (final Condition c : cs) {
                final Verdict v = c.test(ctx);
                if (v.passed()) return v;
                if (first == null) first = v;
            }
            return first != null ? first : Verdict.no(Component.translatableWithFallback("heddle.condition.any.empty", "No condition was given to choose from"));
        }).says(() -> cs.isEmpty() ? say("heddle.condition.any.says.empty", "something that is never so") : conditions(cs, "heddle.condition.any.says", "%s or %s")));
    }

    private static DataResult<Condition> not(final JsonObject s, final RuleReader r) {
        return Reader.required(s, "condition").flatMap(j -> Reader.at("condition", r.condition(j))).map(inner -> {
            final String what = typeText(inner.source());
            return new Rule.Cond(s, ctx -> inner.test(ctx).passed()
                    ? Verdict.no(Component.translatableWithFallback("heddle.condition.not", "It held when it must not: %s", what))
                    : Verdict.yes()).says(() -> say("heddle.condition.not.says", "it is not true that %s", grouped(inner.says())));
        });
    }

    /** The comparison operators of {@code compare}. {@code =} and {@code !=} compare the doubles exactly. */
    enum Op {
        LT("<"), LE("<="), EQ("="), GE(">="), GT(">"), NE("!=");

        final String text;

        Op(final String text) {
            this.text = text;
        }

        /** The same comparison with its sides changed over. */
        Op flipped() {
            return switch (this) {
                case LT -> GT;
                case LE -> GE;
                case GE -> LE;
                case GT -> LT;
                case EQ, NE -> this;
            };
        }

        /** "the light is at least 8". */
        Component says(final Component left, final Component right) {
            return switch (this) {
                case LT -> say("heddle.condition.compare.says.less", "%s is below %s", left, right);
                case LE -> say("heddle.condition.compare.says.most", "%s is at most %s", left, right);
                case EQ -> say("heddle.condition.compare.says.same", "%s is %s", left, right);
                case GE -> say("heddle.condition.compare.says.least", "%s is at least %s", left, right);
                case GT -> say("heddle.condition.compare.says.more", "%s is above %s", left, right);
                case NE -> say("heddle.condition.compare.says.other", "%s is not %s", left, right);
            };
        }

        boolean test(final double a, final double b) {
            return switch (this) {
                case LT -> a < b;
                case LE -> a <= b;
                case EQ -> a == b;
                case GE -> a >= b;
                case GT -> a > b;
                case NE -> a != b;
            };
        }

        static DataResult<Op> of(final String text) {
            for (final Op o : values()) if (o.text.equals(text)) return DataResult.success(o);
            return DataResult.error(() -> "op: \"" + text + "\" is not one of <, <=, =, >=, >, !=");
        }
    }

    private static DataResult<Condition> compare(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> left = Reader.required(s, "left").flatMap(j -> Reader.at("left", r.quantity(j)));
        final DataResult<Quantity> right = Reader.required(s, "right").flatMap(j -> Reader.at("right", r.quantity(j)));
        final DataResult<Op> op = Reader.string(s, "op").flatMap(Op::of);
        return left.flatMap(l -> right.flatMap(rt -> op.map(o -> new Rule.Cond(s, ctx -> {
            final double a = l.value(ctx);
            final double b = rt.value(ctx);
            return Verdict.of(o.test(a, b), Component.translatableWithFallback("heddle.condition.compare", "%s is not %s %s", number(a), o.text, number(b)));
        }).says(() -> compared(l, o, rt)))));
    }

    // ---------- quantities ----------

    private static DataResult<Quantity> constant(final JsonObject s, final RuleReader r) {
        return Reader.required(s, "value").flatMap(j -> {
            if (!j.isJsonPrimitive() || !j.getAsJsonPrimitive().isNumber() || !Double.isFinite(j.getAsDouble())) return DataResult.error(() -> "value: expected a number, not " + j);
            final double v = j.getAsDouble();
            return DataResult.success(new Rule.Num(s, ctx -> v).says(() -> RuleWords.number(v)));
        });
    }

    private static DataResult<Quantity> sum(final JsonObject s, final RuleReader r) {
        return list(s, "terms", r::quantity).map(qs -> new Rule.Num(s, ctx -> {
            double total = 0.0;
            for (final Quantity q : qs) total += q.value(ctx);
            return total;
        }).says(() -> say("heddle.quantity.sum.says", "(%s)", quantities(qs, " + "))));
    }

    private static DataResult<Quantity> product(final JsonObject s, final RuleReader r) {
        return list(s, "factors", r::quantity).map(qs -> new Rule.Num(s, ctx -> {
            double total = 1.0;
            for (final Quantity q : qs) total *= q.value(ctx);
            return total;
        }).says(() -> say("heddle.quantity.product.says", "(%s)", quantities(qs, " x "))));
    }

    private static DataResult<Quantity> clamp(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> value = Reader.required(s, "value").flatMap(j -> Reader.at("value", r.quantity(j)));
        final DataResult<Quantity> min = s.has("min") ? Reader.at("min", r.quantity(s.get("min"))) : DataResult.success(null);
        final DataResult<Quantity> max = s.has("max") ? Reader.at("max", r.quantity(s.get("max"))) : DataResult.success(null);
        return value.flatMap(v -> min.flatMap(lo -> max.map(hi -> like(new Rule.Num(s, ctx -> {
            double x = v.value(ctx);
            // max first, then min: if the bounds cross, min wins.
            if (hi != null) x = Math.min(x, hi.value(ctx));
            if (lo != null) x = Math.max(x, lo.value(ctx));
            return x;
        }).says(() -> {
            if (lo != null && hi != null) return say("heddle.quantity.clamp.says", "(%s, never below %s or above %s)", v.says(), beside(lo, v), beside(hi, v));
            if (lo != null) return say("heddle.quantity.clamp.says.min", "(%s, never below %s)", v.says(), beside(lo, v));
            return hi != null ? say("heddle.quantity.clamp.says.max", "(%s, never above %s)", v.says(), beside(hi, v)) : v.says();
        }), v))));
    }

    private static DataResult<Quantity> curve(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> input = Reader.required(s, "input").flatMap(j -> Reader.at("input", r.quantity(j)));
        final DataResult<double[][]> points = Reader.array(s, "points").flatMap(Builtins::points);
        return input.flatMap(in -> points.map(p -> new Rule.Num(s, ctx -> interpolate(p, in.value(ctx)))
                .says(() -> say("heddle.quantity.curve.says", "a number that follows %s", in.says()))));
    }

    private static DataResult<double[][]> points(final JsonArray a) {
        if (a.isEmpty()) return DataResult.error(() -> "points: needs at least one [x, y]");
        final double[][] p = new double[a.size()][];
        for (int i = 0; i < a.size(); i++) {
            final JsonElement e = a.get(i);
            final int index = i;
            if (!e.isJsonArray() || e.getAsJsonArray().size() != 2 || !isNumber(e.getAsJsonArray().get(0)) || !isNumber(e.getAsJsonArray().get(1))) {
                return DataResult.error(() -> "points[" + index + "]: expected [x, y] with two numbers, not " + e);
            }
            p[i] = new double[] {e.getAsJsonArray().get(0).getAsDouble(), e.getAsJsonArray().get(1).getAsDouble()};
            if (i > 0 && !(p[i][0] > p[i - 1][0])) return DataResult.error(() -> "points[" + index + "]: x must be greater than the point before's");
        }
        return DataResult.success(p);
    }

    /** Straight lines between the points, flat beyond the ends. */
    static double interpolate(final double[][] p, final double x) {
        if (x <= p[0][0]) return p[0][1];
        final int last = p.length - 1;
        if (x >= p[last][0]) return p[last][1];
        for (int i = 1; i <= last; i++) {
            if (x <= p[i][0]) {
                final double t = (x - p[i - 1][0]) / (p[i][0] - p[i - 1][0]);
                return p[i - 1][1] + t * (p[i][1] - p[i - 1][1]);
            }
        }
        return p[last][1];
    }

    private static DataResult<Quantity> score(final JsonObject s, final RuleReader r) {
        final JsonElement d = s.get("default");
        if (d != null && !isNumber(d)) return DataResult.error(() -> "default: expected a number, not " + d);
        final double fallback = d == null ? 0.0 : d.getAsDouble();
        return DataResult.success(new Rule.Num(s, ctx -> ctx.score().orElse(fallback)).says(() -> say("heddle.quantity.score.says", "the score")).values(RuleWords::percent));
    }

    private static final java.util.regex.Pattern NUMBER_NAME = java.util.regex.Pattern.compile("[a-z0-9_]{1,64}");

    /** heddle:target_number (0.9.0, H1): the target's number by name, else the default (0): with no target, or none by that name. */
    static DataResult<Quantity> targetNumber(final JsonObject s, final RuleReader r) {
        final JsonElement n = s.get("name");
        if (n == null || !n.isJsonPrimitive() || !n.getAsJsonPrimitive().isString()) return DataResult.error(() -> "name: expected a number's name, not " + n);
        final String name = n.getAsString();
        if (!NUMBER_NAME.matcher(name).matches()) return DataResult.error(() -> "name: 1 to 64 characters of a-z, 0-9 and _, not \"" + name + "\"");
        final JsonElement d = s.get("default");
        if (d != null && !isNumber(d)) return DataResult.error(() -> "default: expected a number, not " + d);
        final double fallback = d == null ? 0.0 : d.getAsDouble();
        return DataResult.success(new Rule.Num(s, ctx -> {
            if (ctx.target().isEmpty()) return fallback;
            final java.util.OptionalDouble v = ctx.target().get().number(name);
            return v.isPresent() && Double.isFinite(v.getAsDouble()) ? v.getAsDouble() : fallback;
        }).says(() -> say("heddle.quantity.target_number.says", "the target's %s", RuleWords.plain(name))));
    }

    // ---------- outcomes ----------

    private static DataResult<Outcome> sequence(final JsonObject s, final RuleReader r) {
        return list(s, "outcomes", r::outcome).map(os -> new Rule.Out(s, (ctx, out) -> {
            for (final Outcome o : os) o.apply(ctx, out);
        }));
    }

    // ---------- helpers ----------

    private static <R> DataResult<List<R>> list(final JsonObject s, final String key, final Function<JsonElement, DataResult<R>> read) {
        return Reader.array(s, key).flatMap(a -> {
            final List<R> out = new ArrayList<>(a.size());
            for (int i = 0; i < a.size(); i++) {
                final DataResult<R> one = Reader.at(key + "[" + i + "]", read.apply(a.get(i)));
                if (one.error().isPresent()) return DataResult.error(() -> one.error().get().message());
                out.add(one.result().orElseThrow());
            }
            return DataResult.success(List.copyOf(out));
        });
    }

    // ---------- words (0.36.0): built when a rule is asked to say itself, never while it is tested ----------

    static Component say(final String key, final String fallback, final Object... args) {
        return Component.translatableWithFallback(key, fallback, args);
    }

    /** A side of a comparison: a plain number is said as the other side's value ("19:00" beside the time of day). */
    private static Component beside(final Quantity side, final Quantity other) {
        return side instanceof BoundRules.Constant k ? other.saysValue(k.value()) : side.says();
    }

    private static Component quantities(final List<Quantity> qs, final String between) {
        return ComponentUtils.formatList(qs, Component.literal(between), Quantity::says);
    }

    /** "a and b and c": each pair joined by the translation, what joins several clauses itself in brackets. */
    private static Component conditions(final List<Condition> cs, final String key, final String fallback) {
        if (cs.size() == 1) return cs.get(0).says();
        Component said = grouped(cs.get(0).says());
        for (int i = 1; i < cs.size(); i++) said = say(key, fallback, said, grouped(cs.get(i).says()));
        return said;
    }

    /** The words that join clauses or turn one round: beside others they need brackets, whichever rule they come from. */
    private static final Set<String> JOINING = Set.of("heddle.condition.all.says", "heddle.condition.any.says", "heddle.condition.not.says");

    /** A condition's words as part of a longer sentence: "(a or b) and c", "(it is not true that a) and b". */
    static Component grouped(final Component said) {
        return said.getContents() instanceof TranslatableContents t && JOINING.contains(t.getKey()) ? Component.literal("(").append(said).append(")") : said;
    }

    /** A comparison: with a plain number, a clock or the moon says the part of its round that is meant. */
    private static Component compared(final Quantity l, final Op op, final Quantity r) {
        final Component span = r instanceof BoundRules.Constant k ? span(l, l.says(), op, k.value())
                : l instanceof BoundRules.Constant k ? span(r, r.says(), op.flipped(), k.value()) : null;
        return span != null ? span : op.says(beside(l, r), beside(r, l));
    }

    /** The words of {@code q}'s type for the part of its round that a comparison means; null when its numbers do not run round. */
    @Nullable
    private static Component span(final Quantity q, final Component what, final Op op, final double number) {
        return op != Op.EQ && op != Op.NE && BoundRules.typeOf(q) instanceof Rule.Num n && n.span() != null ? n.span().say(what, op, number) : null;
    }

    /** {@code inner} with something done to it that keeps its units: its values are said as {@code inner}'s are. */
    private static Rule.Num like(final Rule.Num made, final Quantity inner) {
        return made.values(inner::saysValue).span((what, op, number) -> span(inner, what, op, number));
    }

    private static boolean isNumber(final JsonElement e) {
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && Double.isFinite(e.getAsDouble());
    }

    private static String typeText(final JsonElement source) {
        if (source.isJsonObject() && source.getAsJsonObject().has("type")) return source.getAsJsonObject().get("type").getAsString();
        return source.toString();
    }

    /** A number as players read it: whole numbers without ".0". */
    public static String number(final double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return Long.toString((long) d);
        return String.format(Locale.ROOT, "%s", d);
    }

    /** Small rule classes for the built-in types. */
    static final class Rule {
        private Rule() {
        }

        interface CondFn {
            Verdict test(RuleContext ctx);
        }

        interface NumFn {
            double value(RuleContext ctx);
        }

        interface OutFn {
            void apply(RuleContext ctx, Outputs outputs);
        }

        /** {@code words} makes what the rule says of itself, when asked; null: the type's name. */
        record Cond(JsonElement source, CondFn fn, @Nullable Supplier<Component> words) implements Condition {
            Cond(final JsonElement source, final CondFn fn) {
                this(source, fn, null);
            }

            Cond says(final Supplier<Component> words) {
                return new Cond(source, fn, words);
            }

            @Override
            public Verdict test(final RuleContext ctx) {
                return fn.test(ctx);
            }

            @Override
            public Component says() {
                return words == null ? Condition.super.says() : words.get();
            }
        }

        /** How a number that runs round is said when it is compared with a plain one: "the time of day is from 19:00 to 6:00". */
        interface Span {
            @Nullable
            Component say(Component what, Op op, double number);
        }

        /** {@code words} makes what the quantity says of itself, {@code valueWords} how one of its values reads, {@code span} a comparison; null: the type's name, a plain number, the operator's words. */
        record Num(JsonElement source, NumFn fn, @Nullable Supplier<Component> words, @Nullable DoubleFunction<Component> valueWords, @Nullable Span span) implements Quantity {
            Num(final JsonElement source, final NumFn fn) {
                this(source, fn, null, null, null);
            }

            Num says(final Supplier<Component> words) {
                return new Num(source, fn, words, valueWords, span);
            }

            Num values(final DoubleFunction<Component> valueWords) {
                return new Num(source, fn, words, valueWords, span);
            }

            Num span(final Span span) {
                return new Num(source, fn, words, valueWords, span);
            }

            @Override
            public double value(final RuleContext ctx) {
                return fn.value(ctx);
            }

            @Override
            public Component says() {
                return words == null ? Quantity.super.says() : words.get();
            }

            @Override
            public Component saysValue(final double value) {
                return valueWords == null ? Quantity.super.saysValue(value) : valueWords.apply(value);
            }
        }

        record Out(JsonElement source, OutFn fn) implements Outcome {
            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                fn.apply(ctx, outputs);
            }
        }
    }
}
