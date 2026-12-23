package dev.acemagex.qualia.gas;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.qualia.api.GasGrade;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A grade: for each quale that is not at its default, its stored value in steps of 1/{@value #STEPS}. The step is small
 * enough that a cloud keeps its mean and a long stream its value (GradesTest runs both): one layer that joins seven moves
 * nothing under 4 steps, so each cell of a stream may stay that much behind the one before. Every grade comes out of one
 * weak table, so equal ones are one object.
 */
final class Grade implements GasGrade {

    static final int STEPS = 4096;
    /**
     * What a cell shows is its figure rounded down, after this much is added: a cloud whose mean is exactly 40 holds figures
     * a hair to both sides of it, and rounded down alone every other cell would show 39.
     */
    private static final int LIFT = STEPS / 16;
    private static final int FORMAT = 1;
    private static final Interner<Grade> ALL = Interners.newWeakInterner();

    static final Codec<GasGrade> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
                    Codec.INT.fieldOf("format").forGetter(Saved::format),
                    Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).fieldOf("figures").forGetter(Saved::figures)).apply(i, Saved::new))
            .flatXmap(Grade::read, g -> DataResult.success(new Saved(FORMAT, ((Grade) g).figures)));

    private record Saved(int format, Map<ResourceLocation, Long> figures) {
    }

    private final TreeMap<ResourceLocation, Long> figures;
    private final int hash;

    private Grade(final TreeMap<ResourceLocation, Long> figures) {
        this.figures = figures;
        this.hash = figures.hashCode();
    }

    /** The one grade with these figures, in {@link QualeSet#ORDER}, or null (plain gas) for none. The map is the grade's from here on. */
    @Nullable
    static Grade of(final TreeMap<ResourceLocation, Long> figures) {
        return figures.isEmpty() ? null : ALL.intern(new Grade(figures));
    }

    private static DataResult<GasGrade> read(final Saved s) {
        if (s.format() != FORMAT) return DataResult.error(() -> "a gas grade of format " + s.format() + ", and this version of Qualia reads format " + FORMAT);
        if (s.figures().isEmpty()) return DataResult.error(() -> "a gas grade with no figures");
        for (final Map.Entry<ResourceLocation, Long> e : s.figures().entrySet()) {
            if (shown(e.getValue()) != (int) shown(e.getValue())) return DataResult.error(() -> e.getKey() + ": " + e.getValue() + " is no figure of a gas grade");
        }
        final TreeMap<ResourceLocation, Long> figures = new TreeMap<>(QualeSet.ORDER);
        figures.putAll(s.figures());
        return DataResult.success(of(figures));
    }

    /** The stored value that a figure shows, before the shape has held it to its bounds. */
    static long shown(final long figure) {
        return Math.floorDiv(figure + LIFT, STEPS);
    }

    /** The figures; not to be changed. */
    static Map<ResourceLocation, Long> figures(@Nullable final GasGrade grade) {
        return grade == null ? Map.of() : ((Grade) grade).figures;
    }

    @Override
    public boolean equals(final Object o) {
        return o == this || o instanceof Grade g && hash == g.hash && figures.equals(g.figures);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "GasGrade" + figures;
    }
}
