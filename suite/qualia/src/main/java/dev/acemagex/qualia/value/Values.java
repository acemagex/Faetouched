package dev.acemagex.qualia.value;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergePortion;
import dev.acemagex.heddle.api.Merged;
import dev.acemagex.heddle.api.Merger;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.shape.LevelsShape;
import dev.acemagex.qualia.shape.NumberShape;
import dev.acemagex.qualia.shape.PercentageShape;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The value operations, on {@link QualiaValues} alone, so they need no stack and no game: landing a whole set of values
 * on the stored form, reading one, setting one, combining portions (with optional holder remainders). The stack side is
 * {@link StackValues}.
 */
public final class Values {

    /** The holder remainder tag's format number: read and written ({@code {format: 1, qualia: {...}}}). */
    public static final int REMAINDER_FORMAT = 1;

    private static final Logger LOG = LogUtils.getLogger();
    private static final BigInteger MAX_LONG = BigInteger.valueOf(Long.MAX_VALUE);

    /** Once-per-load log keys for ignored remainder tags, cleared whenever the definitions' generation moves. */
    private static volatile int loggedGeneration = Integer.MIN_VALUE;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Values() {
    }

    /**
     * Lands a set of values: each declared entry is held in its shape's bounds and dropped if it equals the default;
     * an undeclared entry is kept as it is. Gives null when nothing is left (the component is then removed).
     */
    public static QualiaValues land(final Map<ResourceLocation, Integer> values, final Function<ResourceLocation, Optional<Quale>> qualia) {
        final TreeMap<ResourceLocation, Integer> out = new TreeMap<>(QualeSet.ORDER);
        for (final Map.Entry<ResourceLocation, Integer> e : values.entrySet()) {
            final Optional<Quale> q = qualia.apply(e.getKey());
            if (q.isEmpty()) {
                out.put(e.getKey(), e.getValue());
                continue;
            }
            final int v = clamp(q.get(), e.getValue());
            if (v != q.get().defaultValue()) out.put(e.getKey(), v);
        }
        return out.isEmpty() ? null : QualiaValues.of(out);
    }

    /** A stored value landed by the quale's shape (a shape that changed under it reads landed: clamped, or a label set cleaned). */
    public static int clamp(final Quale quale, final int stored) {
        return quale.shape().land(stored);
    }

    /** The value a set holds for a quale, clamped; the default when it holds none. */
    public static int read(final QualiaValues values, final Quale quale) {
        final Integer v = values == null ? null : values.get(quale.id());
        return v == null ? quale.defaultValue() : clamp(quale, v);
    }

    /**
     * Whether a set stores a value for a quale: an entry whose landed value is not the default. An entry that reads as
     * the default (the default changed by a reload, or a shape shrunk onto it) counts as not stored, as a value equal to
     * the default is never stored; the entry itself stays until the carrier is next written (B-114).
     */
    public static boolean isStored(final QualiaValues values, final Quale quale) {
        final Integer v = values == null ? null : values.get(quale.id());
        return v != null && clamp(quale, v) != quale.defaultValue();
    }

    /**
     * A set with one value changed, landed; refused for a kind the quale does not sit on, or a value outside its shape.
     * The result may be null (every value at its default).
     */
    public static DataResult<Optional<QualiaValues>> set(final QualiaValues values, final Carrier carrier, final Quale quale, final int value,
            final Function<ResourceLocation, Optional<Quale>> qualia) {
        if (!quale.carries(carrier)) return DataResult.error(() -> quale.id() + " does not sit on " + carrier.id() + " (its carriers: " + quale.carriers().stream().map(Carrier::id).sorted().toList() + ")");
        if (value < quale.shape().min() || value > quale.shape().max()) return DataResult.error(() -> quale.id() + ": " + value + " is outside the shape's stored values " + quale.shape().min() + " to " + quale.shape().max());
        final TreeMap<ResourceLocation, Integer> m = new TreeMap<>(QualeSet.ORDER);
        if (values != null) m.putAll(values.map());
        m.put(quale.id(), value);
        return DataResult.success(Optional.ofNullable(land(m, qualia)));
    }

