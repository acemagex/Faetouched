package dev.acemagex.stint.api.marks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a sheet's marks have taken so far. It fits any plan: marks it says nothing of have taken nothing, and what it says of marks
 * the plan no longer has is passed over, so a plan can change under a half-made piece.
 *
 * @param hits  the good blows on each of the plan's marks, in the plan's order
 * @param dents where a blow went beside them, oldest first
 *
 * <p>Since 0.28.0.
 */
public record MarkState(List<Integer> hits, List<Dent> dents) {

    /** Nothing struck yet. */
    public static final MarkState START = new MarkState(List.of(), List.of());
    /** Dents and marks kept at most. */
    static final int MOST = 64;

    /** @param x where it lies on the sheet while that is flat, in blocks from its middle
     *  @param hits the good blows that have raised it again */
    public record Dent(float x, float z, int hits) {
        static final Codec<Dent> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("x").forGetter(Dent::x),
                Codec.FLOAT.fieldOf("z").forGetter(Dent::z),
                Codec.intRange(0, 100).optionalFieldOf("hits", 0).forGetter(Dent::hits)).apply(i, Dent::new));
        static final StreamCodec<ByteBuf, Dent> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Dent::x, ByteBufCodecs.FLOAT, Dent::z,
                ByteBufCodecs.VAR_INT, Dent::hits, Dent::new);
    }

    public MarkState {
        hits = List.copyOf(hits);
        dents = List.copyOf(dents);
    }

    /** The good blows on one of the plan's marks. */
    public int hits(final int mark) {
        return mark < hits.size() ? hits.get(mark) : 0;
    }

    public static final Codec<MarkState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 100).listOf(0, MOST).optionalFieldOf("hits", List.of()).forGetter(MarkState::hits),
            Dent.CODEC.listOf(0, MOST).optionalFieldOf("dents", List.of()).forGetter(MarkState::dents)).apply(i, MarkState::new));

    public static final StreamCodec<ByteBuf, MarkState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MOST)), MarkState::hits,
            Dent.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), MarkState::dents, MarkState::new);
}
