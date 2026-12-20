package dev.acemagex.qualia.life;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's loaded breeding and spawn rules, the files refused at the last load, and a lookup by entity type. Every
 * rule whose {@code entities} match runs, in file ID order. Replaced kind by kind by each load and emptied when the
 * server stops.
 *
 * <p><b>Cost on a spawn:</b> the spawn hook asks {@link #matching} for the mob's type: after the first spawn of a type
 * since the last load or tag update, one hash lookup, which for a type no rule names gives an empty list, and nothing
 * else is done.
 */
public final class LifeRules {

    private final Map<LifeRule.Kind, List<LifeRule>> rules = Collections.synchronizedMap(new EnumMap<>(LifeRule.Kind.class));
    private final Map<LifeRule.Kind, Map<ResourceLocation, String>> refused = Collections.synchronizedMap(new EnumMap<>(LifeRule.Kind.class));
    /** Matching rules per kind and entity type, filled on first ask; cleared by each load and tag update. */
    private final Map<LifeRule.Kind, Map<Object, List<LifeRule>>> byType = new ConcurrentHashMap<>();

    /** What one load of one kind accepted (in file ID order) and refused. */
    public record Loaded(List<LifeRule> rules, Map<ResourceLocation, String> refused) {
    }

    /** Reads every file of one kind with the reader. */
    public static Loaded load(final LifeRule.Kind kind, final Map<ResourceLocation, JsonElement> files, final LifeReader reader) {
        final Map<ResourceLocation, String> refusedFiles = new TreeMap<>(QualeSet.ORDER);
        final TreeMap<ResourceLocation, JsonElement> sorted = new TreeMap<>(QualeSet.ORDER);
        sorted.putAll(files);
        final List<LifeRule> out = new ArrayList<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : sorted.entrySet()) {
            final ResourceLocation file = LifeReader.fileOf(kind, e.getKey());
            final DataResult<LifeRule> r = reader.read(kind, e.getKey(), file, e.getValue());
            if (r.error().isPresent()) refusedFiles.put(file, r.error().get().message());
            else out.add(r.getOrThrow());
        }
        return new Loaded(out, refusedFiles);
    }

    /** Puts one kind's load in place. */
    public void set(final LifeRule.Kind kind, final Loaded loaded) {
        rules.put(kind, List.copyOf(loaded.rules()));
        refused.put(kind, Collections.unmodifiableMap(new TreeMap<>(loaded.refused())));
        byType.remove(kind);
    }

    /** The server stopped: no rule outlives it. */
    public void clear() {
        rules.clear();
        refused.clear();
        byType.clear();
    }

    /** Tags changed: which tagged rules match a type is asked again. */
    public void tagsChanged() {
        byType.clear();
    }

    /** Every rule of a kind, in ID order. */
    public List<LifeRule> all(final LifeRule.Kind kind) {
        return rules.getOrDefault(kind, List.of());
    }

    /** The files of a kind refused at the last load, each with its reason. */
    public Map<ResourceLocation, String> refused(final LifeRule.Kind kind) {
        return refused.getOrDefault(kind, Map.of());
    }

    /**
     * The rules of a kind whose {@code entities} match a type, in ID order.
     *
     * @param type the entity type (the cache's key)
     * @param matches whether a rule matches it: by ID or by tag
     */
    public List<LifeRule> matching(final LifeRule.Kind kind, final Object type, final BiPredicate<LifeRule, Object> matches) {
        final List<LifeRule> all = all(kind);
        if (all.isEmpty()) return List.of();
        return byType.computeIfAbsent(kind, k -> new ConcurrentHashMap<>()).computeIfAbsent(type, t -> {
            final List<LifeRule> out = new ArrayList<>();
            for (final LifeRule r : all) if (matches.test(r, t)) out.add(r);
            return out.isEmpty() ? List.of() : List.copyOf(out);
        });
    }
}
