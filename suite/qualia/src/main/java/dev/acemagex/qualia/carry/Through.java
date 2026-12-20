package dev.acemagex.qualia.carry;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Shape;
import java.util.Arrays;
import java.util.OptionalInt;

/**
 * A carry rule's change to a reading, on the shape's reading as a number, landed back with the shape's way back from
 * a number (rounding down, then {@link Shape#land}). Written {@code {"offset": -5}} or {@code {"points": [[0, 0], [100, 80]]}}.
 */
public sealed interface Through permits Through.Offset, Through.Points {

    /** The number the reading becomes. */
    double map(double reading);

    /** A stored value through this change, landed; the value unchanged when the shape has no way back from a number. */
    default int apply(final Shape shape, final int stored) {
        final OptionalInt back = shape.fromNumber(map(shape.read(stored)));
        return back.isPresent() ? shape.land(back.getAsInt()) : stored;
    }

    /** Adds a number to the reading. */
    record Offset(double offset) implements Through {
        @Override
        public double map(final double reading) {
            return reading + offset;
        }
    }

    /**
     * Straight lines between points, flat beyond the first and the last.
     *
     * @param xs the readings, strictly rising
     * @param ys what each becomes
     */
    record Points(double[] xs, double[] ys) implements Through {
        public Points {
            if (xs.length != ys.length || xs.length < 2) throw new IllegalArgumentException("points: two or more, each [x, y]");
            for (int i = 1; i < xs.length; i++) if (!(xs[i] > xs[i - 1])) throw new IllegalArgumentException("points: x must rise strictly");
            xs = xs.clone();
            ys = ys.clone();
        }

        @Override
        public double map(final double reading) {
            if (reading <= xs[0]) return ys[0];
            final int last = xs.length - 1;
            if (reading >= xs[last]) return ys[last];
            int i = 1;
            while (reading > xs[i]) i++;
            final double t = (reading - xs[i - 1]) / (xs[i] - xs[i - 1]);
            return ys[i - 1] + t * (ys[i] - ys[i - 1]);
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof Points p && Arrays.equals(xs, p.xs) && Arrays.equals(ys, p.ys);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(xs) + Arrays.hashCode(ys);
        }

        @Override
        public String toString() {
            return "Points[xs=" + Arrays.toString(xs) + ", ys=" + Arrays.toString(ys) + "]";
        }
    }

    /** Reads {@code through} as a carry file writes it. */
    static DataResult<Through> read(final JsonElement json) {
        if (json == null || !json.isJsonObject()) return DataResult.error(() -> "\"through\" is {\"offset\": n} or {\"points\": [[x, y], ...]}");
        final JsonObject o = json.getAsJsonObject();
        if (o.size() != 1 || !(o.has("offset") || o.has("points"))) return DataResult.error(() -> "\"through\" has one key, \"offset\" or \"points\", not " + o);
        if (o.has("offset")) {
            final JsonElement n = o.get("offset");
            if (!n.isJsonPrimitive() || !n.getAsJsonPrimitive().isNumber() || !Double.isFinite(n.getAsDouble())) return DataResult.error(() -> "\"through\": \"offset\" is a number, not " + n);
            return DataResult.success(new Offset(n.getAsDouble()));
        }
        final JsonElement p = o.get("points");
        if (!p.isJsonArray() || p.getAsJsonArray().size() < 2) return DataResult.error(() -> "\"through\": \"points\" is a list of two or more [x, y]");
        final int n = p.getAsJsonArray().size();
        final double[] xs = new double[n];
        final double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            final JsonElement e = p.getAsJsonArray().get(i);
            final int at = i;
            if (!e.isJsonArray() || e.getAsJsonArray().size() != 2 || !isNumber(e.getAsJsonArray().get(0)) || !isNumber(e.getAsJsonArray().get(1))) {
                return DataResult.error(() -> "\"through\": points[" + at + "] is [x, y], two numbers, not " + e);
            }
            xs[i] = e.getAsJsonArray().get(0).getAsDouble();
            ys[i] = e.getAsJsonArray().get(1).getAsDouble();
            if (i > 0 && !(xs[i] > xs[i - 1])) return DataResult.error(() -> "\"through\": points[" + at + "]'s x must be above the one before");
        }
        return DataResult.success(new Points(xs, ys));
    }

    private static boolean isNumber(final JsonElement e) {
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && Double.isFinite(e.getAsDouble());
    }
}
