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

/** {@code qualia:percentage}: a whole number from 0 to 100 (the author: "A percentage is always a whole number"). */
public final class PercentageShape extends OrderedShape {

    public static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("qualia", "percentage");

    private final JsonObject settings;

    private PercentageShape(final JsonObject settings) {
        this.settings = settings.deepCopy();
    }

    /** Takes no settings. */
    public static DataResult<Shape> parse(final JsonObject settings) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "shape percentage: takes no settings, not \"" + key + "\"");
        }
        return DataResult.success(new PercentageShape(settings));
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
        return 0;
    }

    @Override
    public int max() {
        return 100;
    }

    @Override
    public double read(final int stored) {
        return stored;
    }

    @Override
    public OptionalInt fromNumber(final double number) {
        return OptionalInt.of(Landing.floorClamp(number, 0, 100));
    }

    @Override
    public OptionalInt fromScore(final double score) {
        return OptionalInt.of(Landing.floorClamp(score * 100.0, 0, 100));
    }

    @Override
    public Component display(final ResourceLocation quale, final int stored) {
        return Component.literal(stored + "%");
    }

    /** A whole number from 0 to 100, written {@code 70}, {@code "70"} or {@code "70%"}. */
    @Override
    public DataResult<Integer> parse(final JsonElement written) {
        JsonElement e = written;
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            final String s = e.getAsString().trim();
            if (s.endsWith("%")) e = new JsonPrimitive(s.substring(0, s.length() - 1));
        }
        final BigDecimal n = Landing.number(e);
        if (n == null) return DataResult.error(() -> "not a percentage: " + written);
        final int whole;
        try {
            whole = n.stripTrailingZeros().intValueExact();
        } catch (final ArithmeticException notWhole) {
            return DataResult.error(() -> "a percentage is a whole number, not " + written);
        }
        if (whole < 0 || whole > 100) return DataResult.error(() -> "a percentage is from 0 to 100, not " + written);
        return DataResult.success(whole);
    }

    @Override
    public JsonElement written(final int stored) {
        return new JsonPrimitive(stored);
    }
}