    /** A set with one quale taken off, landed; may be null. */
    public static QualiaValues clear(final QualiaValues values, final ResourceLocation quale, final Function<ResourceLocation, Optional<Quale>> qualia) {
        if (values == null) return null;
        final TreeMap<ResourceLocation, Integer> m = new TreeMap<>(QualeSet.ORDER);
        m.putAll(values.map());
        m.remove(quale);
        return land(m, qualia);
    }

    /** What portions put together give: a set (null: all defaults) with an optional remainder tag, or a refusal naming the quale. */
    public sealed interface Merge permits Merge.Joined, Merge.Refused {
        record Joined(@Nullable QualiaValues values, @Nullable Tag remainder) implements Merge {
            public Joined {
                remainder = remainder == null ? null : remainder.copy();
            }

            public Joined(@Nullable final QualiaValues values) {
                this(values, null);
            }

            @Nullable
            public Tag remainder() {
                return remainder == null ? null : remainder.copy();
            }
        }

        record Refused(ResourceLocation quale, String why) implements Merge {
        }
    }

    private record RemainderEntry(BigInteger total, long over, int shown) {
    }

    /**
     * Heddle's merger for {@code qualia:values} (B-114, H1): overrides the many-portion form so it rounds once over
     * every portion, reads the definitions of {@link MergeContext#side()} (never the calling thread's), and reads and
     * returns a holder's remainder tag for {@code weighted} quales on Qualia's built-in shapes. The kind changes nothing:
     * a gas in a tank mixes as a fluid does. Gas in the world mixes through {@link dev.acemagex.qualia.api.GasGrades}.
     */
    public static Merger<QualiaValues> merger(final Definitions definitions, final BooleanSupplier threadIsClient) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(threadIsClient, "threadIsClient");
        return new Merger<>() {
            @Override
            public Merged<QualiaValues> merge(@Nullable final QualiaValues a, final long amountA, @Nullable final QualiaValues b, final long amountB) {
                if (amountA < 0) throw new IllegalArgumentException("amount below 0: " + amountA);
                if (amountB < 0) throw new IllegalArgumentException("amount below 0: " + amountB);
                final QualeSet set = definitions.side(threadIsClient.getAsBoolean());
                return toMerged(Values.merge(a, amountA, b, amountB, set.lookup()), false);
            }

            @Override
            public Merged<QualiaValues> merge(final MergeContext ctx, final List<MergePortion<QualiaValues>> portions) {
                Objects.requireNonNull(ctx, "ctx");
                validatePortions(portions);
                final QualeSet set = definitions.side(ctx.side().isClient());
                return toMerged(Values.merge(portions, ctx.kind(), set.lookup(), definitions.serverGeneration()), true);
            }
        };
    }

    /** Convenience overload for callers and plain tests that always pass a {@link MergeContext}. */
    public static Merger<QualiaValues> merger(final Definitions definitions) {
        return merger(definitions, () -> false);
    }

    /**
     * Puts two sets together on two amounts, with no remainders: each quale in either equal on both (a missing entry is
     * the default) is kept; one that differs is combined by its quale's rule; refused when it differs and is undeclared
     * or has no combine. The returned {@link Merge.Joined} carries no remainder.
     */
    public static Merge merge(@Nullable final QualiaValues a, final long amountA, @Nullable final QualiaValues b, final long amountB,
            final Function<ResourceLocation, Optional<Quale>> qualia) {
        final Merge m = merge(List.of(new MergePortion<>(a, amountA), new MergePortion<>(b, amountB)), MergeKind.OTHER, qualia, 0);
        return m instanceof Merge.Joined j ? new Merge.Joined(j.values()) : m;
    }

    /**
     * Puts any number of portions (at least two) together in one call, rounding once and reading and writing each
     * holder's remainder tag for {@code weighted} quales on Qualia's built-in shapes ({@code levels},
     * {@code percentage}, {@code number}). The kind changes nothing here ({@link #merger}).
     */
    public static Merge merge(final List<MergePortion<QualiaValues>> portions, final MergeKind kind,
            final Function<ResourceLocation, Optional<Quale>> qualia, final int generation) {
        validatePortions(portions);
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(qualia, "qualia");

        final int n = portions.size();
        final List<Map<ResourceLocation, RemainderEntry>> parsedRemainders = new ArrayList<>(n);
        final Set<ResourceLocation> valueKeys = new TreeSet<>(QualeSet.ORDER);
        final Set<ResourceLocation> allKeys = new TreeSet<>(QualeSet.ORDER);
        for (int i = 0; i < n; i++) {
            final MergePortion<QualiaValues> p = portions.get(i);
            final QualiaValues v = p.value();
            if (v != null) {
                valueKeys.addAll(v.map().keySet());
                allKeys.addAll(v.map().keySet());
            }
            final Map<ResourceLocation, RemainderEntry> rem = parseRemainder(p.remainder(), generation);
            parsedRemainders.add(rem);
            allKeys.addAll(rem.keySet());
        }

        final TreeMap<ResourceLocation, Integer> out = new TreeMap<>(QualeSet.ORDER);
        final CompoundTag outQualia = new CompoundTag();
        for (final ResourceLocation id : allKeys) {
            final Optional<Quale> qOpt = qualia.apply(id);
            if (qOpt.isEmpty()) {
                for (int i = 0; i < n; i++) {
                    if (parsedRemainders.get(i).containsKey(id)) {
                        warnOnce(generation, "remainder-undeclared-" + id,
                                "Qualia: ignoring a remainder for " + id + ", which is not declared");
                        break;
                    }
                }
                if (!valueKeys.contains(id)) continue;
                final Integer first = rawOf(portions.get(0).value(), id);
                boolean allSame = first != null;
                for (int i = 1; i < n && allSame; i++) {
                    if (!first.equals(rawOf(portions.get(i).value(), id))) allSame = false;
                }
                if (allSame) {
                    out.put(id, first);
                    continue;
                }
                return new Merge.Refused(id, "undeclared");
            }

            final Quale q = qOpt.get();
            final int[] values = new int[n];
            boolean allEqual = true;
            for (int i = 0; i < n; i++) {
                final Integer raw = rawOf(portions.get(i).value(), id);
                values[i] = raw == null ? q.defaultValue() : clamp(q, raw);
                if (i > 0 && values[i] != values[0]) allEqual = false;
            }

            final boolean canHoldRemainder = keepsFraction(q);
            final RemainderEntry[] usable = new RemainderEntry[n];
            boolean anyUsableRemainder = false;
            for (int i = 0; i < n; i++) {
                usable[i] = usable(parsedRemainders.get(i).get(id), q, values[i], generation);
                if (usable[i] != null) anyUsableRemainder = true;
            }

            // No equal-values shortcut for a weighted quale when any portion carries a usable remainder.
            if (allEqual && !anyUsableRemainder) {
                out.put(id, values[0]);
                continue;
            }
            if (q.combine().isEmpty()) return new Merge.Refused(id, "no_combine");

            if (canHoldRemainder) {
                BigInteger totalAmount = BigInteger.ZERO;
                for (int i = 0; i < n; i++) {
                    totalAmount = totalAmount.add(BigInteger.valueOf(portions.get(i).amount()));
                }
                if (totalAmount.signum() == 0) {
                    // Every portion has amount 0: plain mean of stored values, rounded toward negative infinity (floor), no remainder.
                    BigInteger sum = BigInteger.ZERO;
                    for (int i = 0; i < n; i++) sum = sum.add(BigInteger.valueOf(values[i]));
                    final int stored = q.shape().land(floorDiv(sum, BigInteger.valueOf(n)).intValueExact());
                    out.put(id, stored);
                    continue;
                }
                BigInteger newTotal = BigInteger.ZERO;
                for (int i = 0; i < n; i++) {
                    final long amount = portions.get(i).amount();
                    if (amount == 0L) continue;
                    final RemainderEntry rem = usable[i];
                    final BigInteger figure;
                    if (rem != null) {
                        // Portion's exact figure: total * amount / over, rounded to nearest (ties toward +infinity) in BigInteger.
                        // Held inside what its shown value allows at this amount (as isConsistentWithShown bounds a written
                        // remainder), so small parts of one holder never merge above what it shows (the Fable last pass).
                        figure = amount == rem.over()
                                ? rem.total()
                                : boundToShown(roundNearest(rem.total().multiply(BigInteger.valueOf(amount)), BigInteger.valueOf(rem.over())),
                                        rem.shown(), amount, q.shape());
                    } else {
                        figure = BigInteger.valueOf(values[i]).multiply(BigInteger.valueOf(amount));
                    }
                    newTotal = newTotal.add(figure);
                }
                // Stored value: floor(newTotal / totalAmount) (rounded toward negative infinity), then landed by the shape.
                final int stored = q.shape().land(floorDiv(newTotal, totalAmount).intValueExact());
                out.put(id, stored);
                // Omit a remainder equal to its shown value exactly (or if totalAmount does not fit in a long).
                if (!newTotal.equals(BigInteger.valueOf(stored).multiply(totalAmount)) && totalAmount.compareTo(MAX_LONG) <= 0) {
                    outQualia.put(id.toString(), entryTag(newTotal, totalAmount.longValueExact(), stored));
                }
            } else {
                // Non-weighted rules (lowest, highest, union, shared) and a mod's own shape: one combine call, no remainder.
                final List<Portion> shapePortions = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    shapePortions.add(new Portion(values[i], portions.get(i).amount()));
                }
                out.put(id, q.shape().combine(q.combine().get(), shapePortions));
            }
        }

        final QualiaValues joined = land(out, qualia);
        return new Merge.Joined(joined, remainderTag(outQualia));
    }

    private static CompoundTag entryTag(final BigInteger total, final long over, final int shown) {
        final CompoundTag t = new CompoundTag();
        t.putString("total", total.toString());
        t.putLong("over", over);
        t.putInt("shown", shown);
        return t;
    }

    @Nullable
    private static CompoundTag remainderTag(final CompoundTag entries) {
        if (entries.isEmpty()) return null;
        final CompoundTag t = new CompoundTag();
        t.putInt("format", REMAINDER_FORMAT);
        t.put("qualia", entries);
        return t;
    }

    /** A remainder entry as far as it can be believed: null for none, for a quale that keeps none, and for one that does not fit what is stored. */
    @Nullable
    private static RemainderEntry usable(@Nullable final RemainderEntry entry, final Quale q, final int stored, final int generation) {
        if (entry == null) return null;
        if (!keepsFraction(q)) {
            warnOnce(generation, "remainder-unsupported-" + q.id(),
                    "Qualia: ignoring a remainder for " + q.id() + " (only Qualia's built-in shapes with combine \"weighted\" keep a remainder)");
            return null;
        }
        if (entry.shown() != stored) {
            warnOnce(generation, "remainder-stale-" + q.id(),
                    "Qualia: ignoring a stale remainder for " + q.id() + " (shown " + entry.shown() + " differs from stored " + stored + ")");
            return null;
        }
        if (!isConsistentWithShown(entry, q.shape())) {
            warnOnce(generation, "remainder-inconsistent-" + q.id(),
                    "Qualia: ignoring a malformed remainder for " + q.id() + " (total " + entry.total() + " over " + entry.over() + " does not match shown " + entry.shown() + ")");
            return null;
        }
        return entry;
    }

    /**
     * What a holder stores of the wanted qualia, its remainder tag counted in, in {@code steps} to one stored value (0.11.0,
     * for gas). An undeclared quale is left out. The map is the caller's own.
     */
    public static TreeMap<ResourceLocation, Long> figures(@Nullable final QualiaValues values, @Nullable final Tag remainder, final int steps,
            final Predicate<Quale> wanted, final QualeSet set, final int generation) {
        final Map<ResourceLocation, RemainderEntry> left = parseRemainder(remainder, generation);
        final Set<ResourceLocation> ids = new TreeSet<>(QualeSet.ORDER);
        if (values != null) ids.addAll(values.map().keySet());
        ids.addAll(left.keySet());
        final TreeMap<ResourceLocation, Long> out = new TreeMap<>(QualeSet.ORDER);
        for (final ResourceLocation id : ids) {
            final Optional<Quale> q = set.get(id).filter(wanted);
            if (q.isEmpty()) continue;
            final int stored = read(values, q.get());
            final RemainderEntry entry = usable(left.get(id), q.get(), stored, generation);
            out.put(id, entry == null ? (long) stored * steps
                    : roundNearest(entry.total().multiply(BigInteger.valueOf(steps)), BigInteger.valueOf(entry.over())).longValueExact());
        }
        return out;
    }

    /**
     * The remainder tag for a holder that stores these values, of figures in {@code steps} to one stored value (0.11.0, for
     * gas): what {@link #figures} reads back exactly, for a holder of any amount, since a remainder is a fraction. Null when
     * nothing is left over. A figure just under its stored value leaves nothing over: the holder then has the whole value.
     */
    @Nullable
    public static Tag leftOver(final Map<ResourceLocation, Integer> stored, final Map<ResourceLocation, Long> figures, final int steps) {
        final CompoundTag out = new CompoundTag();
        figures.forEach((id, figure) -> {
            if (figure > (long) stored.get(id) * steps) out.put(id.toString(), entryTag(BigInteger.valueOf(figure), steps, stored.get(id)));
        });
        return remainderTag(out);
    }

    private static Merged<QualiaValues> toMerged(final Merge m, final boolean withRemainder) {
        if (m instanceof Merge.Refused r) {
            return Merged.refused(Component.translatable("qualia.merge." + r.why(), r.quale().toString()));
        }
        final Merge.Joined j = (Merge.Joined) m;
        final Tag remainder = withRemainder ? j.remainder() : null;
        return j.values() == null ? Merged.absent(remainder) : Merged.value(j.values(), remainder);
    }

    private static void validatePortions(final List<MergePortion<QualiaValues>> portions) {
        if (portions == null || portions.size() < 2) {
            throw new IllegalArgumentException("merge requires at least two portions, not " + (portions == null ? "null" : portions.size()));
        }
        for (int i = 0; i < portions.size(); i++) {
            if (portions.get(i) == null) {
                throw new IllegalArgumentException("portion at index " + i + " is null");
            }
        }
    }

    @Nullable
    private static Integer rawOf(@Nullable final QualiaValues values, final ResourceLocation id) {
        return values == null ? null : values.get(id);
    }

    /** Qualia keeps a remainder only for {@code weighted} on its own built-in ordered shapes; a mod's shape keeps its own {@code weighted}. */
    public static boolean keepsFraction(final Quale quale) {
        final Optional<Combining> combine = quale.combine();
        if (combine.isEmpty() || !Combines.WEIGHTED.equals(combine.get().rule()) || combine.get().hasShare()) return false;
        final Shape shape = quale.shape();
        return shape instanceof LevelsShape || shape instanceof PercentageShape || shape instanceof NumberShape;
    }

    /** Whether {@code floor(total / over) == shown} and {@code total <= max * over}, so a corrupt tag cannot inject an out-of-range total. */
    private static boolean isConsistentWithShown(final RemainderEntry entry, final Shape shape) {
        final BigInteger over = BigInteger.valueOf(entry.over());
        final BigInteger shown = BigInteger.valueOf(entry.shown());
        final BigInteger lower = shown.multiply(over);
        final BigInteger upper = entry.shown() == shape.max()
                ? lower
                : shown.add(BigInteger.ONE).multiply(over).subtract(BigInteger.ONE);
        return entry.total().compareTo(lower) >= 0 && entry.total().compareTo(upper) <= 0;
    }

    /** Parses {@code {format: 1, qualia: {"<id>": {total: "<int>", over: <long>, shown: <int>}}}}; ignores anything malformed or unsupported. */
    private static Map<ResourceLocation, RemainderEntry> parseRemainder(@Nullable final Tag raw, final int generation) {
        if (raw == null) return Map.of();
        if (!(raw instanceof CompoundTag root)) {
            warnOnce(generation, "remainder-not-compound",
                    "Qualia: ignoring a malformed remainder tag (expected a compound tag, got " + raw.getClass().getSimpleName() + ")");
            return Map.of();
        }
        if (!root.contains("format", Tag.TAG_INT)) {
            warnOnce(generation, "remainder-no-format",
                    "Qualia: ignoring a malformed remainder tag (missing whole-number \"format\")");
            return Map.of();
        }
        final int format = root.getInt("format");
        if (format != REMAINDER_FORMAT) {
            warnOnce(generation, "remainder-format-" + format,
                    "Qualia: ignoring a remainder tag with unsupported format " + format + " (expected " + REMAINDER_FORMAT + ")");
            return Map.of();
        }
        if (!root.contains("qualia", Tag.TAG_COMPOUND)) {
            warnOnce(generation, "remainder-no-qualia",
                    "Qualia: ignoring a malformed remainder tag (missing \"qualia\" compound)");
            return Map.of();
        }
        final CompoundTag qualiaTag = root.getCompound("qualia");
        if (qualiaTag.isEmpty()) return Map.of();
        final TreeMap<ResourceLocation, RemainderEntry> out = new TreeMap<>(QualeSet.ORDER);
        for (final String key : qualiaTag.getAllKeys()) {
            final ResourceLocation id = key.contains(":") ? ResourceLocation.tryParse(key) : null;
            if (id == null) {
                warnOnce(generation, "remainder-bad-id-" + key,
                        "Qualia: ignoring a malformed remainder entry (not a quale ID: \"" + key + "\")");
                continue;
            }
            if (!qualiaTag.contains(key, Tag.TAG_COMPOUND)) {
                warnOnce(generation, "remainder-bad-entry-" + id,
                        "Qualia: ignoring a malformed remainder entry for " + id + " (expected a compound tag)");
                continue;
            }
            final CompoundTag entry = qualiaTag.getCompound(key);
            if (!entry.contains("total", Tag.TAG_STRING)
                    || !(entry.contains("over", Tag.TAG_LONG) || entry.contains("over", Tag.TAG_INT))
                    || !entry.contains("shown", Tag.TAG_INT)) {
                warnOnce(generation, "remainder-bad-fields-" + id,
                        "Qualia: ignoring a malformed remainder entry for " + id + " (needs string \"total\", long \"over\" and int \"shown\")");
                continue;
            }
            final long over = entry.getLong("over");
            if (over <= 0L) {
                warnOnce(generation, "remainder-bad-over-" + id,
                        "Qualia: ignoring a malformed remainder entry for " + id + " (\"over\" must be positive, not " + over + ")");
                continue;
            }
            final BigInteger total;
            try {
                total = new BigInteger(entry.getString("total"));
            } catch (final NumberFormatException bad) {
                warnOnce(generation, "remainder-bad-total-" + id,
                        "Qualia: ignoring a malformed remainder entry for " + id + " (\"total\" is not a whole number)");
                continue;
            }
            out.put(id, new RemainderEntry(total, over, entry.getInt("shown")));
        }
        return out;
    }

    /** Exact whole-number division rounded toward negative infinity (floor); requires {@code b > 0}. */
    private static BigInteger floorDiv(final BigInteger a, final BigInteger b) {
        final BigInteger[] qr = a.divideAndRemainder(b);
        return qr[1].signum() < 0 ? qr[0].subtract(BigInteger.ONE) : qr[0];
    }

    /**
     * A portion's figure held between {@code shown * amount} and {@code (shown + 1) * amount - 1}, or exactly
     * {@code shown * amount} when {@code shown} is the shape's highest value: the figures whose floored mean is
     * {@code shown} (for a negative {@code shown} too, by floor semantics). It binds only for a part of at most half the
     * holder, and then lowers the figure by one; a small part split off and poured back repeatedly so loses up to half
     * a unit of the carried mean (rules.md says so).
     */
    private static BigInteger boundToShown(final BigInteger figure, final int shown, final long amount, final Shape shape) {
        final BigInteger a = BigInteger.valueOf(amount);
        final BigInteger lower = BigInteger.valueOf(shown).multiply(a);
        final BigInteger upper = shown == shape.max() ? lower : BigInteger.valueOf(shown).add(BigInteger.ONE).multiply(a).subtract(BigInteger.ONE);
        return figure.max(lower).min(upper);
    }

    /**
     * Exact whole-number division rounded to nearest, ties toward positive infinity:
     * {@code floor((2 * num + den) / (2 * den))}; requires {@code den > 0}.
     */
    private static BigInteger roundNearest(final BigInteger num, final BigInteger den) {
        return floorDiv(num.shiftLeft(1).add(den), den.shiftLeft(1));
    }

    /** Logs at most one warning per key and definitions load. */
    private static void warnOnce(final int generation, final String key, final String message) {
        if (loggedGeneration != generation) {
            LOGGED.clear();
            loggedGeneration = generation;
        }
        if (LOGGED.add(generation + "|" + key)) LOG.warn(message);
    }
}
