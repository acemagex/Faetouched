package dev.acemagex.nock.arrow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.nock.rules.Flight;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What an arrow is made of and how crookedly ({@code nock:made}): the items by their IDs, so that an arrow outlives an item that is taken out of
 * the game, and what they do is read anew at each shot.
 *
 * @param crooked how it was made: {@link Flight#TRUE} to {@link Flight#CROOKED}
 */
public record Made(ResourceLocation head, ResourceLocation wood, ResourceLocation feathers, int crooked) {

    public static final Codec<Made> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("head").forGetter(Made::head),
            ResourceLocation.CODEC.fieldOf("wood").forGetter(Made::wood),
            ResourceLocation.CODEC.fieldOf("feathers").forGetter(Made::feathers),
            Codec.intRange(Flight.TRUE, Flight.CROOKED).optionalFieldOf("crooked", Flight.TRUE).forGetter(Made::crooked)).apply(i, Made::new));

    public static final StreamCodec<ByteBuf, Made> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Made::head,
            ResourceLocation.STREAM_CODEC, Made::wood,
            ResourceLocation.STREAM_CODEC, Made::feathers,
            ByteBufCodecs.VAR_INT, Made::crooked, Made::new);
}
