package dev.acemagex.dwindle.net;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.rules.Num;
import dev.acemagex.dwindle.rules.Numbers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The server's numbers of taste, whole, to one player: as they join, and at each change. */
public record NumbersMessage(Numbers numbers) implements CustomPacketPayload {

    public static final Type<NumbersMessage> TYPE = new Type<>(Dwindle.id("numbers"));

    static final StreamCodec<RegistryFriendlyByteBuf, NumbersMessage> CODEC = StreamCodec.of((b, m) -> {
        for (final double v : m.numbers().values()) b.writeDouble(v);
        b.writeBoolean(m.numbers().staysAfterDeath());
    }, b -> {
        final double[] values = new double[Num.values().length];
        for (int i = 0; i < values.length; i++) values[i] = b.readDouble();
        return new NumbersMessage(Numbers.of(values, b.readBoolean()));
    });

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (m, context) -> Settings.told(m.numbers()));
    }

    @Override
    public Type<NumbersMessage> type() {
        return TYPE;
    }
}
