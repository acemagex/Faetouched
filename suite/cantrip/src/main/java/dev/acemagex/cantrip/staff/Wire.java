package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Defs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** Sent forms more than one channel uses, in a class that loads none of them. */
final class Wire {

    private Wire() {
    }

    static final StreamCodec<ByteBuf, Defs.Things> THINGS = StreamCodec.composite(ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Defs.Things::ids,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Defs.Things::tag, Defs.Things::new);
}
