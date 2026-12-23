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
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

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
            }));
        });
    }

    private static DataResult<Quantity> difference(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> left = Reader.required(s, "left").flatMap(j -> Reader.at("left", r.quantity(j)));
        final DataResult<Quantity> right = Reader.required(s, "right").flatMap(j -> Reader.at("right", r.quantity(j)));
        return left.flatMap(l -> right.map(rt -> new Rule.Num(s, ctx -> l.value(ctx) - rt.value(ctx))));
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
        }))));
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
        return value.map(v -> new Rule.Num(s, ctx -> chosen.apply(v.value(ctx) / step) * step));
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
        })));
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
        return condition.flatMap(c -> then.flatMap(t -> otherwise.map(e -> new Rule.Num(s, ctx -> {
            if (c.test(ctx).passed()) return t.value(ctx);
            return e == null ? 0.0 : e.value(ctx);
        }))));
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
        }));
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
        }));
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
        }));
    }

    private static DataResult<Condition> not(final JsonObject s, final RuleReader r) {
        return Reader.required(s, "condition").flatMap(j -> Reader.at("condition", r.condition(j))).map(inner -> {
            final String what = typeText(inner.source());
            return new Rule.Cond(s, ctx -> inner.test(ctx).passed()
                    ? Verdict.no(Component.translatableWithFallback("heddle.condition.not", "It held when it must not: %s", what))
                    : Verdict.yes());
        });
    }

    /** The comparison operators of {@code compare}. {@code =} and {@code !=} compare the doubles exactly. */
    enum Op {
        LT("<"), LE("<="), EQ("="), GE(">="), GT(">"), NE("!=");

        final String text;

        Op(final String text) {
            this.text = text;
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
        }))));
    }

    // ---------- quantities ----------

    private static DataResult<Quantity> constant(final JsonObject s, final RuleReader r) {
        return Reader.required(s, "value").flatMap(j -> {
            if (!j.isJsonPrimitive() || !j.getAsJsonPrimitive().isNumber() || !Double.isFinite(j.getAsDouble())) return DataResult.error(() -> "value: expected a number, not " + j);
            final double v = j.getAsDouble();
            return DataResult.success(new Rule.Num(s, ctx -> v));
        });
    }

    private static DataResult<Quantity> sum(final JsonObject s, final RuleReader r) {
        return list(s, "terms", r::quantity).map(qs -> new Rule.Num(s, ctx -> {
            double total = 0.0;
            for (final Quantity q : qs) total += q.value(ctx);
            return total;
        }));
    }

    private static DataResult<Quantity> product(final JsonObject s, final RuleReader r) {
        return list(s, "factors", r::quantity).map(qs -> new Rule.Num(s, ctx -> {
            double total = 1.0;
            for (final Quantity q : qs) total *= q.value(ctx);
            return total;
        }));
    }

    private static DataResult<Quantity> clamp(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> value = Reader.required(s, "value").flatMap(j -> Reader.at("value", r.quantity(j)));
        final DataResult<Quantity> min = s.has("min") ? Reader.at("min", r.quantity(s.get("min"))) : DataResult.success(null);
        final DataResult<Quantity> max = s.has("max") ? Reader.at("max", r.quantity(s.get("max"))) : DataResult.success(null);
        return value.flatMap(v -> min.flatMap(lo -> max.map(hi -> new Rule.Num(s, ctx -> {
            double x = v.value(ctx);
            // max first, then min: if the bounds cross, min wins.
            if (hi != null) x = Math.min(x, hi.value(ctx));
            if (lo != null) x = Math.max(x, lo.value(ctx));
            return x;
        }))));
    }

    private static DataResult<Quantity> curve(final JsonObject s, final RuleReader r) {
        final DataResult<Quantity> input = Reader.required(s, "input").flatMap(j -> Reader.at("input", r.quantity(j)));
        final DataResult<double[][]> points = Reader.array(s, "points").flatMap(Builtins::points);
        return input.flatMap(in -> points.map(p -> new Rule.Num(s, ctx -> interpolate(p, in.value(ctx)))));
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
        return DataResult.success(new Rule.Num(s, ctx -> ctx.score().orElse(fallback)));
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
        }));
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

        record Cond(JsonElement source, CondFn fn) implements Condition {
            @Override
            public Verdict test(final RuleContext ctx) {
                return fn.test(ctx);
            }
        }

        record Num(JsonElement source, NumFn fn) implements Quantity {
            @Override
            public double value(final RuleContext ctx) {
                return fn.value(ctx);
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
