package dev.acemagex.haftandhelm.wear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.haftandhelm.data.Part;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How worn one part of one tool is, and what mending has left on it.
 *
 * @param wear never below 0, and always a finite number
 * @param lost the share of its metal ground away for good, 0 to {@link #MOST_LOST}: every state begins that much sooner
 * @param marks the repairs to be seen on it, by the mark's name, and how many of each
 */
public record PartWear(double wear, double lost, Map<String, Integer> marks) {

    /** However often a part is ground, this much of it is the most that can be gone. */
    public static final double MOST_LOST = 0.9;
    /** How many kinds of mark a part keeps, and how many of each it counts. */
    private static final int MOST_MARKS = 16;
    private static final int MOST_OF_A_MARK = 99;

    public static final PartWear NONE = new PartWear(0, 0, Map.of());

    public static final Codec<PartWear> CODEC = RecordCodecBuilder.<PartWear>create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("wear", 0.0).forGetter(PartWear::wear),
            Codec.DOUBLE.optionalFieldOf("lost", 0.0).forGetter(PartWear::lost),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("marks", Map.of()).forGetter(PartWear::marks)
    ).apply(i, PartWear::new)).orElse(NONE);

    public static final StreamCodec<ByteBuf, PartWear> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, PartWear::wear,
            ByteBufCodecs.DOUBLE, PartWear::lost,
            ByteBufCodecs.map(n -> new TreeMap<>(), ByteBufCodecs.stringUtf8(64), ByteBufCodecs.VAR_INT, MOST_MARKS), PartWear::marks,
            PartWear::new);

    public PartWear {
        if (!(wear > 0) || Double.isInfinite(wear)) wear = 0;
        lost = lost > 0 ? Math.min(lost, MOST_LOST) : 0;
        final Map<String, Integer> kept = new TreeMap<>();
        marks.forEach((id, n) -> {
            if (n > 0 && id.length() <= 64 && kept.size() < MOST_MARKS) kept.put(id, Math.min(n, MOST_OF_A_MARK));
        });
        marks = Collections.unmodifiableMap(kept);
    }

    /** What a wear written in a part file comes to on this part, which has less metal than a new one. */
    public double of(final double wearInFile) {
        return wearInFile * (1 - lost);
    }

    /** Which of its kind's states it is in: the last one begun. */
    public int index(final Part kind) {
        int i = kind.states().size() - 1;
        while (i > 0 && wear < of(kind.states().get(i).from())) i--;
        return i;
    }

    public PartWear wornTo(final double now) {
        return new PartWear(now, lost, marks);
    }

    /** This with that share more of its metal gone, but never past what its kind can lose. */
    public PartWear losing(final double share, final double canLose) {
        return new PartWear(wear, Math.max(lost, Math.min(lost + share, canLose)), marks);
    }

    public PartWear marked(final String mark) {
        final Map<String, Integer> next = new TreeMap<>(marks);
        next.merge(mark, 1, Integer::sum);
        return new PartWear(wear, lost, next);
    }
}
