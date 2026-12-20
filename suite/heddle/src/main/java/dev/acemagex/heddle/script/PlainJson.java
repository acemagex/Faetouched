package dev.acemagex.heddle.script;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * A rule's JSON settings as plain, unmodifiable Java values a script reads with dots: a {@code Map} for an object, a
 * {@code List} for an array, a {@code Double} for a number, {@code String}, {@code Boolean}, {@code null}.
 */
final class PlainJson {

    private PlainJson() {
    }

    /** The settings object without the keys {@code skip} names (for a rule's settings: Heddle's own, {@code RuleReader::reserved}). */
    static Map<String, Object> settings(final JsonObject settings, final Predicate<String> skip) {
        final Map<String, Object> out = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> e : settings.entrySet()) {
            if (!skip.test(e.getKey())) out.put(e.getKey(), plain(e.getValue()));
        }
        return Collections.unmodifiableMap(out);
    }

    static Object plain(final JsonElement e) {
        if (e == null || e.isJsonNull()) return null;
        if (e instanceof JsonObject o) return settings(o, k -> false);
        if (e instanceof JsonArray a) {
            final List<Object> out = new ArrayList<>(a.size());
            for (final JsonElement x : a) out.add(plain(x));
            return Collections.unmodifiableList(out);
        }
        final JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) return p.getAsBoolean();
        if (p.isNumber()) return p.getAsDouble();
        return p.getAsString();
    }
}
