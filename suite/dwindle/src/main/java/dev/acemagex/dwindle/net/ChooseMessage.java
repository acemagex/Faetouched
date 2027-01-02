package dev.acemagex.dwindle.net;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.hands.Hands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The wheel was turned over the pouch in the hand, to the next kind or to the one before. */
public record ChooseMessage(boolean next) implements CustomPacketPayload {

    public static final Type<ChooseMessage> TYPE = new Type<>(Dwindle.id("choose"));

    private static final StreamCodec<RegistryFriendlyByteBuf, ChooseMessage> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, ChooseMessage::next, ChooseMessage::new);

    /**
     * Another number whenever an item of ours is sent in another form, as heaps and pouches are since 0.12.0: a client of another version is
     * then told so when it joins, and not thrown out by what lies in the bag.
     */
    private static final String FORM = "2";

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar(FORM).playToServer(TYPE, CODEC, (m, context) -> {
            if (context.player() instanceof ServerPlayer player) Hands.chooses(player, m.next() ? 1 : -1);
        });
    }

    @Override
    public Type<ChooseMessage> type() {
        return TYPE;
    }
}
