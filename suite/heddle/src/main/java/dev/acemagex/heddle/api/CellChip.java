package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.Direction;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;

/**
 * One chip a client's step half decided during a held stroke on a grid of cells (suite/heddle/docs/scenes-picking-and-effects.md): a
 * cell of the stroke's grid (its index), the face it was taken by in the grid's own frame (not turned into the world),
 * and a byte for the caller's own use (Heddle's test handler: which way an even-sized cube leans). The server never
 * trusts it: the step's handler replays it against its own grid ({@link CellReplay}). Stored
 * {@code { "cell", "face", "tag"?: 0 }}; sent as a var-int, a face byte and a tag byte.
 *
 * <p>Since 0.13.0.
 */
public record CellChip(int cell, Direction face, int tag) {

    public CellChip {
        if (cell < 0 || cell >= CellGrid.MAX_CELLS) throw new IllegalArgumentException("a chip's cell is 0 to " + (CellGrid.MAX_CELLS - 1) + ", not " + cell);
        Objects.requireNonNull(face, "face");
        if (tag < 0 || tag > 255) throw new IllegalArgumentException("a chip's tag is 0 to 255, not " + tag);
    }

    public static final Codec<CellChip> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("cell").forGetter(CellChip::cell),
            Direction.CODEC.fieldOf("face").forGetter(CellChip::face),
            Codec.INT.optionalFieldOf("tag", 0).forGetter(CellChip::tag)).apply(i, CellChip::new)));

    public static final StreamCodec<ByteBuf, CellChip> STREAM_CODEC = StreamCodec.of((b, c) -> {
        VarInt.write(b, c.cell);
        b.writeByte(c.face.get3DDataValue());
        b.writeByte(c.tag);
    }, b -> {
        final int cell = VarInt.read(b);
        final int face = b.readByte();
        if (face < 0 || face > 5) throw new IllegalArgumentException("a chip's face is 0 to 5, not " + face);
        return new CellChip(cell, Direction.from3DDataValue(face), b.readUnsignedByte());
    });
}
