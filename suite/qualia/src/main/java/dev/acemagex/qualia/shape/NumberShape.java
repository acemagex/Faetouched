package dev.acemagex.qualia.shape;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Shape;
import java.math.BigDecimal;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code qualia:number}: a number from {@code min} to {@code max} (both required) with {@code decimals} places (0 to 4,
 * default 0), stored as a whole number of its smallest unit.
 */
public final class NumberShape extends OrderedShape {

    public static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("qualia", "number");
    public static final int MAX_DECIMALS = 4;

    private final JsonObject settings;
    private final int decimals;
    private final double scale;
    private final int min;
    private final int max;

    private NumberShape(final JsonObject settings, final int decimals, final int min, final int max) {
        this.settings = settings.deepCopy();
        this.decimals = decimals;
        this.scale = Math.pow(10, decimals);
        this.min = min;
        this.max = max;
    }

    public static DataResult<Shape> parse(final JsonObject settings) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type") && !key.equals("min") && !key.equals("max") && !key.equals("decimals")) return DataResult.error(() -> "shape number: unknown setting \"" + key + "\"");
        }
        int decimals = 0;
        final JsonElement d = settings.get("decimals");
        if (d != null) {
            final BigDecimal dn = Landing.number(d);
            if (dn == null || !d.getAsJsonPrimitive().isNumber()) return DataResult.error(() -> "shape number: \"decimals\" is a whole number from 0 to " + MAX_DECIMALS + ", not " + d);
            // compared before it is narrowed (4294967298 as an int is 2), and before its noughts are taken off (see stored)
            if (dn.signum() < 0 || dn.compareTo(BigDecimal.valueOf(MAX_DECIMALS)) > 0) return DataResult.error(() -> "shape number: \"decimals\" is from 0 to " + MAX_DECIMALS + ", not " + d);
            if (dn.stripTrailingZeros().scale() > 0) return DataResult.error(() -> "shape number: \"decimals\" is a whole number from 0 to " + MAX_DECIMALS + ", not " + d);
            decimals = dn.intValue();
        }
        final int places = decimals;
        final DataResult<Integer> lo = bound(settings, "min", places);
        if (lo.error().isPresent()) return lo.map(x -> null);
        final DataResult<Integer> hi = bound(settings, "max", places);
        if (hi.error().isPresent()) return hi.map(x -> null);
        final int min = lo.getOrThrow();
        final int max = hi.getOrThrow();
        if (min >= max) return DataResult.error(() -> "shape number: \"min\" must be below \"max\"");
        return DataResult.success(new NumberShape(settings, places, min, max));
    }

    private static DataResult<Integer> bound(final JsonObject settings, final String key, final int decimals) {
        final JsonElement e = settings.get(key);
        if (e == null) return DataResult.error(() -> "shape number: \"" + key + "\" is required (a number needs bounds)");
        final BigDecimal n = Landing.number(e);
        if (n == null || !e.getAsJsonPrimitive().isNumber()) return DataResult.error(() -> "shape number: \"" + key + "\" is a number, not " + e);
        return stored(n, decimals).mapError(m -> "shape number: \"" + key + "\": " + m);
    }

    /** A written number as stored units: exact, or refused. The refusal names it as {@code toString} does: in full, 1e999999999 is a billion digits. */
    private static DataResult<Integer> stored(final BigDecimal n, final int decimals) {
        // an int has no more than ten digits. First of all: moving the point writes every nought out, and taking noughts off throws
        // where the exponent is as large as Java has them
        if (n.signum() != 0 && (long) n.precision() - n.scale() > 10) return DataResult.error(() -> n + " is too large");
        final BigDecimal s = n.stripTrailingZeros();
        if (s.scale() > decimals) return DataResult.error(() -> n + " has more than " + decimals + " decimal places");
        try {
            return DataResult.success(s.movePointRight(decimals).intValueExact());
        } catch (final ArithmeticException tooBig) {
            return DataResult.error(() -> n + " is too large");
        }
    }

    public int decimals() {
        return decimals;
    }

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public JsonObject settings() {
        return settings.deepCopy();
    }

    @Override
    public int min() {
        return min;
    }

    @Override
    public int max() {
        return max;
    }

    @Override
    public double read(final int stored) {
        return stored / scale;
    }

    @Override
    public OptionalInt fromNumber(final double number) {
        return OptionalInt.of(Landing.floorClamp(number * scale, min, max));
    }

    @Override
    public OptionalInt fromScore(final double score) {
        return OptionalInt.of(Landing.floorClamp(min + score * ((double) max - (double) min), min, max));
    }

    @Override
    public Component display(final ResourceLocation quale, final int stored) {
        return Component.literal(BigDecimal.valueOf(stored, decimals).toPlainString());
    }

    @Override
    public DataResult<Integer> parse(final JsonElement written) {
        final BigDecimal n = Landing.number(written);
        if (n == null) return DataResult.error(() -> "not a number: " + written);
        final DataResult<Integer> s = stored(n, decimals);
        if (s.error().isPresent()) return s;
        final int v = s.getOrThrow();
        if (v < min || v > max) return DataResult.error(() -> n + " is outside " + display(TYPE, min).getString() + " to " + display(TYPE, max).getString());
        return s;
    }

    @Override
    public JsonElement written(final int stored) {
        return new JsonPrimitive(BigDecimal.valueOf(stored, decimals));
    }
}
