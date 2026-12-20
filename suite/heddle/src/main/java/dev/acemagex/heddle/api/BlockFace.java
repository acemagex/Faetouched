package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;

/**
 * One face of a block: the block and the side it faces. A plain value, equal by content, its position kept immutable;
 * the unit of a face-set outline ({@code api.client.FaceOutline}, the veins' wireframe, B-185).
 *
 * <p>Since 0.15.0.
 */
public record BlockFace(BlockPos pos, Direction face) {

    public BlockFace {
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(face, "face");
    }

    /** Stored {@code { "pos": [x, y, z], "face": "up" }} (since 0.16.0). */
    public static final Codec<BlockFace> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(BlockFace::pos),
            Direction.CODEC.fieldOf("face").forGetter(BlockFace::face)).apply(i, BlockFace::new));

    /** Sent as the position and a face byte (since 0.16.0). */
    public static final StreamCodec<ByteBuf, BlockFace> STREAM_CODEC = StreamCodec.of((b, f) -> {
        BlockPos.STREAM_CODEC.encode(b, f.pos);
        b.writeByte(f.face.get3DDataValue());
    }, b -> {
        final BlockPos pos = BlockPos.STREAM_CODEC.decode(b);
        final int face = b.readByte();
        if (face < 0 || face > 5) throw new IllegalArgumentException("a block face is 0 to 5, not " + face);
        return new BlockFace(pos, Direction.from3DDataValue(face));
    });
}
