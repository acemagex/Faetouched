package dev.acemagex.qualia.rule;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.IntUnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The two outcomes: {@code qualia:set_quale_from_score} (from the context's score, or from a {@code score} quantity,
 * held between 0 and 1; refused on a shape with no way back from a score) and {@code qualia:set_quale} (a {@code value}
 * written as data writes it, in a write {@code mode} the shape offers, {@code replace} by default). Each writes onto the
 * outputs: of the named {@code carrier}, else of every kind the quale lists; at the {@code outputs} positions, else every
 * non-empty output. Positions need {@code carrier} named for a quale on both items and fluids.
 */
public final class SetQuale implements Outcome {

    public static final ResourceLocation FROM_SCORE = ResourceLocation.fromNamespaceAndPath("qualia", "set_quale_from_score");
    public static final ResourceLocation TO_VALUE = ResourceLocation.fromNamespaceAndPath("qualia", "set_quale");
    /** Since 0.4.0: any Heddle quantity, landed by the shape's way back from a number. */
    public static final ResourceLocation FROM_NUMBER = ResourceLocation.fromNamespaceAndPath("qualia", "set_quale_from_number");

    private final QualiaCore core;
    private final ResourceLocation type;
    private final JsonObject source;
    private final ResourceLocation quale;
    private final Optional<Carrier> carrier;
    private final Optional<List<Integer>> positions;
    private final Optional<Quantity> score;
    private final String mode;
    private final JsonElement value;

    /** What this rule does to a stored value, resolved against one definition, kept until the definitions reload. */
    private volatile Resolved resolved;

    private record Resolved(Quale quale, DataResult<IntUnaryOperator> change) {
    }

    private SetQuale(final QualiaCore core, final ResourceLocation type, final JsonObject source, final ResourceLocation quale, final Optional<Carrier> carrier,
            final Optional<List<Integer>> positions, final Optional<Quantity> score, final String mode, final JsonElement value) {
        this.core = core;
        this.type = type;
        this.source = source.deepCopy();
        this.quale = quale;
        this.carrier = carrier;
        this.positions = positions;
        this.score = score;
        this.mode = mode;
        this.value = value == null ? null : value.deepCopy();
    }

    public static OutcomeType fromScore(final QualiaCore core) {
        return (settings, reader) -> read(core, FROM_SCORE, settings, s -> {
            final JsonElement q = s.get("score");
            if (q == null) return DataResult.success(Optional.empty());
            return reader.quantity(q).map(Optional::of).mapError(m -> "score: " + m);
        });
    }

    public static OutcomeType fromNumber(final QualiaCore core) {
        return (settings, reader) -> read(core, FROM_NUMBER, settings, s -> {
            final JsonElement q = s.get("number");
            if (q == null) return DataResult.error(() -> "set_quale_from_number: \"number\" is required, a Heddle quantity");
            return reader.quantity(q).map(Optional::of).mapError(m -> "number: " + m);
        });
    }

    public static OutcomeType toValue(final QualiaCore core) {
        return (settings, reader) -> read(core, TO_VALUE, settings, s -> DataResult.success(Optional.empty()));
    }

    private interface ScoreReader {
        DataResult<Optional<Quantity>> read(JsonObject settings);
    }

