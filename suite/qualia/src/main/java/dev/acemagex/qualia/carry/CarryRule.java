package dev.acemagex.qualia.carry;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * One accepted carry file: a target, optional names for its inputs, and, for each quale it writes, where the value comes
 * from and where it goes (suite/qualia/docs/carry-rules.md). Running it needs no game: the stacks are reached through
 * {@link Units}, so the plain Java tests run it on stand-ins.
 *
 * @param id the file's ID ({@code <namespace>:<path>} under {@code qualia/carry/})
 * @param target the recipe or process it sits on
 * @param inputs names for inputs (0.4.0), in file order: each bound to the first input matching its selector that no
 *        earlier name took; a formula reads them as Heddle subjects
 * @param entries one per quale written, in file order
 */
public record CarryRule(ResourceLocation id, ResourceLocation target, Map<String, Selector> inputs, List<Entry> entries) {

    public CarryRule {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(target, "target");
        inputs = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(inputs));
        entries = List.copyOf(entries);
    }

    public CarryRule(final ResourceLocation id, final ResourceLocation target, final List<Entry> entries) {
        this(id, target, Map.of(), entries);
    }

    /** How an entry that reads several inputs takes one input's value instead of blending (0.4.0). */
    public enum Pick {
        /** Blend: the entry's combine. */
        NONE,
        /** One input's value, each as likely as its share of the total amount ({@code "pick"}). */
        BY_AMOUNT,
        /** One input's value, each equally likely ({@code "pick_each"}). */
        EACH
    }

    /**
     * One quale written. Exactly one of {@code from} (with its combine or pick), {@code value} and {@code number} is used.
     *
     * @param quale the quale
     * @param from the input selectors; empty when the entry sets {@code value} or computes {@code number}
     * @param combining how several inputs become one reading (the {@code aggregate}, else the quale's combine); empty
     *        when the entry sets {@code value}, computes {@code number}, or picks
     * @param mean whether every input counts once ({@code "mean"}: {@code weighted} with every amount 1)
     * @param through a change to the reading, if any
     * @param value a fixed stored value instead of a carried one
     * @param to the output selectors
     * @param pick whether the entry takes one input's value (0.4.0)
     * @param number a Heddle quantity over the named inputs, landed through the shape's way back from a number (0.4.0)
     */
    public record Entry(Quale quale, List<Selector> from, Optional<Combining> combining, boolean mean, Optional<Through> through,
            OptionalInt value, List<Selector> to, Pick pick, Optional<Quantity> number) {
        public Entry {
            Objects.requireNonNull(quale, "quale");
            from = List.copyOf(from);
            to = List.copyOf(to);
            Objects.requireNonNull(pick, "pick");
            Objects.requireNonNull(number, "number");
            final int kinds = (value.isPresent() ? 1 : 0) + (from.isEmpty() ? 0 : 1) + (number.isPresent() ? 1 : 0);
            if (kinds != 1) throw new IllegalArgumentException("an entry has exactly one of from, value and number");
            if (!from.isEmpty() && pick == Pick.NONE && combining.isEmpty()) throw new IllegalArgumentException("an entry with from has a combine or a pick");
        }

        public Entry(final Quale quale, final List<Selector> from, final Optional<Combining> combining, final boolean mean, final Optional<Through> through,
                final OptionalInt value, final List<Selector> to) {
            this(quale, from, combining, mean, through, value, to, Pick.NONE, Optional.empty());
        }
    }

    /** How the run reaches the stacks (item and fluid stacks in the game; stand-ins in the tests). */
    public interface Units<S> {
        /** Items or fluids. */
        Carrier kind(S stack);

        boolean isEmpty(S stack);

        boolean matches(Selector selector, S stack);

        /** The item count, or the fluid's millibuckets. */
        long amount(S stack);

        /** The stack's value of the quale, read through the context (the default when it stores none). */
        int read(S stack, Quale quale);

        /** Writes a stored value on the stack in place (Qualia's ordinary write: landed, a default removes it). */
        DataResult<Unit> write(S stack, Quale quale, int value);

        /** The output's slot name in the caller's {@code Outputs}, or empty for a positional output (0.4.0). */
        default Optional<String> slotOf(final S stack) {
            return Optional.empty();
        }

        /** One draw from the context's random source, from 0 up to but not including 1 (0.4.0: the pick aggregates). */
        default double draw() {
            throw new UnsupportedOperationException("no random source");
        }

        /**
         * A formula's answer on the carry's context with the named inputs as subjects (0.4.0); empty when it cannot be
         * evaluated. Heddle's guard has made it finite.
         */
        default OptionalDouble evaluate(final Quantity number, final Map<String, S> named) {
            return OptionalDouble.empty();
        }
    }

    /**
     * Runs the rule: binds the named inputs; then for each entry reads every input matching {@code from} as one portion
     * and combines them in one call (or picks one), or computes its {@code number}, applies {@code through}, and writes
     * the value on every output matching {@code to}. An output no entry names is left as it is.
     *
     * @param warn told of an entry that matched no input (it then writes nothing) and of a refused write
     * @return how many output stacks received a value
     */
    public <S> int run(final List<S> inputs, final List<S> outputs, final Units<S> units, final BiConsumer<Entry, String> warn) {
        final Map<String, S> named = bind(inputs, units);
        final Map<S, Boolean> written = new IdentityHashMap<>();
        for (final Entry e : entries) {
            final int value;
            if (e.value().isPresent()) {
                value = e.value().getAsInt();
            } else if (e.number().isPresent()) {
                final OptionalDouble n = units.evaluate(e.number().get(), named);
                final OptionalInt landed = n.isPresent() ? e.quale().shape().fromNumber(n.getAsDouble()) : OptionalInt.empty();
                if (landed.isEmpty()) {
                    warn.accept(e, "its number could not be landed on " + e.quale().id() + ", so nothing is written");
                    continue;
                }
                final int read = e.quale().shape().land(landed.getAsInt());
                value = e.through().map(t -> t.apply(e.quale().shape(), read)).orElse(read);
            } else {
                final List<Portion> portions = new ArrayList<>();
                for (final S in : inputs) {
                    if (units.isEmpty(in) || !anyMatch(e.from(), in, units)) continue;
                    final long amount = e.mean() ? 1 : units.amount(in);
                    portions.add(new Portion(units.read(in, e.quale()), Math.max(0, amount)));
                }
                if (portions.isEmpty()) {
                    warn.accept(e, "no input matches " + e.from() + ", so nothing is written");
                    continue;
                }
                final int read = e.pick() == Pick.NONE
                        ? e.quale().shape().combine(e.combining().orElseThrow(), portions)
                        : pick(portions, e.pick() == Pick.EACH, units.draw());
                value = e.through().map(t -> t.apply(e.quale().shape(), read)).orElse(read);
            }
            for (final S out : outputs) {
                if (units.isEmpty(out) || !anyMatch(e.to(), out, units)) continue;
                final DataResult<Unit> r = units.write(out, e.quale(), value);
                if (r.error().isPresent()) warn.accept(e, "writing it failed: " + r.error().get().message());
                else written.put(out, true);
            }
        }
        return written.size();
    }

    /** Each named input bound to the first input matching its selector that no earlier name took, in file order. */
    private <S> Map<String, S> bind(final List<S> inputs, final Units<S> units) {
        final Map<String, S> named = new LinkedHashMap<>();
        if (this.inputs.isEmpty()) return named;
        final Map<S, Boolean> taken = new IdentityHashMap<>();
        for (final Map.Entry<String, Selector> n : this.inputs.entrySet()) {
            for (final S in : inputs) {
                if (taken.containsKey(in) || units.isEmpty(in) || !anyMatch(List.of(n.getValue()), in, units)) continue;
                named.put(n.getKey(), in);
                taken.put(in, true);
                break;
            }
        }
        return named;
    }

    /**
     * One portion's stored value, chosen by one draw from 0 to 1: each portion as likely as its share of the total
     * amount, or, with {@code each} or when every amount is 0, each equally likely. The value is taken whole, so this
     * works on any shape.
     */
    public static int pick(final List<Portion> portions, final boolean each, final double draw) {
        if (portions.isEmpty()) throw new IllegalArgumentException("nothing to pick from");
        final double d = Double.isNaN(draw) ? 0.0 : Math.max(0.0, Math.min(Math.nextDown(1.0), draw));
        double total = 0;
        if (!each) for (final Portion p : portions) total += Math.max(0, p.amount());
        if (each || total <= 0) {
            final int i = (int) Math.floor(d * portions.size());
            return portions.get(Math.min(i, portions.size() - 1)).value();
        }
        double at = d * total;
        for (final Portion p : portions) {
            at -= Math.max(0, p.amount());
            if (at < 0) return p.value();
        }
        for (int i = portions.size() - 1; i >= 0; i--) {
            if (portions.get(i).amount() > 0) return portions.get(i).value();
        }
        return portions.get(portions.size() - 1).value();
    }

    /**
     * Whether a stack matches any of the selectors. A caller's named output slot is reached only by a slot selector
     * naming it, so a rule written for 0.3.0 (item and fluid selectors) writes exactly the outputs it wrote then.
     */
    private static <S> boolean anyMatch(final List<Selector> selectors, final S stack, final Units<S> units) {
        final Optional<String> slot = units.slotOf(stack);
        for (final Selector s : selectors) {
            if (s.match() == Selector.Match.SLOT) {
                if (slot.filter(s.slot()::equals).isPresent()) return true;
                continue;
            }
            if (slot.isEmpty() && s.kind() == units.kind(stack) && units.matches(s, stack)) return true;
        }
        return false;
    }

    /** {@code mean} as a combine: weighted, every amount 1. */
    static final Combining MEAN = Combining.of(Combines.WEIGHTED);
}
