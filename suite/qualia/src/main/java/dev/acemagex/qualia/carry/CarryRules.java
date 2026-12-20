package dev.acemagex.qualia.carry;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * The server's loaded carry rules, by target, and the files refused at the last load. Replaced whole by each load and
 * emptied when the server stops.
 */
public final class CarryRules {

    private static final Logger LOG = LogUtils.getLogger();

    private volatile Map<ResourceLocation, CarryRule> byTarget = Map.of();
    private volatile Map<ResourceLocation, String> refused = Map.of();
    /** Entries already warned about since the last load ("rule|quale"), so a rule that never matches logs once. */
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    /**
     * Reads every file with the reader and keeps the accepted ones; of two files with one target, the one whose ID
     * sorts later is refused, naming the other. Gives the files refused, each with its reason.
     */
    public static Loaded load(final Map<ResourceLocation, JsonElement> files, final CarryReader reader) {
        final TreeMap<ResourceLocation, JsonElement> sorted = new TreeMap<>(QualeSet.ORDER);
        sorted.putAll(files);
        final Map<ResourceLocation, CarryRule> rules = new HashMap<>();
        final Map<ResourceLocation, String> refusedFiles = new TreeMap<>(QualeSet.ORDER);
        final Map<ResourceLocation, JsonElement> sources = new TreeMap<>(QualeSet.ORDER);
        for (final Map.Entry<ResourceLocation, JsonElement> e : sorted.entrySet()) {
            final ResourceLocation file = CarryReader.fileOf(e.getKey());
            final DataResult<CarryRule> r = reader.read(e.getKey(), file, e.getValue());
            if (r.error().isPresent()) {
                refusedFiles.put(file, r.error().get().message());
                continue;
            }
            final CarryRule rule = r.getOrThrow();
            final CarryRule first = rules.get(rule.target());
            if (first != null) {
                refusedFiles.put(file, file + ": " + CarryReader.fileOf(first.id()) + " already sits on " + rule.target() + " (one carry rule per target)");
                continue;
            }
            rules.put(rule.target(), rule);
            sources.put(e.getKey(), e.getValue());
        }
        return new Loaded(rules, refusedFiles, sources);
    }

    /** What one load accepted and refused, and (0.8.0) each accepted file's JSON by its ID, for the client's channel. */
    public record Loaded(Map<ResourceLocation, CarryRule> rules, Map<ResourceLocation, String> refused, Map<ResourceLocation, JsonElement> sources) {
        public Loaded(final Map<ResourceLocation, CarryRule> rules, final Map<ResourceLocation, String> refused) {
            this(rules, refused, Map.of());
        }
    }

    private volatile Map<ResourceLocation, JsonElement> sources = Map.of();

    /**
     * The {@code qualia:carry_files} channel's value (0.8.0): each accepted carry file's ID and JSON, so a recipe viewer
     * can say what a recipe keeps. Nothing on a client runs a carry rule.
     */
    public dev.acemagex.qualia.quale.DefinitionsValue channelValue() {
        final java.util.List<dev.acemagex.qualia.quale.DefinitionsValue.Entry> out = new java.util.ArrayList<>();
        sources.forEach((id, json) -> out.add(new dev.acemagex.qualia.quale.DefinitionsValue.Entry(id, json.toString())));
        return new dev.acemagex.qualia.quale.DefinitionsValue(out);
    }

    /** Puts a load in place. */
    public void set(final Loaded loaded) {
        this.byTarget = Map.copyOf(loaded.rules());
        this.refused = Collections.unmodifiableMap(new TreeMap<>(loaded.refused()));
        final TreeMap<ResourceLocation, JsonElement> s = new TreeMap<>(QualeSet.ORDER);
        loaded.sources().forEach((k, v) -> s.put(k, v.deepCopy()));
        this.sources = Collections.unmodifiableMap(s);
        warned.clear();
    }

    /** The server stopped: no rule outlives it. */
    public void clear() {
        sources = Map.of();
        byTarget = Map.of();
        refused = Map.of();
        warned.clear();
    }

    public Optional<CarryRule> forTarget(final ResourceLocation target) {
        return Optional.ofNullable(byTarget.get(target));
    }

    /** Every loaded rule, in ID order. */
    public Collection<CarryRule> all() {
        final TreeMap<ResourceLocation, CarryRule> m = new TreeMap<>(QualeSet.ORDER);
        for (final CarryRule r : byTarget.values()) m.put(r.id(), r);
        return m.values();
    }

    public Map<ResourceLocation, String> refused() {
        return refused;
    }

    /** Logs a warning about an entry once per load. */
    public void warnOnce(final CarryRule rule, final CarryRule.Entry entry, final String what) {
        if (warned.add(rule.id() + "|" + entry.quale().id() + "|" + what)) {
            LOG.warn("Qualia: carry rule {} ({} on {}): {}", rule.id(), entry.quale().id(), rule.target(), what);
        }
    }
}
