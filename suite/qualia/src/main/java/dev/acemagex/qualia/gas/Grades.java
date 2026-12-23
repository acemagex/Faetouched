package dev.acemagex.qualia.gas;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.GasGrade;
import dev.acemagex.qualia.api.GasGrades;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeValue;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.StackValues;
import dev.acemagex.qualia.value.Values;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** {@link GasGrades}: the arithmetic of grades. The stack forms are the thin last part; all else runs without a game. */
public final class Grades implements GasGrades {

    private static final Predicate<Quale> FOR_GAS = q -> q.carries(Carrier.GAS);

    private final Definitions definitions;
    private final StackValues stacks;

    public Grades(final Definitions definitions, @Nullable final StackValues stacks) {
        this.definitions = definitions;
        this.stacks = stacks;
    }

    @Override
    @Nullable
    public GasGrade merge(@Nullable final GasGrade a, final int amountA, @Nullable final GasGrade b, final int amountB) {
        checkAmount(amountA);
        checkAmount(amountB);
        if (a == b || amountB == 0) return a;
        if (amountA == 0) return b;
        final QualeSet set = definitions.server();
        final Map<ResourceLocation, Long> left = Grade.figures(a), right = Grade.figures(b);
        final Set<ResourceLocation> ids = new HashSet<>(left.keySet());
        ids.addAll(right.keySet());
        final TreeMap<ResourceLocation, Long> out = new TreeMap<>(QualeSet.ORDER);
        for (final ResourceLocation id : ids) {
            final Long x = left.get(id), y = right.get(id);
            final Optional<Quale> declared = set.get(id).filter(FOR_GAS);
            if (declared.isEmpty()) {
                if (Objects.equals(x, y)) out.put(id, x);
                continue;
            }
            final Quale q = declared.get();
            final long base = whole(q.defaultValue());
            final long joined = join(q, x == null ? base : x, amountA, y == null ? base : y, amountB);
            if (joined != base) out.put(id, joined);
        }
        return Grade.of(out);
    }

    /** One quale's figure for both sides together. A quale for gas always has a combine: the file is refused without one. */
    private static long join(final Quale q, final long x, final int amountX, final long y, final int amountY) {
        if (x == y) return x;
        if (Values.keepsFraction(q)) return nearest(inBounds(q, x) * amountX + inBounds(q, y) * amountY, amountX + amountY);
        return whole(q.shape().combine(q.combine().orElseThrow(), List.of(new Portion(shown(q, x), amountX), new Portion(shown(q, y), amountY))));
    }

    /** Divided and rounded to the nearest whole number, halves to the even one: no direction, so a million joins do not drift. */
    static long nearest(final long n, final long d) {
        final long down = Math.floorDiv(n, d), twice = 2 * (n - down * d);
        return twice > d || twice == d && (down & 1) != 0 ? down + 1 : down;
    }

    /** A figure as the shape takes it now: one from before its bounds shrank counts as the bound. */
    private static long inBounds(final Quale q, final long figure) {
        return Math.max(whole(q.shape().min()), Math.min(whole(q.shape().max()), figure));
    }

    private static long whole(final int stored) {
        return (long) stored * Grade.STEPS;
    }

    static int shown(final Quale q, final long figure) {
        return q.shape().land((int) Grade.shown(figure));
    }

    private static void checkAmount(final int amount) {
        if (amount < 0 || amount > MAX_AMOUNT) throw new IllegalArgumentException("an amount of gas is 0 to " + MAX_AMOUNT + ", not " + amount);
    }

    @Override
    public Optional<QualeValue> value(@Nullable final GasGrade grade, final ResourceLocation quale) {
        return definitions.server().get(quale).map(q -> {
            final Long figure = q.carries(Carrier.GAS) ? Grade.figures(grade).get(quale) : null;
            final int stored = figure == null ? q.defaultValue() : shown(q, figure);
            return new QualeValue(q, stored, stored != q.defaultValue());
        });
    }

    @Override
    public DataResult<Optional<GasGrade>> with(@Nullable final GasGrade grade, final ResourceLocation quale, final JsonElement written) {
        final Optional<Quale> q = definitions.server().get(quale);
        if (q.isEmpty()) return DataResult.error(() -> "no quale " + quale + " is declared");
        if (!q.get().carries(Carrier.GAS)) return DataResult.error(() -> quale + " does not sit on gas (its carriers: " + q.get().carriers().stream().map(Carrier::id).sorted().toList() + ")");
        return q.get().shape().parse(written).mapError(m -> quale + ": " + m).map(stored -> {
            final TreeMap<ResourceLocation, Long> out = new TreeMap<>(QualeSet.ORDER);
            out.putAll(Grade.figures(grade));
            if (stored == q.get().defaultValue()) out.remove(quale);
            else out.put(quale, whole(stored));
            return Optional.ofNullable(Grade.of(out));
        });
    }

    @Override
    public Codec<GasGrade> codec() {
        return Grade.CODEC;
    }

    // ---- to and from a fluid stack

    @Override
    @Nullable
    public Tag intoTank(@Nullable final GasGrade grade, final FluidStack stack) {
        if (stack.isEmpty()) return null; // FluidStack.EMPTY is one object the whole game shares
        final Values.Merge.Joined held = held(grade, FOR_GAS.and(q -> q.carries(Carrier.FLUID)));
        stacks.put(stack, held.values());
        return held.remainder();
    }

    @Override
    @Nullable
    public GasGrade fromTank(final FluidStack stack, @Nullable final Tag remainder) {
        return stack.isEmpty() ? null : from(stacks.get(stack), remainder);
    }

    @Override
    public void forRules(@Nullable final GasGrade grade, final FluidStack stack) {
        if (!stack.isEmpty()) stacks.put(stack, held(grade, FOR_GAS).values());
    }

    /** What a holder stores of a grade: the shown values, and what is left over beside them. */
    Values.Merge.Joined held(@Nullable final GasGrade grade, final Predicate<Quale> wanted) {
        final QualeSet set = definitions.server();
        final Map<ResourceLocation, Integer> values = new TreeMap<>(QualeSet.ORDER);
        final Map<ResourceLocation, Long> figures = new TreeMap<>(QualeSet.ORDER);
        Grade.figures(grade).forEach((id, figure) -> set.get(id).filter(wanted).ifPresent(q -> {
            values.put(id, shown(q, figure));
            if (Values.keepsFraction(q)) figures.put(id, inBounds(q, figure));
        }));
        return new Values.Merge.Joined(Values.land(values, set.lookup()), Values.leftOver(values, figures, Grade.STEPS));
    }

    /** The grade of a holder's values and the remainder beside them. */
    @Nullable
    GasGrade from(@Nullable final QualiaValues values, @Nullable final Tag remainder) {
        final QualeSet set = definitions.server();
        final TreeMap<ResourceLocation, Long> out = Values.figures(values, remainder, Grade.STEPS, FOR_GAS, set, definitions.serverGeneration());
        out.entrySet().removeIf(e -> e.getValue() == whole(set.get(e.getKey()).orElseThrow().defaultValue()));
        return Grade.of(out);
    }
}
