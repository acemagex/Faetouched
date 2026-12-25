package dev.acemagex.heddle.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.effect.Reading.Refused;
import java.util.Arrays;
import java.util.Set;

/**
 * A value that changes over a sprite's life, or over a layer's length. Worked out once into a table when the file is read,
 * so asking costs a lookup, whatever the curve was. Written as one number; as values evenly spaced, {@code [0, 1, 0]};
 * or as {@code {"points": [[0, 0], [0.2, 1], [1, 0]], "ease": "out_cubic"}}. Internal.
 */
public final class EffectCurve {

    static final int STEPS = 32;
    static final int MAX_POINTS = 16;

    private final float[] table;
    private final float most;

    private EffectCurve(final float[] table) {
        this.table = table;
        float m = table[0];
        for (final float v : table) m = Math.max(m, v);
        this.most = m;
    }

    public static EffectCurve level(final float value) {
        final float[] t = new float[STEPS + 1];
        Arrays.fill(t, value);
        return new EffectCurve(t);
    }

    /** The value at a share of the way, 0 to 1. */
    public float at(final float share) {
        final float x = Math.max(0, Math.min(1, share)) * STEPS;
        final int i = Math.min(STEPS - 1, (int) x);
        return table[i] + (table[i + 1] - table[i]) * (x - i);
    }

    /** The highest it comes to. */
    public float most() {
        return most;
    }

    /** The mean of its square over the whole way: how much of the screen a sprite of this size covers, on average. */
    public float meanSquare() {
        float sum = 0;
        for (final float v : table) sum += v * v;
        return sum / table.length;
    }

    static EffectCurve read(final JsonObject o, final String key, final EffectCurve usual, final float min, final float max) {
        if (!o.has(key)) return usual;
        final JsonElement json = o.get(key);
        if (json instanceof JsonArray a) {
            if (a.size() < 2 || a.size() > MAX_POINTS) throw new Refused(key + " as a list has 2 to " + MAX_POINTS + " values, not " + a.size());
            final float[] times = new float[a.size()];
            final float[] values = new float[a.size()];
            for (int i = 0; i < values.length; i++) {
                times[i] = i / (float) (values.length - 1);
                values[i] = Reading.number(a.get(i), key, min, max);
            }
            return through(times, values, Ease.LINEAR);
        }
        if (!(json instanceof JsonObject)) return level(Reading.number(json, key, min, max));
        final JsonObject c = Reading.object(json, key, Set.of("points", "ease"));
        if (!(c.get("points") instanceof JsonArray points) || points.size() < 2 || points.size() > MAX_POINTS) {
            throw new Refused(key + "'s points are 2 to " + MAX_POINTS + " pairs: [[0, 0], [1, 1]]");
        }
        final float[] times = new float[points.size()];
        final float[] values = new float[points.size()];
        for (int i = 0; i < times.length; i++) {
            if (!(points.get(i) instanceof JsonArray p) || p.size() != 2) throw new Refused(key + "'s point " + (i + 1) + " is a pair, [when, value]");
            times[i] = Reading.number(p.get(0), key + "'s point " + (i + 1) + " when", 0, 1);
            values[i] = Reading.number(p.get(1), key, min, max);
            if (i > 0 && times[i] <= times[i - 1]) throw new Refused(key + "'s points are in order of time: point " + (i + 1) + " is not after the one before");
        }
        return through(times, values, Reading.word(c, "ease", Ease.LINEAR, Ease.values()));
    }

    private static EffectCurve through(final float[] times, final float[] values, final Ease ease) {
        final float[] t = new float[STEPS + 1];
        int next = 0;
        for (int i = 0; i <= STEPS; i++) {
            final float x = i / (float) STEPS;
            while (next < times.length && times[next] < x) next++;
            if (next == 0) {
                t[i] = values[0];
            } else if (next == times.length) {
                t[i] = values[next - 1];
            } else {
                final double way = (x - times[next - 1]) / (times[next] - times[next - 1]);
                t[i] = (float) (values[next - 1] + (values[next] - values[next - 1]) * ease.apply(way));
            }
        }
        return new EffectCurve(t);
    }
}
