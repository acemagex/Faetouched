package dev.acemagex.qualia.value;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.qualia.quale.QualeSet;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The value of Qualia's one data component, {@code qualia:values}: quale ID to stored whole number, sorted by the ID as
 * text, immutable, compared by content. Only Qualia writes it, and never holds an empty one on a stack.
 *
 * <p>Saved as {@code {format: 1, values: {"mypack:purity": 70}}}: the format number sits inside the component, so a
 * plain stack (no component) pays nothing for it. Sent as the count and the pairs; the network form is versioned by the
 * {@code qualia:format} payload, which NeoForge compares at login.
 */
public final class QualiaValues {

    /** The saved form's format: read and written. */
    public static final int FORMAT = 1;
    public static final QualiaValues EMPTY = new QualiaValues(new TreeMap<>(QualeSet.ORDER));

    private static final Codec<Map<ResourceLocation, Integer>> MAP_CODEC = Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT);

    /** The saved form. A format newer than {@link #FORMAT} is an error naming it. */
    public static final Codec<QualiaValues> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
                    Codec.INT.fieldOf("format").forGetter(Saved::format),
                    MAP_CODEC.fieldOf("values").forGetter(Saved::values))
            .apply(i, Saved::new))
            .flatXmap(QualiaValues::fromSaved, v -> DataResult.success(new Saved(FORMAT, v.map)));

    /** The network form: the count, then each ID and its value. */
    public static final StreamCodec<ByteBuf, QualiaValues> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(n -> new TreeMap<>(QualeSet.ORDER), ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT), v -> v.map, QualiaValues::new);

    private final SortedMap<ResourceLocation, Integer> map;

    private QualiaValues(final Map<ResourceLocation, Integer> values) {
        final TreeMap<ResourceLocation, Integer> m = new TreeMap<>(QualeSet.ORDER);
        m.putAll(values);
        this.map = Collections.unmodifiableSortedMap(m);
    }

    public static QualiaValues of(final Map<ResourceLocation, Integer> values) {
        return values.isEmpty() ? EMPTY : new QualiaValues(values);
    }

    private static DataResult<QualiaValues> fromSaved(final Saved s) {
        if (s.format() > FORMAT) return DataResult.error(() -> "qualia:values format " + s.format() + " is newer than this version of Qualia reads (format " + FORMAT + "): it was saved by a newer Qualia");
        if (s.format() < 1) return DataResult.error(() -> "qualia:values format " + s.format() + " is not a format");
        return DataResult.success(of(s.values()));
    }

    /** The entries, sorted; unmodifiable. */
    public SortedMap<ResourceLocation, Integer> map() {
        return map;
    }

    public boolean isEmpty() {
        return map.isEmpty();
    }

    /** Whether an entity's attachment holding these values is saved with it: never when empty (B-114 put it here to be tested). */
    public static boolean saved(final QualiaValues values) {
        return !values.isEmpty();
    }

    public Integer get(final ResourceLocation quale) {
        return map.get(quale);
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof QualiaValues other && map.equals(other.map);
    }

    @Override
    public int hashCode() {
        return map.hashCode();
    }

    @Override
    public String toString() {
        return "QualiaValues" + map;
    }

    private record Saved(int format, Map<ResourceLocation, Integer> values) {
    }
}
