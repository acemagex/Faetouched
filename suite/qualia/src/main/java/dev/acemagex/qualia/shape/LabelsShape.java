package dev.acemagex.qualia.shape;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Shape;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code qualia:labels}: a set of labels. Stored as one whole number, a bit per label by its position in
 * {@code labels} (the first is bit 0), so at most {@link #MAX_LABELS}; the empty set is 0. Optional {@code groups},
 * each from weakest to strongest: landing keeps only the strongest label present in each. Unordered; reads as how many
 * labels it holds; no way back from a number. Combines by {@code union} or {@code shared}, each taking a minimum share.
 */
public final class LabelsShape implements Shape {

    public static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("qualia", "labels");
    /** The most labels one quale holds: one bit each, and the stored number stays a positive int with room to spare. */
    public static final int MAX_LABELS = 30;
    private static final Pattern LABEL = Pattern.compile("[a-z0-9_]+");
    private static final Set<String> COMBINES = Set.of(Combines.UNION, Combines.SHARED);
    private static final Set<String> TESTS = Set.of("exactly", "has", "lacks");
    private static final Set<String> WRITES = Set.of("replace", "add", "remove");

    private final JsonObject settings;
    private final List<String> labels;
    private final List<Integer> namedValues;
    /** Each group's label positions, weakest first. */
    private final List<int[]> groups;
    private final int[] groupOf;
    private final int all;

    private LabelsShape(final JsonObject settings, final List<String> labels, final List<int[]> groups) {
        this.settings = settings.deepCopy();
        this.labels = List.copyOf(labels);
        final List<Integer> named = new ArrayList<>(labels.size());
        for (int i = 0; i < labels.size(); i++) named.add(1 << i);
        this.namedValues = List.copyOf(named);
        this.groups = groups;
        this.groupOf = new int[labels.size()];
        Arrays.fill(groupOf, -1);
        for (int g = 0; g < groups.size(); g++) for (final int i : groups.get(g)) groupOf[i] = g;
        this.all = (1 << labels.size()) - 1;
    }

    public static DataResult<Shape> parse(final JsonObject settings) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type") && !key.equals("labels") && !key.equals("groups")) return DataResult.error(() -> "shape labels: unknown setting \"" + key + "\"");
        }
        final JsonElement l = settings.get("labels");
        if (l == null || !l.isJsonArray()) return DataResult.error(() -> "shape labels: \"labels\" must be a list of label names");
        final List<String> labels = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        for (final JsonElement e : l.getAsJsonArray()) {
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return DataResult.error(() -> "shape labels: each label is a name in quotes, not " + e);
            final String label = e.getAsString();
            if (!LABEL.matcher(label).matches()) return DataResult.error(() -> "shape labels: label \"" + label + "\" may hold only a-z, 0-9 and _");
            if (!seen.add(label)) return DataResult.error(() -> "shape labels: label \"" + label + "\" is named twice");
            labels.add(label);
        }
        if (labels.isEmpty()) return DataResult.error(() -> "shape labels: at least 1 label");
        if (labels.size() > MAX_LABELS) return DataResult.error(() -> "shape labels: at most " + MAX_LABELS + " labels (one bit each in the stored number), not " + labels.size());
        final List<int[]> groups = new ArrayList<>();
        final JsonElement g = settings.get("groups");
        if (g != null) {
            if (!g.isJsonArray()) return DataResult.error(() -> "shape labels: \"groups\" must be a list of groups, each a list of labels from weakest to strongest");
            final Set<String> grouped = new HashSet<>();
            for (final JsonElement ge : g.getAsJsonArray()) {
                if (!ge.isJsonArray()) return DataResult.error(() -> "shape labels: a group is a list of labels, not " + ge);
                final JsonArray group = ge.getAsJsonArray();
                if (group.size() < 2) return DataResult.error(() -> "shape labels: a group holds 2 labels or more (a group of one changes nothing): " + ge);
                final int[] positions = new int[group.size()];
                for (int i = 0; i < group.size(); i++) {
                    final JsonElement e = group.get(i);
                    final int at = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? labels.indexOf(e.getAsString()) : -1;
                    if (at < 0) return DataResult.error(() -> "shape labels: a group names " + e + ", which is not one of the labels");
                    if (!grouped.add(e.getAsString())) return DataResult.error(() -> "shape labels: label \"" + e.getAsString() + "\" sits in two groups");
                    positions[i] = at;
                }
                groups.add(positions);
            }
        }
        return DataResult.success(new LabelsShape(settings, labels, List.copyOf(groups)));
    }

    public List<String> labels() {
        return labels;
    }

    @Override
    public List<Integer> namedValues() {
        return namedValues;
    }

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public JsonObject settings() {
        return settings.deepCopy();
    }

    @Override
    public int min() {
        return 0;
    }

    @Override
    public int max() {
        return all;
    }

    @Override
    public boolean ordered() {
        return false;
    }

    @Override
    public double read(final int stored) {
        return Integer.bitCount(land(stored));
    }

    @Override
    public OptionalInt fromNumber(final double number) {
        return OptionalInt.empty();
    }

    @Override
    public OptionalInt fromScore(final double score) {
        return OptionalInt.empty();
    }

    /** Drops bits of no label, then keeps only the strongest label present in each group. */
    @Override
    public int land(final int stored) {
        int v = stored & all;
        for (final int[] group : groups) {
            boolean kept = false;
            for (int i = group.length - 1; i >= 0; i--) {
                final int bit = 1 << group[i];
                if ((v & bit) == 0) continue;
                if (kept) v &= ~bit;
                else kept = true;
            }
        }
        return v;
    }

    @Override
    public Set<String> combines() {
        return COMBINES;
    }

    @Override
    public int combine(final Combining combining, final List<Portion> portions) {
        final String rule = combining.rule();
        if (!COMBINES.contains(rule)) throw new IllegalArgumentException("the shape " + TYPE + " does not combine by " + rule);
        if (portions.isEmpty()) throw new IllegalArgumentException("a combine needs at least one portion");
        final BigInteger total = Combines.total(portions);
        int out = 0;
        for (int i = 0; i < labels.size(); i++) {
            final int bit = 1 << i;
            BigInteger carrying = BigInteger.ZERO;
            boolean anyHas = false;
            boolean anyLacks = false;
            for (final Portion p : portions) {
                if ((land(p.value()) & bit) != 0) {
                    anyHas = true;
                    carrying = carrying.add(BigInteger.valueOf(p.amount()));
                } else {
                    anyLacks = true;
                }
            }
            final boolean on;
            if (rule.equals(Combines.UNION)) {
                on = anyHas && Combines.meetsShare(carrying, total, combining.minShare());
            } else {
                on = !(anyLacks && Combines.meetsShare(total.subtract(carrying), total, combining.minShare()));
            }
            if (on) out |= bit;
        }
        return land(out);
    }

    @Override
    public Component display(final ResourceLocation quale, final int stored) {
        final int v = land(stored);
        if (v == 0) return Component.translatableWithFallback("qualia.labels.none", "none");
        final MutableComponent text = Component.empty();
        boolean first = true;
        for (int i = 0; i < labels.size(); i++) {
            if ((v & (1 << i)) == 0) continue;
            if (!first) text.append(", ");
            first = false;
            text.append(Component.translatableWithFallback("quale." + quale.getNamespace() + "." + quale.getPath().replace('/', '.') + "." + labels.get(i), labels.get(i)));
        }
        return text;
    }

    /** A value that would be stored: a list of labels, one label, or []; refused for an unknown label or two of one group. */
    @Override
    public DataResult<Integer> parse(final JsonElement written) {
        final DataResult<Integer> bits = bits(written);
        if (bits.error().isPresent()) return bits;
        final int v = bits.getOrThrow();
        for (final int[] group : groups) {
            int held = 0;
            for (final int i : group) if ((v & (1 << i)) != 0) held++;
            if (held > 1) return DataResult.error(() -> "two labels of one group (" + groupNames(group) + ") can never be stored together: " + written);
        }
        return DataResult.success(v);
    }

    /** Labels as written, any of this quale's, with no group check (for remove and has). */
    private DataResult<Integer> bits(final JsonElement written) {
        final List<JsonElement> items = new ArrayList<>();
        if (written != null && written.isJsonArray()) written.getAsJsonArray().forEach(items::add);
        else if (written != null && written.isJsonPrimitive() && written.getAsJsonPrimitive().isString()) items.add(written);
        else return DataResult.error(() -> "labels are written as a list of label names, one name, or []: " + written);
        int v = 0;
        for (final JsonElement e : items) {
            final int at = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? labels.indexOf(e.getAsString()) : -1;
            if (at < 0) return DataResult.error(() -> e + " is not one of the labels " + labels);
            v |= 1 << at;
        }
        return DataResult.success(v);
    }

    private String groupNames(final int[] group) {
        final List<String> names = new ArrayList<>();
        for (final int i : group) names.add(labels.get(i));
        return String.join(", ", names);
    }

    /** Always a list, in the order of {@code labels}. */
    @Override
    public JsonElement written(final int stored) {
        final int v = land(stored);
        final JsonArray a = new JsonArray();
        for (int i = 0; i < labels.size(); i++) if ((v & (1 << i)) != 0) a.add(new JsonPrimitive(labels.get(i)));
        return a;
    }

    @Override
    public Set<String> tests() {
        return TESTS;
    }

    /** {@code exactly}: the whole set; {@code has}: one label, or a list meaning all of them (any of this quale's). */
    @Override
    public DataResult<IntPredicate> test(final String name, final JsonElement written) {
        return switch (name) {
            case "exactly" -> parse(written).map(want -> (IntPredicate) v -> land(v) == want);
            case "has" -> bits(written).map(mask -> (IntPredicate) v -> (land(v) & mask) == mask);
            // lacks (0.8.0): one label only, so has x and lacks x cover every value between them (a list would be
            // ambiguous: none of them, or not all of them)
            case "lacks" -> written != null && written.isJsonPrimitive() && written.getAsJsonPrimitive().isString()
                    ? bits(written).map(mask -> (IntPredicate) v -> (land(v) & mask) == 0)
                    : DataResult.error(() -> "lacks takes one label name, not a list: " + written);
            default -> DataResult.error(() -> "the shape " + TYPE + " offers the tests " + TESTS.stream().sorted().toList() + ", not \"" + name + "\"");
        };
    }

    @Override
    public Set<String> writes() {
        return WRITES;
    }

    /** {@code replace} and {@code add} take a value that could be stored; {@code remove} any of this quale's labels. */
    @Override
    public DataResult<IntUnaryOperator> write(final String mode, final JsonElement written) {
        return switch (mode) {
            case "replace" -> parse(written).map(given -> (IntUnaryOperator) current -> given);
            case "add" -> parse(written).map(given -> (IntUnaryOperator) current -> current | given);
            case "remove" -> bits(written).map(mask -> (IntUnaryOperator) current -> current & ~mask);
            default -> DataResult.error(() -> "the shape " + TYPE + " offers the write modes " + WRITES.stream().sorted().toList() + ", not \"" + mode + "\"");
        };
    }
}
