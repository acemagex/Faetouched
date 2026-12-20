package dev.acemagex.stint.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * A step type's (or a live mechanic's) state as stored in a record: its codec, its format number, the value a step
 * starts with, and a migration from each older format to the next, as Heddle's {@code PlayerData} keeps a value. The
 * record stores {@code { format: <n>, value: <codec> }}; a value saved in an older format is lifted step by step; one
 * with a step missing, or newer than this version knows, keeps its record unreadable (kept in the file, skipped).
 */
public final class StepFormat<T> {

    private final Codec<T> codec;
    private final int format;
    private final Supplier<T> initial;
    private final Map<Integer, UnaryOperator<Dynamic<?>>> migrations;

    private StepFormat(final Codec<T> codec, final int format, final Supplier<T> initial, final Map<Integer, UnaryOperator<Dynamic<?>>> migrations) {
        this.codec = Objects.requireNonNull(codec, "codec");
        if (format < 1) throw new IllegalArgumentException("a format is 1 or more, not " + format);
        this.format = format;
        this.initial = Objects.requireNonNull(initial, "initial");
        this.migrations = Map.copyOf(migrations);
    }

    /** Format 1, no migrations. */
    public static <T> StepFormat<T> of(final Codec<T> codec, final Supplier<T> initial) {
        return new StepFormat<>(codec, 1, initial, Map.of());
    }

    /** The format values are saved in now. */
    public StepFormat<T> format(final int n) {
        return new StepFormat<>(codec, n, initial, migrations);
    }

    /** Lifts a value saved in format {@code from} to {@code from + 1}, working on its saved form. */
    public StepFormat<T> migrate(final int from, final UnaryOperator<Dynamic<?>> step) {
        if (from < 1) throw new IllegalArgumentException("a migration starts at format 1 or more, not " + from);
        final Map<Integer, UnaryOperator<Dynamic<?>>> m = new TreeMap<>(migrations);
        m.put(from, Objects.requireNonNull(step, "step"));
        return new StepFormat<>(codec, format, initial, m);
    }

    public Codec<T> codec() {
        return codec;
    }

    public int format() {
        return format;
    }

    /** A fresh first value. */
    public T initial() {
        return Objects.requireNonNull(initial.get(), "a step state's first value");
    }

    /** The migration from {@code from} to {@code from + 1}, or null when there is none. */
    public UnaryOperator<Dynamic<?>> migration(final int from) {
        return migrations.get(from);
    }
}
