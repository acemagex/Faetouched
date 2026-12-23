package dev.acemagex.haftandhelm.wear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How worn one part of one tool is. Never below 0, and always a finite number. */
public record PartWear(double wear) {

    public static final PartWear NONE = new PartWear(0);

    public static final Codec<PartWear> CODEC = RecordCodecBuilder.<PartWear>create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("wear", 0.0).forGetter(PartWear::wear)
    ).apply(i, PartWear::new)).orElse(NONE);

    public static final StreamCodec<ByteBuf, PartWear> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, PartWear::wear,
            PartWear::new);

    public PartWear {
        if (!(wear > 0) || Double.isInfinite(wear)) wear = 0;
    }
}
