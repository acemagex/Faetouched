package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.Cantrip;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** What a player does at a workstation besides moving stacks. {@code container}: the menu it is asked of, so one that comes late does
 *  nothing to the next. */
public record StationRequest(int container, Act act, Optional<ResourceLocation> spell) implements CustomPacketPayload {

    /** {@code CHOOSE}: cut the raw gem into this spell. {@code ATTUNE}: the staff on the bench is mine. {@code TRADE}: the two staves change places. */
    public enum Act { CHOOSE, ATTUNE, TRADE }

    public static final Type<StationRequest> TYPE = new Type<>(Cantrip.id("station"));
    public static final StreamCodec<ByteBuf, StationRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StationRequest::container, ByteBufCodecs.VAR_INT.map(i -> {
        if (i < 0 || i >= Act.values().length) throw new DecoderException("Cantrip: no " + i + " to do at a workstation");
        return Act.values()[i];
    }, Act::ordinal), StationRequest::act, ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), StationRequest::spell, StationRequest::new);

    @Override
    public Type<StationRequest> type() {
        return TYPE;
    }
}
