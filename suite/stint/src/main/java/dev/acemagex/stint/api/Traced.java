package dev.acemagex.stint.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;

/**
 * What of a {@code stint:trace}'s paths is traced, apart from where they lie (since 0.30.0). A mod that keeps a half-done
 * line on a piece of its own takes it from {@link StepView#traced()} and gives it back through {@link TracePathSource#traced};
 * the line then goes on where it was left, at another place too.
 *
 * @param stretches what is covered
 * @param samples   the samples counted so far, by which the accuracy goes
 * @param on        those of them that kept to the paths
 */
public record Traced(List<Stretch> stretches, int samples, int on) {

    /** One covered part of a path, in blocks along it from its first point. {@code path} counts from 0, as the source gives them. */
    public record Stretch(int path, double from, double to) {
        public Stretch {
            if (path < 0 || !(from >= 0) || !(to >= from) || Double.isInfinite(to)) throw new IllegalArgumentException("a stretch of path " + path + " from " + from + " to " + to);
        }
    }

    public static final Traced NONE = new Traced(List.of(), 0, 0);

    /** For a mod's own saves. A stretch is written as three numbers in one list. */
    public static final Codec<Traced> CODEC = Written.CODEC.comapFlatMap(Written::read, Written::of);

    public Traced {
        stretches = List.copyOf(stretches);
        if (on < 0 || samples < on || on == 0 && !stretches.isEmpty()) throw new IllegalArgumentException(stretches.size() + " stretches from " + on + " of " + samples + " samples");
    }

    /** Whether nothing of the paths is covered. */
    public boolean isNone() {
        return stretches.isEmpty();
    }

    private record Written(List<Double> stretches, int samples, int on) {
        static final Codec<Written> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.listOf().optionalFieldOf("stretches", List.of()).forGetter(Written::stretches),
                Codec.INT.optionalFieldOf("samples", 0).forGetter(Written::samples),
                Codec.INT.optionalFieldOf("on", 0).forGetter(Written::on)).apply(i, Written::new));

        static Written of(final Traced t) {
            final List<Double> all = new ArrayList<>();
            for (final Stretch s : t.stretches()) all.addAll(List.of((double) s.path(), s.from(), s.to()));
            return new Written(all, t.samples(), t.on());
        }

        DataResult<Traced> read() {
            if (stretches.size() % 3 != 0) return DataResult.error(() -> "a traced stretch is three numbers, and here are " + stretches.size());
            try {
                final List<Stretch> all = new ArrayList<>();
                for (int k = 0; k < stretches.size(); k += 3) all.add(new Stretch(stretches.get(k).intValue(), stretches.get(k + 1), stretches.get(k + 2)));
                return DataResult.success(new Traced(all, samples, on));
            } catch (final IllegalArgumentException ex) {
                return DataResult.error(ex::getMessage);
            }
        }
    }
}