    private static DataResult<Outcome> read(final QualiaCore core, final ResourceLocation type, final JsonObject settings, final ScoreReader scoreReader) {
        final DataResult<ResourceLocation> q = RuleSupport.quale(settings);
        if (q.error().isPresent()) return q.map(x -> null);
        final DataResult<Optional<Carrier>> c = RuleSupport.writtenCarrier(settings);
        if (c.error().isPresent()) return c.map(x -> null);
        Optional<List<Integer>> positions = Optional.empty();
        final JsonElement p = settings.get("outputs");
        if (p != null) {
            if (!p.isJsonArray()) return DataResult.error(() -> "outputs: a list of positions (0, 1, ...)");
            final List<Integer> list = new ArrayList<>();
            for (final JsonElement e : (JsonArray) p) {
                if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber() || e.getAsDouble() != Math.rint(e.getAsDouble()) || e.getAsDouble() < 0 || e.getAsDouble() > Integer.MAX_VALUE) {
                    return DataResult.error(() -> "outputs: a position is a whole number from 0, not " + e);
                }
                list.add((int) e.getAsDouble());
            }
            positions = Optional.of(List.copyOf(list));
            if (c.getOrThrow().filter(k -> k == Carrier.ENTITY).isPresent()) {
                return DataResult.error(() -> type.getPath() + ": \"outputs\" positions name stack outputs, so they do not go with \"carrier\": \"entity\"");
            }
        }
        final DataResult<Optional<Quantity>> score = scoreReader.read(settings);
        if (score.error().isPresent()) return score.map(x -> null);
        JsonElement value = null;
        String mode = "replace";
        if (type.equals(TO_VALUE)) {
            value = settings.get("value");
            if (value == null) return DataResult.error(() -> "set_quale: \"value\" is required");
            final JsonElement m = settings.get("mode");
            if (m != null) {
                if (!m.isJsonPrimitive() || !m.getAsJsonPrimitive().isString()) return DataResult.error(() -> "set_quale: \"mode\" is a write mode's name, such as replace, add or remove");
                mode = m.getAsString();
            }
        }
        final SetQuale rule = new SetQuale(core, type, settings, q.getOrThrow(), c.getOrThrow(), positions, score.getOrThrow(), mode, value);
        final Optional<Quale> declared = core.definitions().forReadCheck().get(q.getOrThrow());
        if (declared.isPresent()) {
            final DataResult<IntUnaryOperator> problem = rule.check(declared.get());
            if (problem.error().isPresent()) return problem.map(x -> null);
        }
        return DataResult.success(rule);
    }

    /** Checked against a declaration: positions without a carrier, a score on a shape with no way back, the value and mode. */
    private DataResult<IntUnaryOperator> check(final Quale q) {
        if (positions.isPresent() && carrier.isEmpty() && q.carries(Carrier.ITEM) && q.carries(Carrier.FLUID)) {
            return DataResult.error(() -> type.getPath() + ": \"outputs\" positions need \"carrier\" named, since " + q.id() + " sits on items and fluids");
        }
        if (type.equals(FROM_SCORE)) {
            if (q.shape().fromScore(0.0).isEmpty()) return DataResult.error(() -> type.getPath() + ": the shape " + q.shape().type() + " of " + q.id() + " has no way back from a score");
            return DataResult.success(IntUnaryOperator.identity());
        }
        if (type.equals(FROM_NUMBER)) {
            if (q.shape().fromNumber(q.shape().read(q.shape().min())).isEmpty()) {
                return DataResult.error(() -> type.getPath() + ": the shape " + q.shape().type() + " of " + q.id() + " has no way back from a number");
            }
            return DataResult.success(IntUnaryOperator.identity());
        }
        return q.shape().write(mode, value).mapError(m -> type.getPath() + ": " + m);
    }

    private DataResult<IntUnaryOperator> resolve(final Quale q) {
        final Resolved r = resolved;
        if (r != null && r.quale() == q) return r.change();
        final Resolved made = new Resolved(q, check(q));
        resolved = made;
        return made.change();
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        final Optional<Quale> q = RuleSupport.resolve(core, quale, ctx, type.toString());
        if (q.isEmpty()) return;
        final int generation = core.definitions().serverGeneration();
        final DataResult<IntUnaryOperator> ok = resolve(q.get());
        if (ok.error().isPresent()) {
            RuleSupport.once(generation, "error", "Qualia: a " + type + " rule is wrong for " + quale + " as declared now: " + ok.error().get().message());
            return;
        }
        final IntUnaryOperator change;
        if (type.equals(TO_VALUE)) {
            change = ok.getOrThrow();
        } else if (type.equals(FROM_NUMBER)) {
            final double n = score.orElseThrow().value(ctx);
            if (!Double.isFinite(n)) return;
            final OptionalInt v = q.get().shape().fromNumber(n);
            if (v.isEmpty()) return;
            final int given = q.get().shape().land(v.getAsInt());
            change = current -> given;
        } else {
            final OptionalDouble s;
            if (score.isPresent()) {
                final double d = score.get().value(ctx);
                s = Double.isNaN(d) ? OptionalDouble.empty() : OptionalDouble.of(Math.max(0.0, Math.min(1.0, d)));
            } else {
                s = ctx.score();
            }
            if (s.isEmpty()) {
                RuleSupport.once(generation, "warn", "Qualia: a " + type + " rule for " + quale + " ran with no score in its context and no \"score\" quantity; nothing was set");
                return;
            }
            final OptionalInt v = q.get().shape().fromScore(s.getAsDouble());
            if (v.isEmpty()) return;
            final int given = v.getAsInt();
            change = current -> given;
        }
        final QualeSet set = core.set(ctx);
        final List<Carrier> kinds = new ArrayList<>();
        if (carrier.isPresent()) kinds.add(carrier.get());
        else {
            if (q.get().carries(Carrier.ITEM)) kinds.add(Carrier.ITEM);
            if (q.get().carries(Carrier.FLUID)) kinds.add(Carrier.FLUID);
            if (q.get().carries(Carrier.ENTITY)) kinds.add(Carrier.ENTITY);
        }
        for (final Carrier kind : kinds) {
            if (!q.get().carries(kind)) continue;
            if (kind == Carrier.ENTITY) {
                // the context's entity, written directly (a focus on an entity subject hands empty positional outputs)
                final Optional<net.minecraft.world.entity.Entity> e = ctx.entity();
                if (e.isEmpty()) continue;
                final int next = q.get().shape().land(change.applyAsInt(core.read(e.get(), q.get())));
                core.put(e.get(), q.get(), next, set);
            } else if (kind == Carrier.ITEM) {
                final List<ItemStack> items = outputs.items();
                for (final int i : indices(items.size())) {
                    if (items.get(i).isEmpty()) continue;
                    final ItemStack copy = items.get(i).copy();
                    final int next = q.get().shape().land(change.applyAsInt(core.read(copy, q.get())));
                    if (core.stacks().set(copy, q.get(), next, set.lookup()).error().isEmpty()) items.set(i, copy);
                }
            } else {
                final List<FluidStack> fluids = outputs.fluids();
                for (final int i : indices(fluids.size())) {
                    if (fluids.get(i).isEmpty()) continue;
                    final FluidStack copy = fluids.get(i).copy();
                    final int next = q.get().shape().land(change.applyAsInt(core.read(copy, q.get())));
                    if (core.stacks().set(copy, q.get(), next, set.lookup()).error().isEmpty()) fluids.set(i, copy);
                }
            }
        }
    }

    private List<Integer> indices(final int size) {
        final List<Integer> out = new ArrayList<>();
        if (positions.isPresent()) {
            for (final int p : positions.get()) if (p < size) out.add(p);
        } else {
            for (int i = 0; i < size; i++) out.add(i);
        }
        return out;
    }

    @Override
    public JsonElement source() {
        return source.deepCopy();
    }
}
