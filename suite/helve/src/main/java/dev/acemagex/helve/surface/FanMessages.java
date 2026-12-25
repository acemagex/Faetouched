package dev.acemagex.helve.surface;

import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.api.Fan;
import dev.acemagex.helve.api.FanChoice;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** What Helve's two halves tell each other about a fan. A fan has a number that is never given twice, and later ones have higher numbers. */
public final class FanMessages {

    private static final StreamCodec<io.netty.buffer.ByteBuf, String> KEY = ByteBufCodecs.stringUtf8(Part.MAX_KEY);

    private FanMessages() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(final String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, path));
    }

    /** A choice and the revision of what it offers. */
    public record Offered(FanChoice choice, int revision) {
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> WORDS = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(Look.MAX_WORDS));
        private static final StreamCodec<RegistryFriendlyByteBuf, FanChoice> CHOICE = StreamCodec.of((b, c) -> {
            KEY.encode(b, c.key());
            ItemStack.STREAM_CODEC.encode(b, c.icon().stack());
            WORDS.encode(b, c.words());
            b.writeBoolean(c.grey());
            b.writeVarInt(c.hold());
            b.writeBoolean(c.middle());
            ComponentSerialization.STREAM_CODEC.encode(b, c.tag());
        }, b -> new FanChoice(KEY.decode(b), new PropModel.Item(ItemStack.STREAM_CODEC.decode(b)), WORDS.decode(b), b.readBoolean(), b.readVarInt(), b.readBoolean(), ComponentSerialization.STREAM_CODEC.decode(b)));
        static final StreamCodec<RegistryFriendlyByteBuf, Offered> CODEC = StreamCodec.composite(CHOICE, Offered::choice, ByteBufCodecs.VAR_INT, Offered::revision, Offered::new);
    }

    /** The player's fan as it is now, whole. */
    public record ShowFan(int number, Vec3 about, boolean flat, List<Offered> choices) implements CustomPacketPayload {
        public static final Type<ShowFan> TYPE = FanMessages.type("show_fan");
        static final StreamCodec<RegistryFriendlyByteBuf, ShowFan> CODEC = StreamCodec.of((b, m) -> {
            b.writeVarInt(m.number());
            b.writeVec3(m.about());
            b.writeBoolean(m.flat());
            Offered.CODEC.apply(ByteBufCodecs.list(Fan.MAX_CHOICES)).encode(b, m.choices());
        }, b -> new ShowFan(b.readVarInt(), b.readVec3(), b.readBoolean(), Offered.CODEC.apply(ByteBufCodecs.list(Fan.MAX_CHOICES)).decode(b)));

        @Override
        public Type<ShowFan> type() {
            return TYPE;
        }
    }

    /** The server closed it. */
    public record GoneFan(int number) implements CustomPacketPayload {
        public static final Type<GoneFan> TYPE = FanMessages.type("gone_fan");
        static final StreamCodec<RegistryFriendlyByteBuf, GoneFan> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, GoneFan::number, GoneFan::new);

        @Override
        public Type<GoneFan> type() {
            return TYPE;
        }
    }

    /** The player picked this, having seen that revision of it. */
    public record PickFan(int number, String choice, int seen) implements CustomPacketPayload {
        public static final Type<PickFan> TYPE = FanMessages.type("pick_fan");
        static final StreamCodec<RegistryFriendlyByteBuf, PickFan> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PickFan::number, KEY, PickFan::choice, ByteBufCodecs.VAR_INT, PickFan::seen, PickFan::new);

        @Override
        public Type<PickFan> type() {
            return TYPE;
        }
    }

    /** The player closed it. */
    public record CloseFan(int number) implements CustomPacketPayload {
        public static final Type<CloseFan> TYPE = FanMessages.type("close_fan");
        static final StreamCodec<RegistryFriendlyByteBuf, CloseFan> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CloseFan::number, CloseFan::new);

        @Override
        public Type<CloseFan> type() {
            return TYPE;
        }
    }

    /** The client's half sets these as it loads. */
    public static volatile Consumer<ShowFan> onShow = m -> { };
    public static volatile Consumer<GoneFan> onGone = m -> { };

    public static void register(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar r = e.registrar("2");   // 2 since 0.6.0: a choice has a tag
        r.playToServer(PickFan.TYPE, PickFan.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) FanService.INSTANCE.picked(p, m);
        });
        r.playToServer(CloseFan.TYPE, CloseFan.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) FanService.INSTANCE.closed(p, m);
        });
        r.playToClient(ShowFan.TYPE, ShowFan.CODEC, (m, c) -> onShow.accept(m));
        r.playToClient(GoneFan.TYPE, GoneFan.CODEC, (m, c) -> onGone.accept(m));
    }
}
