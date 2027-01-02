package wicketlook;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.HandlerThread;

/**
 * A server's message that is read on the line's own thread and asks there for the player, as Just Enough Structures 1.4.1 does.
 * NeoForge throws while the game has none, and that cuts the line.
 */
record Asked() implements CustomPacketPayload {
    private static final Type<Asked> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("wicketlook", "asked"));
    private static final StreamCodec<ByteBuf, Asked> CODEC = StreamCodec.unit(new Asked());

    /** How often it was read, whom it found, and what it threw. */
    static volatile int read;
    static volatile Player found;
    static volatile Throwable threw;

    /** On both sides: a line knows only what both of its ends know. */
    static void register(IEventBus mod) {
        mod.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().executesOn(HandlerThread.NETWORK).playToClient(TYPE, CODEC, Asked::got));
    }

    private static void got(Asked a, IPayloadContext c) {
        read++;
        try {
            found = c.player();
        } catch (RuntimeException e) {
            threw = e;
            throw e;
        }
    }

    static void forget() {
        read = 0;
        found = null;
        threw = null;
    }

    @Override
    public Type<Asked> type() {
        return TYPE;
    }
}
