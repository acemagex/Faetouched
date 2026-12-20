package dev.acemagex.heddle.rule;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleTypes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * Heddle's three lookups of rule types, one object for all of them: a Java source filled at startup and fixed
 * after it, then any later sources, each replaced whole. Every change raises {@link #generation()}, and bound rules
 * resolve again when it moves.
 */
public final class TypeLookup implements RuleTypes {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<RuleKind, Map<ResourceLocation, Object>> java = new HashMap<>();
    private volatile boolean javaFixed;
    /** Later sources by name, in the order first added. Replaced whole (copy on write). */
    private volatile Map<String, TypeSource> later = Map.of();
    private volatile int generation;
    /** (kind, id) pairs already warned about as unknown, with the generation of the warning. */
    private final Map<String, Integer> warned = new ConcurrentHashMap<>();

    public TypeLookup() {
        for (final RuleKind k : RuleKind.values()) java.put(k, new LinkedHashMap<>());
    }

    // ---------- the Java source ----------

    /** Registers a Java type. Throws on a second registration of the ID, and once the Java source is fixed. */
    public synchronized void registerJava(final RuleKind kind, final ResourceLocation id, final Object type) {
        if (javaFixed) throw new IllegalStateException("Heddle: " + kind.word + " type " + id + " registered after RegisterHeddleEvent: Java types are fixed after it");
        final Map<ResourceLocation, Object> m = java.get(kind);
        if (m.containsKey(id)) throw new IllegalStateException("Heddle: " + kind.word + " type " + id + " is already registered");
        m.put(id, type);
    }

    /** Fixes the Java source (after RegisterHeddleEvent). */
    public synchronized void fixJava() {
        javaFixed = true;
        generation++;
    }

    // ---------- later sources (segment 2b) ----------

    /**
     * Puts in or replaces a later source whole. IDs the Java source holds are refused with a log line. Raises the
     * generation.
     */
    public synchronized void putSource(final TypeSource source) {
        final Map<String, TypeSource> next = new LinkedHashMap<>(later);
        next.put(source.name(), withoutJavaIds(source));
        later = Collections.unmodifiableMap(next);
        generation++;
    }

    /** Takes a later source out. Raises the generation. */
    public synchronized void removeSource(final String name) {
        if (!later.containsKey(name)) return;
        final Map<String, TypeSource> next = new LinkedHashMap<>(later);
        next.remove(name);
        later = Collections.unmodifiableMap(next);
        generation++;
    }

    private TypeSource withoutJavaIds(final TypeSource s) {
        return new TypeSource(s.name(), drop(RuleKind.CONDITION, s.name(), s.conditions()), drop(RuleKind.QUANTITY, s.name(), s.quantities()),
                drop(RuleKind.OUTCOME, s.name(), s.outcomes()));
    }

    private <T> Map<ResourceLocation, T> drop(final RuleKind kind, final String source, final Map<ResourceLocation, T> m) {
        final Map<ResourceLocation, T> out = new LinkedHashMap<>();
        for (final Map.Entry<ResourceLocation, T> e : m.entrySet()) {
            if (java.get(kind).containsKey(e.getKey())) LOG.warn("Heddle: {} type {} from {} refused: a mod registers that ID in Java", kind.word, e.getKey(), source);
            else out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    // ---------- reading ----------

    /** The type registered under this ID, from any source, or null. */
    public Object find(final RuleKind kind, final ResourceLocation id) {
        final Object j = java.get(kind).get(id);
        if (j != null) return j;
        for (final TypeSource s : later.values()) {
            final Object t = s.of(kind).get(id);
            if (t != null) return t;
        }
        return null;
    }

    /** The name of the source that holds this ID, or null. */
    public String sourceOf(final RuleKind kind, final ResourceLocation id) {
        if (java.get(kind).containsKey(id)) return "java";
        for (final TypeSource s : later.values()) if (s.of(kind).containsKey(id)) return s.name();
        return null;
    }

    public Set<ResourceLocation> ids(final RuleKind kind) {
        final Set<ResourceLocation> out = new TreeSet<>(java.get(kind).keySet());
        for (final TypeSource s : later.values()) out.addAll(s.of(kind).keySet());
        return Collections.unmodifiableSet(out);
    }

    /** The later sources' names, in order. */
    public List<String> sourceNames() {
        final List<String> out = new ArrayList<>();
        out.add("java");
        out.addAll(later.keySet());
        return out;
    }

    /**
     * Logs that a type is unknown: once per kind and ID, and again only after the generation moves.
     *
     * @return whether it logged
     */
    public boolean warnUnknown(final RuleKind kind, final ResourceLocation id) {
        final int g = generation;
        final Integer before = warned.put(kind.word + " " + id, g);
        final boolean log = before == null || before != g;
        if (log) {
            LOG.warn("Heddle: no {} type {} is registered (is its mod installed?); rules naming it answer {} until it is", kind.word, id,
                    switch (kind) {
                        case CONDITION -> "no";
                        case QUANTITY -> "0";
                        case OUTCOME -> "by doing nothing";
                    });
        }
        return log;
    }

    @Override
    public Optional<ConditionType> condition(final ResourceLocation id) {
        return Optional.ofNullable((ConditionType) find(RuleKind.CONDITION, id));
    }

    @Override
    public Optional<QuantityType> quantity(final ResourceLocation id) {
        return Optional.ofNullable((QuantityType) find(RuleKind.QUANTITY, id));
    }

    @Override
    public Optional<OutcomeType> outcome(final ResourceLocation id) {
        return Optional.ofNullable((OutcomeType) find(RuleKind.OUTCOME, id));
    }

    @Override
    public Set<ResourceLocation> conditionIds() {
        return ids(RuleKind.CONDITION);
    }

    @Override
    public Set<ResourceLocation> quantityIds() {
        return ids(RuleKind.QUANTITY);
    }

    @Override
    public Set<ResourceLocation> outcomeIds() {
        return ids(RuleKind.OUTCOME);
    }

    @Override
    public int generation() {
        return generation;
    }
}
