package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * American and British spellings of the words a mod's own data format uses: a file may write either ({@code color} or
 * {@code colour}), and one that writes both for the same key is refused. A reader keeps one spelling in its code, names
 * its keys in that spelling, and settles each object before it reads it:
 *
 * <pre>{@code
 * private static final Set<String> KEYS = Set.of("when", "mode", "colour");
 * DataResult<JsonObject> settled = Spelling.settle(json, KEYS);   // {"color": ...} comes back as {"colour": ...}
 * String mode = Spelling.word(text, MODES);                       // "colorize" comes back as "colourise"
 * }</pre>
 *
 * <p>Only keys and words the reader names are touched, one object at a time, so a name a pack makes up (a map's own
 * keys, an ID) is never changed: settle an object of fixed keys, never one whose keys are the pack's. Pure; any thread.
 *
 * <p>Since 0.21.0. Documentation: suite/heddle/docs/data-formats.md.
 */
public final class Spelling {

    /** Every word with two spellings, each way. A key is its words joined by underscores. */
    private static final Map<String, String> OTHER = new HashMap<>();

    static {
        pair("colour", "color");
        pair("colours", "colors");
        pair("coloured", "colored");
        pair("recolour", "recolor");
        pair("colourise", "colorize");
        pair("behaviour", "behavior");
        pair("behaviours", "behaviors");
        pair("defence", "defense");
        pair("defences", "defenses");
        pair("centre", "center");
        pair("centred", "centered");
        pair("armour", "armor");
        pair("grey", "gray");
    }

    private Spelling() {
    }

    private static void pair(final String british, final String american) {
        OTHER.put(british, american);
        OTHER.put(american, british);
    }

    /** The other spelling of a key or word ({@code light_colour} gives {@code light_color}, and back), if it has one. */
    public static Optional<String> other(final String key) {
        Objects.requireNonNull(key, "key");
        final String[] words = key.split("_", -1);
        boolean changed = false;
        for (int i = 0; i < words.length; i++) {
            final String o = OTHER.get(words[i]);
            if (o != null) {
                words[i] = o;
                changed = true;
            }
        }
        return changed ? Optional.of(String.join("_", words)) : Optional.empty();
    }

    /**
     * The object with every key in the reader's own spelling: a key that is the other spelling of one in {@code known} is
     * renamed, in its place, on a copy; an object with nothing to rename comes back as it is. An error names both keys when
     * the object gives both. A key that is neither known nor the other spelling of a known one is left for the reader to
     * refuse. Only this object is settled, not the objects inside it.
     */
    public static DataResult<JsonObject> settle(final JsonObject json, final Collection<String> known) {
        Objects.requireNonNull(json, "json");
        final Map<String, String> renames = new HashMap<>();
        for (final String key : known) {
            final Optional<String> other = other(key);
            if (other.isEmpty() || known.contains(other.get()) || !json.has(other.get())) continue;
            if (json.has(key)) {
                return DataResult.error(() -> "\"" + key + "\" and \"" + other.get() + "\" are two spellings of one key: give one of them");
            }
            renames.put(other.get(), key);
        }
        if (renames.isEmpty()) return DataResult.success(json);
        final JsonObject out = new JsonObject();
        for (final Map.Entry<String, JsonElement> e : json.entrySet()) out.add(renames.getOrDefault(e.getKey(), e.getKey()), e.getValue());
        return DataResult.success(out);
    }

    /** A setting's word in the reader's own spelling: {@code given}, or the one of {@code known} it is the other spelling of. */
    public static String word(final String given, final Collection<String> known) {
        if (known.contains(given)) return given;
        return other(given).filter(known::contains).orElse(given);
    }
}
