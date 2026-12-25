package dev.acemagex.qualia.shape;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;

/** Shared arithmetic for the shapes: landing a number on whole stored values, and reading numbers written in data. */
public final class Landing {

    /** How far below a threshold a score may fall and still meet it (floating point noise on scores from 0 to 1). */
    static final double SNAP = 1e-9;
    /** How many units in the last place a computed value may be from a whole number and count as it. */
    static final int ULPS = 4;
    /**
     * How far any computed value may be from a whole number and count as it: a small difference of large numbers keeps
     * their noise, and a stored value is an int, whose double is good to 4.8e-7 at its largest.
     */
    static final double NOISE = 1e-6;

    private Landing() {
    }

    /**
     * Rounds down toward the lower whole number (also below zero), except that a value within a few units in the last
     * place of a whole number, or within a millionth of it, is that number: {@code 0.29 * 100} (28.999999999999996) is
     * 29, {@code (10.1 - 10) * 10} (0.9999999999999964) is 1, {@code -25.5} is -26. The tolerance never reaches a whole
     * unit, even at the bounds of an int: {@code 999999999.6} is 999999999.
     */
    public static long floor(final double v) {
        if (Double.isNaN(v)) throw new IllegalArgumentException("not a number");
        final double r = Math.rint(v);
        if (Math.abs(v - r) <= Math.max(NOISE, ULPS * Math.ulp(v))) return (long) r;
        return (long) Math.floor(v);
    }

    /** {@link #floor}, then held between {@code min} and {@code max}. */
    public static int floorClamp(final double v, final int min, final int max) {
        if (v == Double.POSITIVE_INFINITY) return max;
        if (v == Double.NEGATIVE_INFINITY) return min;
        final long f = floor(v);
        return (int) Math.max(min, Math.min(max, f));
    }

    /** A number written in data, as a JSON number or as text ("2.5"); null when it is neither. */
    static BigDecimal number(final JsonElement e) {
        if (e == null || !e.isJsonPrimitive()) return null;
        final JsonPrimitive p = e.getAsJsonPrimitive();
        try {
            if (p.isNumber()) return p.getAsBigDecimal();
            if (p.isString()) return new BigDecimal(p.getAsString().trim());
        } catch (final NumberFormatException e2) {
            return null;
        }
        return null;
    }
}
