package dev.acemagex.effluvia.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * One JSON object being read. Every fault is noted with its place and reading goes on, so one look at a file finds all that
 * is wrong with it. A getter gives a harmless value for what it refused; {@link #done} notes the keys nobody asked for.
 */
final class JsonView {

    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]+");
    private static final Pattern LINE = Pattern.compile("[ -~]{1,300}");

    private final JsonObject json;
    private final String at;
    private final Collection<String> faults;
    private final Set<String> asked = new HashSet<>();

    JsonView(final JsonObject json, final String at, final Collection<String> faults) {
        this.json = json;
        this.at = at;
        this.faults = faults;
    }

    void fault(final String key, final String what) {
        final String place = at.isEmpty() ? key : key.isEmpty() ? at : at + "." + key;
        faults.add(place.isEmpty() ? what : place + ": " + what);
    }

    boolean has(final String key) {
        asked.add(key);
        return json.has(key);
    }

    private JsonElement get(final String key) {
        if (!has(key)) {
            fault(key, "is missing");
            return null;
        }
        return json.get(key);
    }

    private static JsonPrimitive primitive(final JsonElement e) {
        return e != null && e.isJsonPrimitive() ? e.getAsJsonPrimitive() : null;
    }

    private String text(final String key, final JsonElement e, final Pattern form, final String what) {
        final JsonPrimitive p = primitive(e);
        if (p != null && p.isString() && form.matcher(p.getAsString()).matches()) {
            return p.getAsString();
        }
        fault(key, "must be " + what + ", not " + e);
        return "";
    }

    String id(final String key) {
        final JsonElement e = get(key);
        return e == null ? "" : text(key, e, ID, "an id such as minecraft:water");
    }

    /** An id, or a tag with its {@code #}. */
    String ref(final String key) {
        final JsonElement e = get(key);
        final JsonPrimitive p = primitive(e);
        if (e == null) {
            return "";
        }
        if (p != null && p.isString() && p.getAsString().startsWith("#") && ID.matcher(p.getAsString().substring(1)).matches()) {
            return p.getAsString();
        }
        return text(key, e, ID, "an id or a #tag");
    }

    String name(final String key) {
        final JsonElement e = get(key);
        return e == null ? "" : text(key, e, NAME, "a name in lower case");
    }

    /** A line of plain text for a sign. */
    String line(final String key) {
        final JsonElement e = get(key);
        return e == null ? "" : text(key, e, LINE, "1 to 300 plain characters");
    }

    boolean isText(final String key, final String value) {
        final JsonPrimitive p = has(key) ? primitive(json.get(key)) : null;
        return p != null && p.isString() && p.getAsString().equals(value);
    }

    boolean isFalse(final String key) {
        final JsonPrimitive p = has(key) ? primitive(json.get(key)) : null;
        return p != null && p.isBoolean() && !p.getAsBoolean();
    }

    /** One of these words. */
    String word(final String key, final List<String> words) {
        final JsonElement e = get(key);
        final JsonPrimitive p = primitive(e);
        if (p != null && p.isString() && words.contains(p.getAsString())) {
            return p.getAsString();
        }
        if (e != null) {
            fault(key, "must be one of " + String.join(", ", words) + ", not " + e);
        }
        return words.getFirst();
    }

    double number(final String key, final double min, final double max) {
        final JsonElement e = get(key);
        final JsonPrimitive p = primitive(e);
        if (p != null && p.isNumber() && p.getAsDouble() >= min && p.getAsDouble() <= max) {
            return p.getAsDouble();
        }
        if (e != null) {
            fault(key, "must be a number from " + plain(min) + " to " + plain(max) + ", not " + e);
        }
        return min;
    }

    private static String plain(final double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : Double.toString(d);
    }

    int whole(final String key, final int min, final int max) {
        final JsonElement e = get(key);
        final JsonPrimitive p = primitive(e);
        if (p != null && p.isNumber() && p.getAsDouble() == Math.rint(p.getAsDouble()) && p.getAsDouble() >= min && p.getAsDouble() <= max) {
            return p.getAsInt();
        }
        if (e != null) {
            fault(key, "must be a whole number from " + min + " to " + max + ", not " + e);
        }
        return min;
    }

    int whole(final String key, final int min, final int max, final int otherwise) {
        return has(key) ? whole(key, min, max) : otherwise;
    }

    boolean flag(final String key) {
        if (!has(key)) {
            return false;
        }
        final JsonPrimitive p = primitive(json.get(key));
        if (p == null || !p.isBoolean()) {
            fault(key, "must be true or false, not " + json.get(key));
            return false;
        }
        return p.getAsBoolean();
    }

    /** An object read by {@code reader}, or null if it is missing or no object. */
    <T> T object(final String key, final Function<JsonView, T> reader) {
        final JsonElement e = get(key);
        return e == null ? null : object(key, e, reader);
    }

    private <T> T object(final String key, final JsonElement e, final Function<JsonView, T> reader) {
        if (!e.isJsonObject()) {
            fault(key, "must be an object, not " + e);
            return null;
        }
        final JsonView v = new JsonView(e.getAsJsonObject(), at.isEmpty() ? key : at + "." + key, faults);
        final T out = reader.apply(v);
        v.done();
        return out;
    }

    /** A list of at least one object. */
    <T> List<T> objects(final String key, final Function<JsonView, T> reader) {
        final List<T> out = new ArrayList<>();
        final JsonArray list = list(key);
        for (int i = 0; i < list.size(); i++) {
            final T one = object(key + "[" + i + "]", list.get(i), reader);
            if (one != null) {
                out.add(one);
            }
        }
        return out;
    }

    /** A list of at least one id, none twice. */
    List<String> ids(final String key) {
        final List<String> out = new ArrayList<>();
        final JsonArray list = list(key);
        for (int i = 0; i < list.size(); i++) {
            final String id = text(key + "[" + i + "]", list.get(i), ID, "an id such as minecraft:water");
            if (!id.isEmpty() && out.contains(id)) {
                fault(key + "[" + i + "]", id + " is there twice");
            }
            out.add(id);
        }
        return out;
    }

    /** A list of at least one of these words, none twice. */
    List<String> words(final String key, final List<String> words) {
        final List<String> out = new ArrayList<>();
        final JsonArray list = list(key);
        for (int i = 0; i < list.size(); i++) {
            final JsonPrimitive p = primitive(list.get(i));
            if (p == null || !p.isString() || !words.contains(p.getAsString())) {
                fault(key + "[" + i + "]", "must be one of " + String.join(", ", words) + ", not " + list.get(i));
            } else if (out.contains(p.getAsString())) {
                fault(key + "[" + i + "]", p.getAsString() + " is there twice");
            } else {
                out.add(p.getAsString());
            }
        }
        return out;
    }

    /** How many entries a list is written with, good or bad; at least 1, so a limit taken from it always leaves a number. */
    int length(final String key) {
        final JsonElement e = json.get(key);
        return e != null && e.isJsonArray() ? Math.max(1, e.getAsJsonArray().size()) : 1;
    }

    private JsonArray list(final String key) {
        final JsonElement e = get(key);
        if (e != null && e.isJsonArray() && !e.getAsJsonArray().isEmpty()) {
            return e.getAsJsonArray();
        }
        if (e != null) {
            fault(key, "must be a list of at least one, not " + e);
        }
        return new JsonArray();
    }

    /** Block state properties: names to values, which may be written as text, numbers or true and false. */
    Map<String, String> state(final String key) {
        return object(key, v -> {
            final Map<String, String> out = new LinkedHashMap<>();
            for (final String k : v.json.keySet()) {
                v.asked.add(k);
                final JsonPrimitive p = primitive(v.json.get(k));
                if (p == null || !NAME.matcher(k).matches() || p.isNumber() && p.getAsDouble() != Math.rint(p.getAsDouble())) {
                    v.fault(k, "is no block state property and value");
                } else {
                    // 7.0 means 7, which is how the game writes it.
                    out.put(k, p.isNumber() ? Long.toString(p.getAsLong()) : p.getAsString());
                }
            }
            if (v.json.isEmpty()) {
                v.fault("", "names no property");
            }
            return out;
        });
    }

    /** Ids to whole numbers. */
    Map<String, Integer> heights(final String key, final int min, final int max) {
        return object(key, v -> {
            final Map<String, Integer> out = new LinkedHashMap<>();
            for (final String k : v.json.keySet()) {
                if (!ID.matcher(k).matches()) {
                    v.fault(k, "is no id");
                }
                out.put(k, v.whole(k, min, max));
            }
            return out;
        });
    }

    /** Ids to names, at least one. */
    Map<String, String> names(final String key) {
        return object(key, v -> {
            final Map<String, String> out = new LinkedHashMap<>();
            for (final String k : v.json.keySet()) {
                if (!ID.matcher(k).matches()) {
                    v.fault(k, "is no id");
                }
                out.put(k, v.name(k));
            }
            if (v.json.isEmpty()) {
                v.fault("", "is empty");
            }
            return out;
        });
    }

    void done() {
        for (final String k : json.keySet()) {
            if (!asked.contains(k)) {
                fault(k, "is no key of this file");
            }
        }
    }
}
