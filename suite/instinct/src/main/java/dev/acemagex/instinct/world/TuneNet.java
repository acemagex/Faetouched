package dev.acemagex.instinct.world;

import dev.acemagex.instinct.Instinct;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/** What goes between a server and one who tunes its creatures. Either side may be without it. */
public final class TuneNet {
    /** Raise it when what is sent is read another way. */
    private static final String VERSION = "2";
    private static final int MOST = 1 << 19;
    private static final int WORDS = 4096;

    private TuneNet() {
    }

    /** A client's half, set by itself as it loads; null on a dedicated server. */
    public interface Client {
        void desk(Desk desk);

        void now(Now now);
    }

    @Nullable public static volatile Client client;

    /** Whose numbers a client has before it: a kind of creature, or empty for nobody's any more. */
    public record Open(String creature) implements CustomPacketPayload {
        public static final Type<Open> TYPE = named("tune_open");
        static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(256), Open::creature, Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /**
     * What somebody does: turns one number, sets one or all back to what the files say, or has the files say what is turned. To
     * switch a state or a door off or on, {@code file} is the kind of creature, {@code place} its name and {@code value} 0 or 1;
     * to have a creature do a state now, {@code value} is that creature.
     */
    public record Act(String what, String file, List<String> place, double value) implements CustomPacketPayload {
        public static final String TURN = "turn";
        public static final String BACK = "back";
        public static final String ALL_BACK = "all_back";
        public static final String SAVE = "save";
        public static final String SWITCH = "switch";
        public static final String DO = "do";
        public static final Type<Act> TYPE = named("tune_act");
        static final StreamCodec<ByteBuf, Act> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(16), Act::what, ByteBufCodecs.stringUtf8(256), Act::file,
                ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(16)), Act::place, ByteBufCodecs.DOUBLE, Act::value, Act::new);

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }

    /** Every kind of creature that can be tuned, and all that can be turned of the one asked for ({@code core.tune.Desk}). */
    public record Desk(List<String> creatures, byte[] is) implements CustomPacketPayload {
        static final Type<Desk> TYPE = named("tune_desk");
        static final StreamCodec<ByteBuf, Desk> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list()), Desk::creatures, ByteBufCodecs.byteArray(MOST), Desk::is, Desk::new);

        @Override
        public Type<Desk> type() {
            return TYPE;
        }
    }

    /**
     * All that is changed and switched off now, and what is to be said of the last act: why it was refused, or what it did.
     *
     * @param good whether {@code says} tells of something done
     */
    public record Now(byte[] changes, String says, boolean good) implements CustomPacketPayload {
        static final Type<Now> TYPE = named("tune_now");
        static final StreamCodec<ByteBuf, Now> CODEC = StreamCodec.composite(ByteBufCodecs.byteArray(MOST), Now::changes, ByteBufCodecs.stringUtf8(WORDS), Now::says, ByteBufCodecs.BOOL, Now::good, Now::new);

        @Override
        public Type<Now> type() {
            return TYPE;
        }

        static Now of(final byte[] changes, final String says, final boolean good) {
            return new Now(changes, says.length() > WORDS ? says.substring(0, WORDS) : says, good);
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> named(final String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, name));
    }

    static void register(final RegisterPayloadHandlersEvent e, final BiConsumer<ServerPlayer, Open> opened, final BiConsumer<ServerPlayer, Act> acted) {
        final PayloadRegistrar to = e.registrar(VERSION).optional();
        to.playToServer(Open.TYPE, Open.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer who) opened.accept(who, p);
        });
        to.playToServer(Act.TYPE, Act.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer who) acted.accept(who, p);
        });
        to.playToClient(Desk.TYPE, Desk.CODEC, (p, c) -> {
            if (client != null) client.desk(p);
        });
        to.playToClient(Now.TYPE, Now.CODEC, (p, c) -> {
            if (client != null) client.now(p);
        });
    }
}
