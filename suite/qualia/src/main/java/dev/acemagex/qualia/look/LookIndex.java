package dev.acemagex.qualia.look;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * The bound look files, as one snapshot (suite/qualia/docs/look-tints.md; suite/qualia/docs/look-overlays-and-items.md): published through one
 * volatile field and swapped whole at a rebind, immutable apart from its thread-safe lazy cache of which files name an
 * entity type (tags are matched lazily, so the cache fills as types are drawn and dies with the snapshot). Safe to read
 * from any thread. Generic over the entity type, so plain JUnit tests it. Internal.
 *
 * @param <T> an entity type
 */
public final class LookIndex<T> {

    private final List<LookFile> files;
    private final Map<ResourceLocation, String> refused;
    private final Function<T, ResourceLocation> idOf;
    private final BiPredicate<T, ResourceLocation> inTag;
    private final ConcurrentHashMap<T, List<LookFile>> byType = new ConcurrentHashMap<>();

    /**
     * @param files the accepted files, in any order (kept in file ID order)
     * @param refused each refused file's ID and why
     * @param idOf an entity type's ID
     * @param inTag whether an entity type is in a tag (the client's synced tags)
     */
    public LookIndex(final List<LookFile> files, final Map<ResourceLocation, String> refused, final Function<T, ResourceLocation> idOf, final BiPredicate<T, ResourceLocation> inTag) {
        final List<LookFile> sorted = new ArrayList<>(files);
        sorted.sort(Comparator.comparing(f -> f.id().toString()));
        this.files = List.copyOf(sorted);
        this.refused = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(refused));
        this.idOf = idOf;
        this.inTag = inTag;
    }

    /** No files at all. */
    public static <T> LookIndex<T> empty() {
        return new LookIndex<>(List.of(), Map.of(), t -> null, (t, tag) -> false);
    }

    /** The files that name this entity type, by ID or tag, in file ID order. */
    public List<LookFile> forType(final T type) {
        if (files.isEmpty() || type == null) return List.of();
        return byType.computeIfAbsent(type, this::match);
    }

    private List<LookFile> match(final T type) {
        final ResourceLocation id = idOf.apply(type);
        final List<LookFile> out = new ArrayList<>();
        for (final LookFile f : files) {
            boolean hit = id != null && f.types().contains(id);
            if (!hit) for (final ResourceLocation tag : f.tags()) if (inTag.test(type, tag)) {
                hit = true;
                break;
            }
            if (hit) out.add(f);
        }
        return List.copyOf(out);
    }

    public List<LookFile> files() {
        return files;
    }

    public Map<ResourceLocation, String> refused() {
        return refused;
    }

    public boolean isEmpty() {
        return files.isEmpty();
    }
}
