package dev.acemagex.qualia.quale;

import dev.acemagex.qualia.api.Quale;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** One side's declared qualia, immutable, in ID order (by the ID as text). */
public final class QualeSet {

    public static final Comparator<ResourceLocation> ORDER = Comparator.comparing(ResourceLocation::toString);
    public static final QualeSet EMPTY = new QualeSet(List.of());

    private final Map<ResourceLocation, Quale> byId;

    public QualeSet(final Collection<Quale> qualia) {
        final TreeMap<ResourceLocation, Quale> m = new TreeMap<>(ORDER);
        for (final Quale q : qualia) m.put(q.id(), q);
        this.byId = Collections.unmodifiableMap(m);
    }

    public Optional<Quale> get(final ResourceLocation id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Collection<Quale> all() {
        return byId.values();
    }

    public int size() {
        return byId.size();
    }

    /** As a lookup function, for the value operations. */
    public Function<ResourceLocation, Optional<Quale>> lookup() {
        return this::get;
    }
}
