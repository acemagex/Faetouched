package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Defs;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** Sent forms more than one channel uses, in a class that loads none of them. */
final class Wire {

    private Wire() {
    }

    static final StreamCodec<ByteBuf, List<ResourceLocation>> IDS = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list());
    static final StreamCodec<ByteBuf, Defs.Things> THINGS = StreamCodec.composite(IDS, Defs.Things::ids,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Defs.Things::tag, Defs.Things::new);

    static <T> StreamCodec<ByteBuf, SortedMap<ResourceLocation, T>> byId(final StreamCodec<ByteBuf, T> of) {
        return ByteBufCodecs.<ByteBuf, ResourceLocation, T, SortedMap<ResourceLocation, T>>map(n -> new TreeMap<>(), ResourceLocation.STREAM_CODEC, of);
    }
}
