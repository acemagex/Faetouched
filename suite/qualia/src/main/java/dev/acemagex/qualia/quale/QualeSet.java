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

    /** The order of the IDs as text. It makes no text: the looks ask for values by it, for each mob in each frame. */
    public static final Comparator<ResourceLocation> ORDER = QualeSet::byText;
    public static final QualeSet EMPTY = new QualeSet(List.of());

    private final Map<ResourceLocation, Quale> byId;

    public QualeSet(final Collection<Quale> qualia) {
        final TreeMap<ResourceLocation, Quale> m = new TreeMap<>(ORDER);
        for (final Quale q : qualia) m.put(q.id(), q);
        this.byId = Collections.unmodifiableMap(m);
    }

    private static int byText(final ResourceLocation a, final ResourceLocation b) {
        final String n = a.getNamespace();
        final String m = b.getNamespace();
        final int shorter = Math.min(n.length(), m.length());
        for (int i = 0; i < shorter; i++) if (n.charAt(i) != m.charAt(i)) return n.charAt(i) - m.charAt(i);
        if (n.length() == m.length()) return a.getPath().compareTo(b.getPath());
        // one namespace begins with the other, so the colon of the shorter meets the next letter of the longer
        return n.length() < m.length() ? ':' - m.charAt(shorter) : n.charAt(shorter) - ':';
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
