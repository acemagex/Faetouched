package dev.acemagex.knack.data;

import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.ToolType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;

/**
 * One side's accepted knacks and tool types, immutable, with what was refused and warned. Tool types in the order a
 * stack is matched against them: lowest {@code order} first, then by ID. Each set gets a new generation, which the
 * resolution cache is keyed by.
 */
public final class KnackSet {

    private static final AtomicInteger GENERATIONS = new AtomicInteger();
    /** Lowest order first, then the ID as text (a ResourceLocation alone compares its path before its namespace). */
    public static final Comparator<ToolType> MATCH_ORDER = Comparator.comparingInt(ToolType::order).thenComparing(t -> t.id().toString());
    public static final KnackSet EMPTY = new KnackSet(Map.of(), List.of(), Map.of(), List.of());

    private final Map<ResourceLocation, KnackDefinition<?>> knacks;
    private final List<ToolType> toolTypes;
    private final Map<ResourceLocation, ToolType> toolTypesById;
    private final Map<String, String> refused;
    private final List<String> warnings;
    private final int generation;

    public KnackSet(final Map<ResourceLocation, KnackDefinition<?>> knacks, final List<ToolType> toolTypes, final Map<String, String> refused,
            final List<String> warnings) {
        this.knacks = Collections.unmodifiableMap(new TreeMap<>(knacks));
        final List<ToolType> sorted = new ArrayList<>(toolTypes);
        sorted.sort(MATCH_ORDER);
        this.toolTypes = List.copyOf(sorted);
        final Map<ResourceLocation, ToolType> byId = new TreeMap<>();
        for (final ToolType t : sorted) byId.put(t.id(), t);
        this.toolTypesById = Collections.unmodifiableMap(byId);
        this.refused = Collections.unmodifiableMap(new TreeMap<>(refused));
        this.warnings = List.copyOf(warnings);
        this.generation = GENERATIONS.incrementAndGet();
    }

    /** By ID. */
    public Map<ResourceLocation, KnackDefinition<?>> knacks() {
        return knacks;
    }

    public Optional<KnackDefinition<?>> knack(final ResourceLocation id) {
        return Optional.ofNullable(knacks.get(id));
    }

    /** In match order. */
    public List<ToolType> toolTypes() {
        return toolTypes;
    }

    public Optional<ToolType> toolType(final ResourceLocation id) {
        return Optional.ofNullable(toolTypesById.get(id));
    }

    /** Each refused file, as {@code knack <id>} or {@code tool type <id>} (the two folders may hold one ID each), and why. */
    public Map<String, String> refused() {
        return refused;
    }

    public List<String> warnings() {
        return warnings;
    }

    public int generation() {
        return generation;
    }

    /**
     * Each knack whose rules hold a stand-in (a rule of a type nobody registered, which Heddle reads as answering 0 or no):
     * its cost amounts and on_activate, walked for an unregistered type; never its settings, which are the behaviour's.
     * Lines of the form {@code <knack>: <where> names <type>, which nobody registered}.
     */
    public List<String> standIns(final java.util.function.Predicate<ResourceLocation> known) {
        final ReadEnv probe = new ReadEnv(net.neoforged.fml.LogicalSide.SERVER, NO_RULES, id -> Optional.empty(), id -> Optional.empty(), List.of(), id -> true, known);
        final List<String> out = new ArrayList<>();
        for (final KnackDefinition<?> d : knacks.values()) {
            for (final dev.acemagex.knack.api.CostSpec c : d.costs()) {
                ToolTypeReader.unknownType(c.amount().source(), probe).ifPresent(t -> out.add(d.id() + ": its " + c.when().id() + " cost names " + t + ", which nobody registered (it costs 0)"));
            }
            d.onActivate().flatMap(o -> ToolTypeReader.unknownType(o.source(), probe))
                    .ifPresent(t -> out.add(d.id() + ": its on_activate names " + t + ", which nobody registered (it does nothing)"));
        }
        return out;
    }

    /** A reader that is never asked: the walk only reads JSON. */
    private static final dev.acemagex.heddle.api.RuleReader NO_RULES = (dev.acemagex.heddle.api.RuleReader) java.lang.reflect.Proxy.newProxyInstance(
            KnackSet.class.getClassLoader(), new Class<?>[] {dev.acemagex.heddle.api.RuleReader.class}, (p, m, a) -> {
                throw new UnsupportedOperationException("not asked");
            });

    /** Pairs of tool types with the same order (logged once at load, naming both). */
    public List<String> sameOrder() {
        final List<String> out = new ArrayList<>();
        for (int i = 1; i < toolTypes.size(); i++) {
            final ToolType a = toolTypes.get(i - 1);
            final ToolType b = toolTypes.get(i);
            if (a.order() == b.order()) out.add("tool types " + a.id() + " and " + b.id() + " have the same order (" + a.order() + "): " + a.id() + " is matched first, by its ID");
        }
        return out;
    }
}
