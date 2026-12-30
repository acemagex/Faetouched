package net.faetouched.fixes.fix.flight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The server's numbers, whole, to one player: as they join, and at each change. */
public record FlightMessage(FlightNumbers numbers) implements CustomPacketPayload {

    public static final Type<FlightMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("faetouched_fixes", "flight"));

    static final StreamCodec<ByteBuf, FlightMessage> CODEC = StreamCodec.of((b, m) -> {
        for (double v : m.numbers().values()) b.writeDouble(v);
    }, b -> {
        final double[] values = new double[FlightNumber.values().length];
        for (int i = 0; i < values.length; i++) values[i] = b.readDouble();
        return new FlightMessage(FlightNumbers.of(values));
    });

    /** Optional, so that whoever doesn't have the mod can still join, and the mod's owner can join a server without it. */
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, (m, context) -> FlightSettings.told(m.numbers()));
    }

    @Override
    public Type<FlightMessage> type() {
        return TYPE;
    }
}
