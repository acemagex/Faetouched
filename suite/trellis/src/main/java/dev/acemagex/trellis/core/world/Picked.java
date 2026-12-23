package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.Trellis;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What a player is told of the first of two clicks with the gardening tool: where it was, whether it is a plot's corner
 * (or a tile the brush or the trowel starts from), and for how many ticks it waits for the second. An empty place: it
 * waits no more. Only the clicks are the server's word; what is drawn of them is the client's.
 */
public record Picked(Optional<BlockPos> pos, boolean corner, int ticks) implements CustomPacketPayload {

    public static final Type<Picked> TYPE = new Type<>(Trellis.id("picked"));
    static final StreamCodec<ByteBuf, Picked> CODEC = StreamCodec.composite(ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Picked::pos,
            ByteBufCodecs.BOOL, Picked::corner, ByteBufCodecs.VAR_INT, Picked::ticks, Picked::new);
    public static final Picked NOTHING = new Picked(Optional.empty(), false, 0);

    /** Set by the client half; a server never receives one. */
    private static volatile Consumer<Picked> client = p -> {
    };

    public static void onClient(final Consumer<Picked> listener) {
        client = listener;
    }

    static void register(final RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(TYPE, CODEC, (p, ctx) -> client.accept(p));
    }

    @Override
    public Type<Picked> type() {
        return TYPE;
    }
}
