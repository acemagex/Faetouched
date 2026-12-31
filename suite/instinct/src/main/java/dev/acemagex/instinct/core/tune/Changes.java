package dev.acemagex.instinct.core.tune;

import dev.acemagex.instinct.core.json.Json;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The numbers that are not what their files say, in the order in which they were first turned. It never changes: each turn gives another. */
public final class Changes {
    /** @param by who turned it last */
    public record Change(double from, double to, String by) {
    }

    public static final Changes NONE = new Changes(Map.of());

    private final Map<Dial.Key, Change> all;

    private Changes(final Map<Dial.Key, Change> all) {
        this.all = Collections.unmodifiableMap(all);
    }

    /** With one number turned to a value; it is no change where that is what its file says. */
    public Changes with(final Dial.Key key, final double file, final double to, final String by) {
        final Map<Dial.Key, Change> next = new LinkedHashMap<>(all);
        if (file == to) next.remove(key);
        else next.put(key, new Change(file, to, by));
        return new Changes(next);
    }

    public Changes without(final Collection<Dial.Key> keys) {
        final Map<Dial.Key, Change> next = new LinkedHashMap<>(all);
        next.keySet().removeAll(keys);
        return new Changes(next);
    }

    public Map<Dial.Key, Change> all() {
        return all;
    }

    /** A file's text with what was changed of it, and nothing else touched. */
    public String over(final String file, final String text) {
        String out = text;
        for (final Map.Entry<Dial.Key, Change> e : all.entrySet()) if (e.getKey().file().equals(file)) out = Json.put(out, e.getKey().place(), e.getValue().to());
        return out;
    }
}
