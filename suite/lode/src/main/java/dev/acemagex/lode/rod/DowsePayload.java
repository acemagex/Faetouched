package dev.acemagex.lode.rod;

import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * {@code lode:dowse}, server to client (B-173): what the rod the player holds is drawn to, sent only when it changes. The
 * client keeps it in {@link DowseState} and turns the rods toward it every frame, closing them as the player nears it
 * ({@link RodAim#closing}, B-191) and easing between it and the second vein near a tie ({@link RodAim#weight}, B-193).
 *
 * @param target   the vein's centre block, or empty for none
 * @param over     the player's feet stand over that vein, by the rod file's {@code over}: the server's answer
 * @param overCols the rod file's {@code over}: within this many columns of the centre the rods are fully crossed
 * @param close    the rod file's {@code close}: over how many blocks across, outside that, they close (0: at once)
 * @param second   the nearest other drawing vein's centre block, or empty for none
 * @param blend    the rod file's {@code blend}: within how many blocks of a tie in distance the rods point between the two
 */
public record DowsePayload(Optional<BlockPos> target, boolean over, int overCols, int close, Optional<BlockPos> second,
                           int blend) implements CustomPacketPayload {

    /** The network form's version; raise it whenever the stream codec changes (2: B-191; 3: second and blend, B-193). */
    public static final String NETWORK_FORMAT = "3";
    public static final Type<DowsePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("lode", "dowse"));
    public static final StreamCodec<ByteBuf, DowsePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), DowsePayload::target,
            ByteBufCodecs.BOOL, DowsePayload::over,
            ByteBufCodecs.VAR_INT, DowsePayload::overCols,
            ByteBufCodecs.VAR_INT, DowsePayload::close,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), DowsePayload::second,
            ByteBufCodecs.VAR_INT, DowsePayload::blend,
            DowsePayload::new);

    /** The answer with the rod file's {@code over}, {@code close} and {@code blend}. */
    public static DowsePayload of(final Dowsing.Choice c, final int overCols, final int close, final int blend) {
        return new DowsePayload(Optional.ofNullable(c.target()), c.over(), overCols, close, Optional.ofNullable(c.second()), blend);
    }

    /** An answer with no rod file behind it (none: nothing to close toward or ease between). */
    public static DowsePayload of(final Dowsing.Choice c) {
        return of(c, 0, 0, 0);
    }

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar(NETWORK_FORMAT).playToClient(TYPE, STREAM_CODEC, (payload, context) -> handle(payload));
    }

    /** What the client does with one (B-180: named, so the server's test can hand it a decoded payload as the client is). */
    public static void handle(final DowsePayload payload) {
        DowseState.set(new DowseState.Snapshot(payload.target().orElse(null), payload.over(), payload.overCols(),
                payload.close(), payload.second().orElse(null), payload.blend()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
