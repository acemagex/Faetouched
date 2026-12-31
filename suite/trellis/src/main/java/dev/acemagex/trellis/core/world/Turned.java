package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.Trellis;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The mouse wheel turned by a sneaking player with the gardening tool in their main hand: so many modes on, or back below nought. */
public record Turned(int steps) implements CustomPacketPayload {

    public static final Type<Turned> TYPE = new Type<>(Trellis.id("turned"));
    static final StreamCodec<ByteBuf, Turned> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Turned::steps, Turned::new);

    static void register(final RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) GardeningTool.turned(player, p.steps());
        });
    }

    @Override
    public Type<Turned> type() {
        return TYPE;
    }
}
