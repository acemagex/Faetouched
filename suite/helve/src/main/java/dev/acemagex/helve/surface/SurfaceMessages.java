package dev.acemagex.helve.surface;

import dev.acemagex.helve.Helve;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Surfaces;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** What Helve's two halves tell each other. News of a surface names its level: with Immersive Portals a player sees into levels they are not in. */
public final class SurfaceMessages {

    private static final StreamCodec<io.netty.buffer.ByteBuf, String> KEY = ByteBufCodecs.stringUtf8(Part.MAX_KEY);
    private static final StreamCodec<io.netty.buffer.ByteBuf, ResourceKey<Level>> LEVEL = ResourceKey.streamCodec(Registries.DIMENSION);

    private SurfaceMessages() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(final String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, path));
    }

    /** A part and the revision of what it holds. */
    public record Seen(Part part, int revision) {
        static final StreamCodec<RegistryFriendlyByteBuf, Seen> CODEC = StreamCodec.composite(Part.STREAM_CODEC, Seen::part, ByteBufCodecs.VAR_INT, Seen::revision, Seen::new);
    }

    /** A surface as it is now, whole. {@code speaks}: whether its words show at a look alone. */
    public record Show(ResourceKey<Level> level, SurfaceId id, Vec3 origin, boolean speaks, List<Seen> parts) implements CustomPacketPayload {
        public static final Type<Show> TYPE = SurfaceMessages.type("show");
        static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of((b, m) -> {
            LEVEL.encode(b, m.level());
            SurfaceId.STREAM_CODEC.encode(b, m.id());
            b.writeVec3(m.origin());
            b.writeBoolean(m.speaks());
            Seen.CODEC.apply(ByteBufCodecs.list(Surfaces.MAX_PARTS)).encode(b, m.parts());
        }, b -> new Show(LEVEL.decode(b), SurfaceId.STREAM_CODEC.decode(b), b.readVec3(), b.readBoolean(), Seen.CODEC.apply(ByteBufCodecs.list(Surfaces.MAX_PARTS)).decode(b)));

        @Override
        public Type<Show> type() {
            return TYPE;
        }
    }

    /** A surface that is gone. */
    public record Gone(ResourceKey<Level> level, SurfaceId id) implements CustomPacketPayload {
        public static final Type<Gone> TYPE = SurfaceMessages.type("gone");
        static final StreamCodec<RegistryFriendlyByteBuf, Gone> CODEC = StreamCodec.composite(LEVEL, Gone::level, SurfaceId.STREAM_CODEC, Gone::id, Gone::new);

        @Override
        public Type<Gone> type() {
            return TYPE;
        }
    }

    /** "What is this?", asked while the player looks at a part. */
    public record AskLook(SurfaceId id, String part) implements CustomPacketPayload {
        public static final Type<AskLook> TYPE = SurfaceMessages.type("ask_look");
        static final StreamCodec<RegistryFriendlyByteBuf, AskLook> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, AskLook::id, KEY, AskLook::part, AskLook::new);

        @Override
        public Type<AskLook> type() {
            return TYPE;
        }
    }

    public record Looks(SurfaceId id, String part, Look look) implements CustomPacketPayload {
        public static final Type<Looks> TYPE = SurfaceMessages.type("looks");
        static final StreamCodec<RegistryFriendlyByteBuf, Look> LOOK = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(Look.MAX_WORDS)), Look::words, ItemStack.OPTIONAL_STREAM_CODEC, Look::ghost, Look::new);
        static final StreamCodec<RegistryFriendlyByteBuf, Looks> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, Looks::id, KEY, Looks::part, LOOK, Looks::look, Looks::new);

        @Override
        public Type<Looks> type() {
            return TYPE;
        }
    }

    /** "What is there to say of this?", asked while the player looks closer at a part. */
    public record AskPage(SurfaceId id, String part) implements CustomPacketPayload {
        public static final Type<AskPage> TYPE = SurfaceMessages.type("ask_page");
        static final StreamCodec<RegistryFriendlyByteBuf, AskPage> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, AskPage::id, KEY, AskPage::part, AskPage::new);

        @Override
        public Type<AskPage> type() {
            return TYPE;
        }
    }

    public record Pages(SurfaceId id, String part, Page page) implements CustomPacketPayload {
        public static final Type<Pages> TYPE = SurfaceMessages.type("page");
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> CELLS = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(Page.MAX_COLUMNS));
        private static final StreamCodec<RegistryFriendlyByteBuf, Page> PAGE = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Page::title, CELLS, Page::heads, CELLS.apply(ByteBufCodecs.list(Page.MAX_ROWS)), Page::rows, Page::new);
        static final StreamCodec<RegistryFriendlyByteBuf, Pages> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, Pages::id, KEY, Pages::part, PAGE, Pages::page, Pages::new);

        @Override
        public Type<Pages> type() {
            return TYPE;
        }
    }

    /** The button went down. {@code seen} is the revision of the part the player saw. */
    public record PressPart(SurfaceId id, String part, int seen) implements CustomPacketPayload {
        public static final Type<PressPart> TYPE = SurfaceMessages.type("press");
        static final StreamCodec<RegistryFriendlyByteBuf, PressPart> CODEC = StreamCodec.composite(
                SurfaceId.STREAM_CODEC, PressPart::id, KEY, PressPart::part, ByteBufCodecs.VAR_INT, PressPart::seen, PressPart::new);

        @Override
        public Type<PressPart> type() {
            return TYPE;
        }
    }

    /** The player let go, or looked away. */
    public record EndPress() implements CustomPacketPayload {
        public static final Type<EndPress> TYPE = SurfaceMessages.type("end_press");
        static final StreamCodec<RegistryFriendlyByteBuf, EndPress> CODEC = StreamCodec.unit(new EndPress());

        @Override
        public Type<EndPress> type() {
            return TYPE;
        }
    }

    /** A hold runs now, for so many ticks, or (0) runs no more. For the bar on the screen only. */
    public record Holding(int ticks) implements CustomPacketPayload {
        public static final Type<Holding> TYPE = SurfaceMessages.type("holding");
        static final StreamCodec<RegistryFriendlyByteBuf, Holding> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Holding::ticks, Holding::new);

        @Override
        public Type<Holding> type() {
            return TYPE;
        }
    }

    /** A place the player stepped to, and whether it was full then. */
    public record Choice(SurfaceId to, String part, boolean full) {
        static final StreamCodec<RegistryFriendlyByteBuf, Choice> CODEC = StreamCodec.composite(
                SurfaceId.STREAM_CODEC, Choice::to, KEY, Choice::part, ByteBufCodecs.BOOL, Choice::full, Choice::new);
    }

    /**
     * "Where does this arrow point?"
     *
     * @param next the player asks for the place after the chosen one
     * @param turn given back with the answer, so that one from before the last click is told apart
     */
    public record AskSend(SurfaceId id, String part, Optional<Choice> chosen, boolean next, int turn) implements CustomPacketPayload {
        public static final Type<AskSend> TYPE = SurfaceMessages.type("ask_send");
        static final StreamCodec<RegistryFriendlyByteBuf, AskSend> CODEC = StreamCodec.composite(
                SurfaceId.STREAM_CODEC, AskSend::id, KEY, AskSend::part, ByteBufCodecs.optional(Choice.CODEC), AskSend::chosen, ByteBufCodecs.BOOL, AskSend::next, ByteBufCodecs.VAR_INT, AskSend::turn, AskSend::new);

        @Override
        public Type<AskSend> type() {
            return TYPE;
        }
    }

    /** Where an arrow points: the place, the revisions at both ends, and what would go. */
    public record Aim(SurfaceId to, String part, int here, int there, boolean full, ItemStack thing) {
        static final StreamCodec<RegistryFriendlyByteBuf, Aim> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, Aim::to, KEY, Aim::part,
                ByteBufCodecs.VAR_INT, Aim::here, ByteBufCodecs.VAR_INT, Aim::there, ByteBufCodecs.BOOL, Aim::full, ItemStack.OPTIONAL_STREAM_CODEC, Aim::thing, Aim::new);
    }

    /** What an arrow says, and where it points, if anywhere. */
    public record Aims(SurfaceId id, String part, Look look, Optional<Aim> aim, int turn) implements CustomPacketPayload {
        public static final Type<Aims> TYPE = SurfaceMessages.type("aims");
        static final StreamCodec<RegistryFriendlyByteBuf, Aims> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, Aims::id, KEY, Aims::part,
                Looks.LOOK, Aims::look, ByteBufCodecs.optional(Aim.CODEC), Aims::aim, ByteBufCodecs.VAR_INT, Aims::turn, Aims::new);

        @Override
        public Type<Aims> type() {
            return TYPE;
        }
    }

    /** The player sends: from which arrow to which place, and what they saw at both ends. */
    public record Send(SurfaceId id, String part, int seen, SurfaceId to, String toPart, int seenThere) implements CustomPacketPayload {
        public static final Type<Send> TYPE = SurfaceMessages.type("send");
        static final StreamCodec<RegistryFriendlyByteBuf, Send> CODEC = StreamCodec.composite(SurfaceId.STREAM_CODEC, Send::id, KEY, Send::part,
                ByteBufCodecs.VAR_INT, Send::seen, SurfaceId.STREAM_CODEC, Send::to, KEY, Send::toPart, ByteBufCodecs.VAR_INT, Send::seenThere, Send::new);

        @Override
        public Type<Send> type() {
            return TYPE;
        }
    }

    /** Something came to this part from there, at that game tick. Only for the eye: it has arrived already. */
    public record Flew(ResourceKey<Level> level, Vec3 from, SurfaceId to, String part, long tick) implements CustomPacketPayload {
        public static final Type<Flew> TYPE = SurfaceMessages.type("flew");
        static final StreamCodec<RegistryFriendlyByteBuf, Flew> CODEC = StreamCodec.of((b, m) -> {
            LEVEL.encode(b, m.level());
            b.writeVec3(m.from());
            SurfaceId.STREAM_CODEC.encode(b, m.to());
            KEY.encode(b, m.part());
            b.writeVarLong(m.tick());
        }, b -> new Flew(LEVEL.decode(b), b.readVec3(), SurfaceId.STREAM_CODEC.decode(b), KEY.decode(b), b.readVarLong()));

        @Override
        public Type<Flew> type() {
            return TYPE;
        }
    }

    /** The client's half sets these as it loads. */
    public static volatile Consumer<Show> onShow = m -> { };
    public static volatile Consumer<Gone> onGone = m -> { };
    public static volatile Consumer<Looks> onLooks = m -> { };
    public static volatile Consumer<Pages> onPages = m -> { };
    public static volatile Consumer<Holding> onHolding = m -> { };
    public static volatile Consumer<Aims> onAims = m -> { };
    public static volatile Consumer<Flew> onFlew = m -> { };

    public static void register(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar r = e.registrar("4");
        final SurfaceService s = SurfaceService.INSTANCE;
        r.playToServer(AskLook.TYPE, AskLook.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) s.asked(p, m);
        });
        r.playToServer(AskPage.TYPE, AskPage.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) s.askedPage(p, m);
        });
        r.playToServer(PressPart.TYPE, PressPart.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) s.pressed(p, m);
        });
        r.playToServer(EndPress.TYPE, EndPress.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) s.end(p);
        });
        r.playToServer(AskSend.TYPE, AskSend.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) s.askedSend(p, m);
        });
        r.playToServer(Send.TYPE, Send.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) s.send(p, m);
        });
        r.playToClient(Aims.TYPE, Aims.CODEC, (m, c) -> onAims.accept(m));
        r.playToClient(Flew.TYPE, Flew.CODEC, (m, c) -> onFlew.accept(m));
        r.playToClient(Show.TYPE, Show.CODEC, (m, c) -> onShow.accept(m));
        r.playToClient(Gone.TYPE, Gone.CODEC, (m, c) -> onGone.accept(m));
        r.playToClient(Looks.TYPE, Looks.CODEC, (m, c) -> onLooks.accept(m));
        r.playToClient(Pages.TYPE, Pages.CODEC, (m, c) -> onPages.accept(m));
        r.playToClient(Holding.TYPE, Holding.CODEC, (m, c) -> onHolding.accept(m));
    }
}
