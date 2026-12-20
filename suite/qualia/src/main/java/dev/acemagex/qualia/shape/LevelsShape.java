package dev.acemagex.qualia.shape;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Shape;
import java.util.ArrayList;
import java.util.OptionalInt;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code qualia:levels}: an ordered list of named steps. Stored as the step's position from 1; reads as that position;
 * a score lands on the highest step whose threshold it meets, the thresholds even ({@code (i - 1) / n}) unless the
 * settings write them out.
 */
public final class LevelsShape extends OrderedShape {

    public static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("qualia", "levels");
    private static final Pattern STEP = Pattern.compile("[a-z0-9_]+");

    private final JsonObject settings;
    private final List<String> steps;
    private final List<Integer> namedValues;
    private final double[] thresholds;

    private LevelsShape(final JsonObject settings, final List<String> steps, final double[] thresholds) {
        this.settings = settings.deepCopy();
        this.steps = List.copyOf(steps);
        final List<Integer> named = new ArrayList<>(steps.size());
        for (int i = 1; i <= steps.size(); i++) named.add(i);
        this.namedValues = List.copyOf(named);
        this.thresholds = thresholds;
    }

    /** Reads {@code steps} (at least 2 IDs) and the optional {@code thresholds}. */
    public static DataResult<Shape> parse(final JsonObject settings) {
        final JsonElement s = settings.get("steps");
        if (s == null || !s.isJsonArray()) return DataResult.error(() -> "shape levels: \"steps\" must be a list of step names");
        final List<String> steps = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        for (final JsonElement e : s.getAsJsonArray()) {
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return DataResult.error(() -> "shape levels: each step is a name in quotes, not " + e);
            final String step = e.getAsString();
            if (!STEP.matcher(step).matches()) return DataResult.error(() -> "shape levels: step \"" + step + "\" may hold only a-z, 0-9 and _");
            if (!seen.add(step)) return DataResult.error(() -> "shape levels: step \"" + step + "\" is named twice");
            steps.add(step);
        }
        if (steps.size() < 2) return DataResult.error(() -> "shape levels: at least 2 steps, not " + steps.size());
        final int n = steps.size();
        final double[] thresholds = new double[n];
        final JsonElement t = settings.get("thresholds");
        if (t == null) {
            for (int i = 0; i < n; i++) thresholds[i] = (double) i / n;
        } else {
            if (!t.isJsonArray() || t.getAsJsonArray().size() != n) return DataResult.error(() -> "shape levels: \"thresholds\" must be a list of " + n + " numbers, one per step");
            final JsonArray a = t.getAsJsonArray();
            for (int i = 0; i < n; i++) {
                final JsonElement e = a.get(i);
                if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return DataResult.error(() -> "shape levels: a threshold is a number from 0 to 1, not " + e);
                final double v = e.getAsDouble();
                if (!(v >= 0.0 && v <= 1.0)) return DataResult.error(() -> "shape levels: a threshold is from 0 to 1, not " + v);
                if (i == 0 && v != 0.0) return DataResult.error(() -> "shape levels: the first threshold is 0 (every score reaches the first step), not " + v);
                if (i > 0 && v <= thresholds[i - 1]) return DataResult.error(() -> "shape levels: the thresholds must rise, step by step");
                thresholds[i] = v;
            }
        }
        for (final String key : settings.keySet()) {
            if (!key.equals("type") && !key.equals("steps") && !key.equals("thresholds")) return DataResult.error(() -> "shape levels: unknown setting \"" + key + "\"");
        }
        return DataResult.success(new LevelsShape(settings, steps, thresholds));
    }

    public List<String> steps() {
        return steps;
    }

    @Override
    public List<Integer> namedValues() {
        return namedValues;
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
        return 1;
    }

    @Override
    public int max() {
        return steps.size();
    }

    @Override
    public double read(final int stored) {
        return stored;
    }

    @Override
    public OptionalInt fromNumber(final double number) {
        return OptionalInt.of(Landing.floorClamp(number, 1, steps.size()));
    }

    @Override
    public OptionalInt fromScore(final double score) {
        int step = 1;
        for (int i = 0; i < thresholds.length; i++) {
            if (score + Landing.SNAP >= thresholds[i]) step = i + 1;
        }
        return OptionalInt.of(step);
    }

    @Override
    public Component display(final ResourceLocation quale, final int stored) {
        final String step = steps.get(Math.max(1, Math.min(steps.size(), stored)) - 1);
        return Component.translatableWithFallback("quale." + quale.getNamespace() + "." + quale.getPath().replace('/', '.') + "." + step, step);
    }

    @Override
    public DataResult<Integer> parse(final JsonElement written) {
        if (written != null && written.isJsonPrimitive() && written.getAsJsonPrimitive().isString()) {
            final int i = steps.indexOf(written.getAsString());
            if (i >= 0) return DataResult.success(i + 1);
        }
        return DataResult.error(() -> "not one of the steps " + steps + ": " + written);
    }

    @Override
    public JsonElement written(final int stored) {
        return new JsonPrimitive(steps.get(Math.max(1, Math.min(steps.size(), stored)) - 1));
    }
}
