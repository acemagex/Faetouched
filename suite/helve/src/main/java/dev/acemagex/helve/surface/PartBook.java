package dev.acemagex.helve.surface;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.IntSupplier;

/** The parts of one surface with their revisions, in the order they came. A part taken away and put back counts as changed. */
final class PartBook<P> {

    record Entry<P>(P part, int revision) {
    }

    private final int most;
    private final IntSupplier next;
    private final Map<String, Entry<P>> parts = new LinkedHashMap<>();
    private boolean dirty = true;

    /** @param next gives a number it never gave before: a surface put anew must not take a click meant for the one before it */
    PartBook(final int most, final IntSupplier next) {
        this.most = most;
        this.next = next;
    }

    void draw(final String key, final P part) {
        final Entry<P> was = parts.get(key);
        if (was == null) changed(key, part);
        else if (!was.part().equals(part)) put(key, new Entry<>(part, was.revision()));
    }

    void changed(final String key, final P part) {
        if (!parts.containsKey(key) && parts.size() >= most) throw new IllegalArgumentException("a surface has at most " + most + " parts");
        put(key, new Entry<>(part, next.getAsInt()));
    }

    /** The contents changed, though the part looks the same. */
    void touch(final String key) {
        final Entry<P> e = parts.get(key);
        if (e != null) changed(key, e.part());
    }

    private void put(final String key, final Entry<P> e) {
        parts.put(key, e);
        dirty = true;
    }

    boolean drop(final String key) {
        final boolean was = parts.remove(key) != null;
        dirty |= was;
        return was;
    }

    P part(final String key) {
        final Entry<P> e = parts.get(key);
        return e == null ? null : e.part();
    }

    OptionalInt revision(final String key) {
        final Entry<P> e = parts.get(key);
        return e == null ? OptionalInt.empty() : OptionalInt.of(e.revision());
    }

    Collection<Entry<P>> all() {
        return parts.values();
    }

    /** Whether anything changed since this was last asked. */
    boolean takeDirty() {
        final boolean was = dirty;
        dirty = false;
        return was;
    }
}
