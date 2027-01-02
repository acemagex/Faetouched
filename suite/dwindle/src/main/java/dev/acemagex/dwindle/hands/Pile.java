package dev.acemagex.dwindle.hands;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.dwindle.cells.Kind;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** So many tiny blocks of one {@linkplain Kind kind}, off the world (docs/tiny-hands.md). */
public record Pile(Kind kind, int count) {

    /** More than anybody can take up by hand, and two of them together are still a number. */
    static final int MOST = 1 << 30;

    static final Codec<Pile> SAVED = RecordCodecBuilder.create(i -> i.group(
            Kind.SAVED.forGetter(Pile::kind),
            Codec.intRange(1, MOST).fieldOf("count").forGetter(Pile::count)).apply(i, Pile::new));
    static final StreamCodec<ByteBuf, Pile> SENT = StreamCodec.composite(Kind.SENT, Pile::kind, ByteBufCodecs.VAR_INT, Pile::count, Pile::new);

    boolean fits(final int more) {
        return more <= MOST - count;
    }

    Pile plus(final int more) {
        return new Pile(kind, count + more);
    }
}
