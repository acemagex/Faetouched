package dev.acemagex.knack.behaviour.shared;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reads a behaviour's {@code "settings"} object for Knack's own behaviours: unknown keys refused (naming the known
 * ones), numbers and whole numbers with defaults and ranges. Every refusal throws {@link Refused} with a message that
 * names the setting; the behaviour turns it into a {@code DataResult} error.
 */
public final class Fields {

    /** How far past the top edge a number still counts as the edge: one worked out from another setting (1.4 - 1) can come
     *  out a hair below the number a file writes for it (0.4). */
    private static final double EDGE = 1e-9;

    private final JsonObject settings;

    public Fields(final JsonObject settings, final Set<String> known) {
        this.settings = settings;
        for (final String key : settings.keySet()) {
            if (!known.contains(key)) throw new Refused("unknown setting \"" + key + "\" (" + String.join(", ", new TreeSet<>(known)) + ")");
        }
    }

    /** A number from min to max (each edge included unless the flag says otherwise), or the default when absent. */
    public double number(final String key, final double def, final double min, final boolean minIncluded, final double max) {
        final double v = read(key, def);
        if (v < min || (!minIncluded && v == min) || v > max + EDGE) {
            throw new Refused(key + ": " + (minIncluded ? "from " : "above ") + plain(min) + " to " + plain(max) + ", not " + plain(v));
        }
        return Math.min(v, max);
    }

    /** A whole number from min to max, or the default when absent. */
    public int whole(final String key, final int def, final int min, final int max) {
        final double v = read(key, def);
        if (v != Math.rint(v)) throw new Refused(key + ": a whole number, not " + plain(v));
        if (v < min || v > max) throw new Refused(key + ": from " + min + " to " + max + ", not " + plain(v));
        return (int) v;
    }

    private double read(final String key, final double def) {
        final JsonElement e = settings.get(key);
        if (e == null) return def;
        if (!(e instanceof JsonPrimitive p) || !p.isNumber()) throw new Refused(key + ": a number, not " + e);
        final double v = p.getAsDouble();
        if (!Double.isFinite(v)) throw new Refused(key + ": a finite number, not " + e);
        return v;
    }

    /** A number as a person writes it: 2.5, 8, 0.25. */
    public static String plain(final double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
    }

    /** A setting that does not read; its message names the setting. */
    public static final class Refused extends RuntimeException {
        public Refused(final String message) {
            super(message, null, false, false);
        }
    }
}
