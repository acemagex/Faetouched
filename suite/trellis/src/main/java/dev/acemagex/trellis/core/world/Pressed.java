package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.Trellis;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * A gardener's press of the use button on their garden with the gardening tool, sent once it is known what it was: let go
 * soon, or {@code held}. In place of the game's own click, which goes out as the button comes down.
 */
public record Pressed(BlockPos pos, boolean held) implements CustomPacketPayload {

    public static final Type<Pressed> TYPE = new Type<>(Trellis.id("pressed"));
    static final StreamCodec<ByteBuf, Pressed> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Pressed::pos, ByteBufCodecs.BOOL, Pressed::held, Pressed::new);

    static void register(final RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(TYPE, CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) GardeningTool.pressed(player, p);
        });
    }

    @Override
    public Type<Pressed> type() {
        return TYPE;
    }
}
