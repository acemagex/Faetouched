package dev.acemagex.stint.table;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A side done since the piece was set on its table, drawn on it from then on: its lines as their file has them, each x, y, x, y, ...
 *
 * @param lines each line's points, in blocks from the middle of the side's part
 */
public record Finished(int side, List<List<Double>> lines, int colour, float width) {
    public static final Codec<Finished> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, Lie.COUNT).fieldOf("side").forGetter(Finished::side),
            Codec.DOUBLE.listOf().listOf().fieldOf("lines").forGetter(Finished::lines),
            Codec.INT.fieldOf("colour").forGetter(Finished::colour),
            Codec.FLOAT.fieldOf("width").forGetter(Finished::width)).apply(i, Finished::new));

    public Finished {
        lines = lines.stream().map(List::copyOf).toList();
    }
}
