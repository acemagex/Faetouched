package dev.acemagex.handandhearth.board;

import dev.acemagex.handandhearth.HandAndHearth;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** {@code handandhearth:served}, server to client: the station a board serves, outlined for a moment to whoever set the board up or picked from it. */
public record Served(BlockPos station) implements CustomPacketPayload {

    /** The network form's version; raise it whenever the form changes. */
    private static final String FORMAT = "1";
    public static final Type<Served> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HandAndHearth.MOD_ID, "served"));
    private static final StreamCodec<ByteBuf, Served> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Served::station, Served::new);

    /** The client's half. */
    public static volatile Consumer<BlockPos> shown = station -> { };

    public static void register(final RegisterPayloadHandlersEvent e) {
        e.registrar(FORMAT).playToClient(TYPE, STREAM_CODEC, (m, c) -> shown.accept(m.station()));
    }

    @Override
    public Type<Served> type() {
        return TYPE;
    }
}
